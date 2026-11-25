package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * SubscriptionExpiryJob — scans and demotes centers whose subscriptions have expired.
 *
 * WHY run this daily?
 * -> Subscriptions have a strict expiry time. When it passes, centers must be
 *    demoted to the Trial plan to enforce plan limits on new resources and restrict
 *    premium features.
 *
 * WHY use Transactional?
 * -> To ensure the center downgrade and all its children cascade updates are committed
 *    together, preventing partial state mismatches.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExpiryJob {

    private final PartnerRepository partnerRepository;
    private final SubscriptionDunningService dunningService;

    /**
     * Scans and demotes expired parent centers and their child sub-partners.
     * Runs daily at 00:05 AM.
     */
    @Scheduled(cron = "${app.subscription.expiry-cron:0 5 0 * * *}")
    @Transactional
    public void scanAndDemoteExpiredSubscriptions() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Fetch all root/parent centers that have expired and are not yet on the Trial plan
        List<Partner> expiredCenters = partnerRepository.findExpiredCenters(now);
        if (expiredCenters.isEmpty()) {
            return;
        }

        log.info("SubscriptionExpiryJob: Found {} expired parent center(s).", expiredCenters.size());

        for (Partner center : expiredCenters) {
            try {
                // TC-F-04: an unpaid renewal of the current plan keeps the paid plan during the dunning grace window;
                // SubscriptionDunningService downgrades it once the window elapsed.
                if (dunningService.inGrace(center, now)) {
                    log.info("Expired centerId={} kept on {} during dunning grace.", center.getId(), center.getPlanName());
                    continue;
                }
                String oldPlan = center.getPlanName();
                int children = demoteToTrial(partnerRepository, center);
                log.info("Successfully demoted centerId={} (oldPlan={}) and its {} child sub-partners to TRIAL.",
                        center.getId(), oldPlan, children);

            } catch (Exception ex) {
                log.error("Failed to demote expired subscription for centerId={}: {}", center.getId(), ex.getMessage(), ex);
            }
        }

        lockExpiredTrials(now);
    }

    /**
     * Demote a paid root center (and its zones) to the Trial/free plan. Shared by the expiry job and the dunning job.
     *
     * @return number of child partners demoted
     */
    public static int demoteToTrial(PartnerRepository partnerRepository, Partner center) {
        center.setPlanName(PlanType.TRIAL.getDisplayName());
        center.setScheduledPlanName(null); // scheduled downgrade is consumed (period ended unpaid)
        center.setIsTrial(true);
        center.setSubscriptionExpiry(null); // Clear expiry date as it is now trial
        partnerRepository.save(center);

        List<Partner> children = partnerRepository.findByParentId(center.getId());
        for (Partner child : children) {
            child.setPlanName(PlanType.TRIAL.getDisplayName());
            child.setIsTrial(true);
            child.setSubscriptionExpiry(null);
            partnerRepository.save(child);
        }
        return children.size();
    }

    /**
     * Khoá read-only Center Trial đã hết hạn 1 năm (chương trình "Pioneer
     * 1-Year Free" — xem migration V20260905_01). Cascade xuống zone con vì
     * TrialReadOnlyFilter chỉ đọc cờ trên chính partner gọi request; zone con
     * không tự tra lên root ở mỗi request để tránh N+1.
     *
     * WHY tách khỏi vòng lặp demote phía trên?
     * -> demote là chuyển gói TRẢ PHÍ hết hạn VỀ Trial (còn dùng được, chỉ mất
     *    tính năng premium). Khoá Trial hết hạn là hành vi khác hẳn: Trial đã
     *    là sàn thấp nhất, hết hạn thì chỉ còn cách khoá ghi để ép nâng cấp.
     */
    private void lockExpiredTrials(LocalDateTime now) {
        List<Partner> expiredTrials = partnerRepository.findExpiredUnlockedTrialCenters(now);
        if (expiredTrials.isEmpty()) {
            return;
        }

        log.info("SubscriptionExpiryJob: Found {} expired Trial center(s) to lock read-only.", expiredTrials.size());

        for (Partner center : expiredTrials) {
            try {
                center.setTrialLocked(true);
                partnerRepository.save(center);

                List<Partner> children = partnerRepository.findByParentId(center.getId());
                for (Partner child : children) {
                    child.setTrialLocked(true);
                    partnerRepository.save(child);
                }

                log.info("Locked expired Trial centerId={} and its {} child sub-partner(s) to read-only.",
                        center.getId(), children.size());
            } catch (Exception ex) {
                log.error("Failed to lock expired Trial for centerId={}: {}", center.getId(), ex.getMessage(), ex);
            }
        }
    }
}
