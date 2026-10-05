package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Dọn lần nạp PENDING bị bỏ dở (docs/WALLET_POINTS_PLAN.md §7.11, W5b): khách bấm nạp rồi không trả, lần nạp
 * treo mãi trong app. Quá {@code app.points.pending-topup-days} ngày thì huỷ — trừ lần còn ảnh chuyển khoản chờ
 * duyệt hoặc còn link cổng chưa hết hạn ({@link PointTopupService#cancelIfStale}).
 *
 * <p>WHY mỗi lần nạp một transaction (gọi qua bean, không self-invoke): khoá ngắn từng dòng, một dòng lỗi không
 * chặn dòng khác — cùng cách {@link PointBonusExpiryJob}. Tiền về sau khi huỷ vẫn được cộng (webhook / duyệt ảnh).</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PointTopupCleanupJob {

    private final PointTopupRepository topupRepository;
    private final PointTopupService topupService;

    @Value("${app.points.pending-topup-days:7}")
    private int pendingDays;

    @Scheduled(cron = "${app.points.pending-topup-cron:0 30 0 * * *}", zone = "${app.points.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        LocalDateTime before = LocalDateTime.now().minusDays(pendingDays);
        int cancelled = 0;
        for (Integer id : topupRepository.findIdsByStatusCreatedBefore(PointTopupStatus.PENDING, before)) {
            try {
                if (topupService.cancelIfStale(id, before)) cancelled++;
            } catch (Exception ex) {
                log.error("Pending top-up cleanup failed for top-up {}: {}", id, ex.getMessage());
            }
        }
        if (cancelled > 0) log.info("Pending top-up cleanup: {} top-up(s) cancelled", cancelled);
    }
}
