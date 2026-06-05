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
                String oldPlan = center.getPlanName();
                
                // 2. Demote the parent center to TRIAL
                center.setPlanName(PlanType.TRIAL.getDisplayName());
                center.setIsTrial(true);
                center.setSubscriptionExpiry(null); // Clear expiry date as it is now trial
                partnerRepository.save(center);

                // 3. Cascade demotion down to all child sub-partners
                List<Partner> children = partnerRepository.findByParentId(center.getId());
                for (Partner child : children) {
                    child.setPlanName(PlanType.TRIAL.getDisplayName());
                    child.setIsTrial(true);
                    child.setSubscriptionExpiry(null);
                    partnerRepository.save(child);
                }

                log.info("Successfully demoted centerId={} (oldPlan={}) and its {} child sub-partners to TRIAL.",
                        center.getId(), oldPlan, children.size());

            } catch (Exception ex) {
                log.error("Failed to demote expired subscription for centerId={}: {}", center.getId(), ex.getMessage(), ex);
            }
        }
    }
}
