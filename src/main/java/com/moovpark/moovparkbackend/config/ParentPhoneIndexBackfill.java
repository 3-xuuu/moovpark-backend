package com.moovpark.moovparkbackend.config;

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

/**
 * Backfill 1 lần cho V20260911_01: row {@code parents} cũ có phone plaintext và
 * {@code phone_hash IS NULL} → tính phone_hash/phone_tail + mã hoá luôn cột phone.
 *
 * <p>WHY chạy ở boot bằng JDBC thay vì để converter "mã hoá lười" như các cột PII
 * trước? Vì query tìm kiếm GIỜ CHỈ nhìn phone_hash/phone_tail — row chưa backfill
 * là row lễ tân KHÔNG tra được theo SĐT nữa. Cột address/cccd không có query nào
 * phụ thuộc nên lười được, cột này thì không.</p>
 *
 * <p>Idempotent: điều kiện {@code phone_hash IS NULL} — boot lần 2 không làm gì.
 * Row có phone_hash NULL nhưng phone cũng NULL/rỗng bị bỏ qua (không có gì để
 * index). Chạy theo lô 500 để không giữ transaction dài trên bảng đang dùng.</p>
 *
 * <p>Fail-open: pii-key chưa cấu hình (dev) → chỉ điền hash/tail, phone giữ
 * plaintext — khớp hành vi {@link com.moovpark.moovparkbackend.utils.EncryptedStringConverter}.
 * Lỗi bất kỳ → log và bỏ qua, KHÔNG chặn app boot.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ParentPhoneIndexBackfill implements ApplicationRunner {

    private static final int BATCH = 500;

    private final JdbcTemplate jdbc;
    private final PhoneBlindIndex phoneBlindIndex;
    private final PiiCipher piiCipher;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int total = 0;
            while (true) {
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT id, phone FROM parents WHERE phone_hash IS NULL AND phone IS NOT NULL AND phone <> '' " +
                        "ORDER BY id LIMIT " + BATCH);
                if (rows.isEmpty()) break;

                List<Object[]> params = rows.stream().map(r -> {
                    Integer id = ((Number) r.get("id")).intValue();
                    String phone = (String) r.get("phone");
                    String stored = piiCipher.isConfigured() ? piiCipher.encrypt(phone) : phone;
                    return new Object[]{stored, phoneBlindIndex.hash(phone), PhoneBlindIndex.tail(phone), id};
                }).toList();

                jdbc.batchUpdate("UPDATE parents SET phone = ?, phone_hash = ?, phone_tail = ? WHERE id = ?", params);
                total += rows.size();
                if (rows.size() < BATCH) break;
            }
            if (total > 0) {
                log.info("Parent phone blind index backfill: {} row (phone {})",
                        total, piiCipher.isConfigured() ? "đã mã hoá" : "GIỮ plaintext — pii-key chưa cấu hình");
            }
        } catch (Exception e) {
            log.error("Parent phone blind index backfill lỗi — bỏ qua, app vẫn boot. Lễ tân có thể chưa tra được SĐT cho row cũ.", e);
        }
    }
}
