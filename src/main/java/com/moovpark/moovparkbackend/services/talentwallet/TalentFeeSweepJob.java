package com.moovpark.moovparkbackend.services.talentwallet;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.TalentPlacement;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentPlacementRepository;
import com.moovpark.moovparkbackend.services.TenantClock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Cơ chế CHÍNH tính phí Talent: quét buổi gia sư Talent đã dạy xong mà chưa có dòng phí rồi trừ ví.
 *
 * <p><b>WHY quét thay vì bắn event lúc check-in:</b> "đã dạy" cần buổi đã kết thúc (check-in lúc đầu giờ chưa chứng minh gì),
 * và quét theo placement thì bao được cả buổi event check-in bỏ sót.</p>
 *
 * <p>An toàn khi chạy chồng (hệ thống chưa có ShedLock): mỗi buổi chỉ một dòng FEE nhờ {@code idempotency_key} và UNIQUE
 * một phần trên {@code schedule_id}; mỗi lần trừ là transaction riêng nên một buổi lỗi không kéo cả đợt.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentFeeSweepJob {

    /** Placement vừa kết thúc vẫn được quét thêm ngần này ngày để bắt nốt buổi cuối. */
    private static final int ENDED_GRACE_DAYS = 14;

    private final TalentPlacementRepository placementRepository;
    private final ClassRepository classRepository;
    private final TalentWalletService walletService;
    private final TalentWalletPolicy policy;
    private final TenantClock clock;

    @Scheduled(cron = "${app.talent-wallet.sweep-cron:0 10 * * * *}")
    public void run() {
        if (!policy.isEnabled()) return;
        int charged = sweep();
        if (charged > 0) log.info("Talent fee sweep: {} session(s) charged", charged);
    }

    /** @return số buổi vừa bị tính phí */
    public int sweep() {
        int charged = 0;
        for (TalentPlacement placement : placementRepository.findSweepable(
                LocalDateTime.now().minusDays(ENDED_GRACE_DAYS))) {
            try {
                charged += sweepPlacement(placement);
            } catch (Exception ex) {
                log.warn("Talent fee sweep failed for placement {}: {}", placement.getId(), ex.getMessage(), ex);
            }
        }
        return charged;
    }

    private int sweepPlacement(TalentPlacement placement) {
        ClassEntity clazz = classRepository.findById(placement.getClassId()).orElse(null);
        if (clazz == null) return 0;
        // Giờ "hiện tại" theo múi giờ của lớp (chi nhánh có thể khác nước với trụ sở).
        LocalDateTime now = clock.now(clazz.getPartnerId());
        LocalDate today = now.toLocalDate();
        LocalDate to = placement.getValidTo() != null && placement.getValidTo().isBefore(today)
                ? placement.getValidTo() : today;
        if (placement.getEndedAt() != null && placement.getEndedAt().toLocalDate().isBefore(to)) {
            to = placement.getEndedAt().toLocalDate();
        }
        if (to.isBefore(placement.getValidFrom())) return 0;

        List<Integer> scheduleIds = placementRepository.findUnchargedTaughtScheduleIds(
                placement.getClassId(), placement.getTeacherId(), placement.getValidFrom(), to, today,
                now.toLocalTime().withNano(0));
        int charged = 0;
        for (Integer scheduleId : scheduleIds) {
            try {
                if (walletService.chargeFee(placement, scheduleId) != null) charged++;
            } catch (Exception ex) {
                log.warn("Talent fee charge failed: placement={}, schedule={}: {}",
                        placement.getId(), scheduleId, ex.getMessage(), ex);
            }
        }
        return charged;
    }
}
