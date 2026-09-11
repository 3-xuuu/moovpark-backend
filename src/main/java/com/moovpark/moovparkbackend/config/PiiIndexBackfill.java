package com.moovpark.moovparkbackend.config;

import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.PhoneBlindIndex;
import com.moovpark.moovparkbackend.utils.PiiCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Backfill 1 lần cho blind index PII (V20260911_01 + _02): row cũ có cột
 * plaintext và {@code *_hash IS NULL} → tính hash + mã hoá luôn cột gốc.
 *
 * <ul>
 *   <li>parents.phone  → phone_hash + phone_tail</li>
 *   <li>users.username → username_hash ; users.email → email_hash</li>
 *   <li>parents.email  → email_hash</li>
 *   <li>teachers.email → email_hash</li>
 * </ul>
 *
 * <p>WHY chạy ở boot bằng JDBC thay vì để converter "mã hoá lười" như các cột PII
 * trước? Vì query tìm kiếm/login GIỜ nhìn cột hash trước — row chưa backfill chỉ
 * còn khớp qua vế plain dự phòng (xem UserRepository). Cột address/cccd không có
 * query nào phụ thuộc nên lười được, các cột này thì không.</p>
 *
 * <p>Idempotent: điều kiện {@code hash IS NULL AND cột IS NOT NULL} — boot lần 2
 * không làm gì. Lô 500 để không giữ transaction dài. Fail-open: pii-key chưa cấu
 * hình (dev) → chỉ điền hash, cột gốc giữ plaintext. Lỗi 1 bảng → log, sang bảng
 * kế, KHÔNG chặn boot — vế plain trong query vẫn cứu login.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PiiIndexBackfill implements ApplicationRunner {

    private static final int BATCH = 500;

    private final JdbcTemplate jdbc;
    private final PhoneBlindIndex phoneBlindIndex;
    private final IdentityBlindIndex identityBlindIndex;
    private final PiiCipher piiCipher;

    @Override
    public void run(ApplicationArguments args) {
        // parents.phone: 2 cột index.
        backfill("parents", "phone", "phone_hash",
                "UPDATE parents SET phone = ?, phone_hash = ?, phone_tail = ? WHERE id = ?",
                v -> new Object[]{phoneBlindIndex.hash(v), PhoneBlindIndex.tail(v)});
        // identity: 1 cột index mỗi cột gốc.
        backfill("users", "username", "username_hash",
                "UPDATE users SET username = ?, username_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        backfill("users", "email", "email_hash",
                "UPDATE users SET email = ?, email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        backfill("parents", "email", "email_hash",
                "UPDATE parents SET email = ?, email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
        backfill("teachers", "email", "email_hash",
                "UPDATE teachers SET email = ?, email_hash = ? WHERE id = ?",
                v -> new Object[]{identityBlindIndex.hash(v)});
    }

    /**
     * @param indexValues plaintext → các giá trị index (theo thứ tự "?" sau cột gốc,
     *                    trước id trong {@code updateSql})
     */
    private void backfill(String table, String column, String hashColumn, String updateSql,
                          Function<String, Object[]> indexValues) {
        try {
            int total = 0;
            while (true) {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT id, " + column + " AS v FROM " + table +
                        " WHERE " + hashColumn + " IS NULL AND " + column + " IS NOT NULL AND " + column + " <> '' " +
                        "ORDER BY id LIMIT " + BATCH);
                if (rows.isEmpty()) break;

                List<Object[]> params = rows.stream().map(r -> {
                    Integer id = ((Number) r.get("id")).intValue();
                    String plain = (String) r.get("v");
                    String stored = piiCipher.isConfigured() ? piiCipher.encrypt(plain) : plain;
                    Object[] idx = indexValues.apply(plain);
                    Object[] p = new Object[idx.length + 2];
                    p[0] = stored;
                    System.arraycopy(idx, 0, p, 1, idx.length);
                    p[p.length - 1] = id;
                    return p;
                }).toList();

                jdbc.batchUpdate(updateSql, params);
                total += rows.size();
                if (rows.size() < BATCH) break;
            }
            if (total > 0) {
                log.info("PII blind index backfill {}.{}: {} row ({})", table, column, total,
                        piiCipher.isConfigured() ? "đã mã hoá" : "GIỮ plaintext — pii-key chưa cấu hình");
            }
        } catch (Exception e) {
            log.error("PII blind index backfill {}.{} lỗi — bỏ qua, app vẫn boot; row cũ khớp qua vế plain dự phòng.",
                    table, column, e);
        }
    }
}
