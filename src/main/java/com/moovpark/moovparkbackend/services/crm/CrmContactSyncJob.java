package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.SyncResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mỗi đêm kéo khách từ trung tâm có sẵn và đăng ký tuyển dụng vào CRM, giống nút "Đồng bộ" của marketing.
 *
 * <p>WHY mặc định TẮT ({@code matchIfMissing} không đặt): khách đồng bộ về đủ điều kiện nhận chiến dịch (đã chốt
 * 2026-10-28), nên bật job là tự đưa thêm người vào danh sách gửi thư mỗi đêm. Phải có người chủ động đặt
 * {@code APP_CRM_SYNC_ENABLED=true} khi sẵn sàng.</p>
 *
 * <p>WHY khoá advisory: nhiều node chạy cùng lúc thì chỉ một node đồng bộ. Đồng bộ vốn đã idempotent (upsert theo
 * {@code email_hash}), khoá chỉ tránh hai node làm cùng một việc. Cùng mẫu với {@link CrmOutboxJob}.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.crm.sync.enabled", havingValue = "true")
public class CrmContactSyncJob {

    private static final long JOB_LOCK_KEY = 0x43524D53594E4331L; // "CRMSYNC1"

    private final CrmContactSyncService syncService;
    private final JdbcTemplate jdbcTemplate;

    // Có zone tường minh: không có thì cron chạy theo múi giờ máy chủ (thường UTC), "02:00" thành 09:00 giờ Việt Nam.
    @Scheduled(cron = "${app.crm.sync.cron:0 0 2 * * *}", zone = "${app.crm.sync.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            boolean locked;
            try (var statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                statement.setLong(1, JOB_LOCK_KEY);
                try (var result = statement.executeQuery()) {
                    result.next();
                    locked = result.getBoolean(1);
                }
            }
            if (!locked) {
                log.debug("CRM contact sync skipped: another node holds the scheduler lock");
                return null;
            }
            try {
                SyncResult r = syncService.syncAll();
                log.info("CRM contact sync: {} created, {} existing, {} skipped (no email)",
                        r.created(), r.existing(), r.skippedNoEmail());
            } finally {
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    statement.setLong(1, JOB_LOCK_KEY);
                    statement.execute();
                }
            }
            return null;
        });
    }
}
