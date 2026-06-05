package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.repositories.PaymentIpnLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * PaymentIpnLogCleanupJob — dọn log IPN quá tuổi retention.
 *
 * WHY giữ mặc định 90 ngày dù VNPAY chỉ yêu cầu tối thiểu 60?
 * -> Có biên an toàn: nếu cron lỡ 1-2 lần (server down, deploy) vẫn không tụt
 *    xuống dưới mốc 2 tháng. Cấu hình qua env nếu cần đổi.
 *
 * WHY chạy 03:00 hàng ngày?
 * -> Giờ thấp điểm, tránh đụng peak. DELETE theo index created_at nên nhẹ.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentIpnLogCleanupJob {

    private final PaymentIpnLogRepository repository;

    @Value("${app.vnpay.ipn-log-retention-days:90}")
    private int retentionDays;

    @Scheduled(cron = "${app.vnpay.ipn-log-cleanup-cron:0 0 3 * * *}")
    @Transactional
    public void purgeOldLogs() {
        LocalDateTime threshold = LocalDateTime.now().minusDays(retentionDays);
        int deleted = repository.deleteByCreatedAtBefore(threshold);
        if (deleted > 0) {
            log.info("PaymentIpnLogCleanupJob: purged {} log rows older than {} days",
                    deleted, retentionDays);
        }
    }
}
