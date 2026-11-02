package com.moovpark.moovparkbackend.services.crm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Điền {@code crm_contacts.subdivision_code} cho khách có sẵn từ trước Phase A, suy từ chữ {@code province}.
 *
 * <p>WHY chạy trong ứng dụng thay vì trong migration: so khớp tên tỉnh cần bỏ dấu, tiền tố hành chính và bí danh của 63
 * tỉnh cũ ({@link CrmSubdivisions}); viết lại bằng SQL sẽ thành một bản thứ hai của cùng luật. Nếu không điền, mọi khách
 * cũ có mã tỉnh trống và sales có quy tắc theo tỉnh sẽ không bao giờ thấy họ trong kho chưa gán.</p>
 *
 * <p>Idempotent và chịu lỗi: chỉ đụng dòng còn trống, chạy theo lô nhỏ, lỗi chỉ ghi log (không chặn khởi động). Khách có tỉnh
 * không khớp danh mục được thử lại mỗi lần khởi động, rẻ vì chỉ đọc lô nhỏ theo id; sửa chữ tỉnh qua giao diện thì
 * {@code applyGeo} tự điền ngay. Tắt bằng {@code app.crm.geo-backfill.enabled=false}.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.crm.geo-backfill.enabled", havingValue = "true", matchIfMissing = true)
public class CrmGeoBackfill implements ApplicationRunner {

    private static final int BATCH = 500;

    private final JdbcTemplate jdbc;
    private final CrmSubdivisions subdivisions;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int filled = backfill();
            if (filled > 0) {
                log.info("[CRM-GEO] đã điền mã tỉnh cho {} khách", filled);
            }
        } catch (RuntimeException e) {
            log.warn("[CRM-GEO] không điền được mã tỉnh, bỏ qua lần này: {}", e.toString());
        }
    }

    /** @return số khách đã điền mã tỉnh */
    public int backfill() {
        int filled = 0;
        int lastId = 0;
        while (true) {
            record Row(int id, String country, String province) {}
            List<Row> rows = jdbc.query("""
                    SELECT id, country, province FROM crm_contacts
                    WHERE subdivision_code IS NULL AND province IS NOT NULL AND btrim(province) <> '' AND id > ?
                    ORDER BY id LIMIT ?
                    """, (rs, i) -> new Row(rs.getInt("id"), rs.getString("country"), rs.getString("province")), lastId, BATCH);
            if (rows.isEmpty()) {
                return filled;
            }
            lastId = rows.get(rows.size() - 1).id();
            List<Object[]> updates = new ArrayList<>();
            for (Row r : rows) {
                String code = subdivisions.resolve(r.country(), r.province());
                if (code != null) {
                    updates.add(new Object[]{code, r.id()});
                }
            }
            if (!updates.isEmpty()) {
                jdbc.batchUpdate("UPDATE crm_contacts SET subdivision_code = ? WHERE id = ? AND subdivision_code IS NULL", updates);
                filled += updates.size();
            }
        }
    }
}
