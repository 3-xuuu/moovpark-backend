package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.dto.response.AiCreditResponses.CreditBalance;
import com.moovpark.moovparkbackend.models.AiCreditAlertDelivery;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.AiCreditAlertDeliveryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Emails each root tenant once at 80% and once at 100% in every credit period. */
@Component
@RequiredArgsConstructor
@Slf4j
public class AiCreditAlertJob {

    private final PartnerRepository partnerRepository;
    private final AiCreditBalanceService balanceService;
    private final AiCreditAlertDeliveryRepository deliveryRepository;
    private final EmailService emailService;

    @Scheduled(cron = "${app.ai.credit-alert-cron:0 15 * * * *}")
    public void scan() {
        for (Partner root : partnerRepository.findByParentIdIsNull()) {
            try {
                checkRoot(root);
            } catch (Exception e) {
                log.warn("AI credit alert failed for root {}: {}", root.getId(), e.getMessage());
            }
        }
    }

    void checkRoot(Partner root) {
        CreditBalance balance = balanceService.forRoot(root.getId());
        if (balance.stale() || balance.unlimited() || !balance.aiEnabled()
                || balance.granted() <= 0 || balance.percentUsed() == null) return;

        int threshold = balance.percentUsed() >= 100 && Integer.valueOf(0).equals(balance.totalRemaining())
                ? 100 : balance.percentUsed() >= 80 ? 80 : 0;
        if (threshold == 0 || root.getEmail() == null || root.getEmail().isBlank()) return;

        LocalDate periodStart = LocalDate.parse(balance.monthStart());
        if (deliveryRepository.existsByRootPartnerIdAndPeriodStartAndThresholdPercent(
                root.getId(), periodStart, threshold)) return;

        try {
            deliveryRepository.saveAndFlush(AiCreditAlertDelivery.builder()
                    .rootPartnerId(root.getId())
                    .periodStart(periodStart)
                    .thresholdPercent(threshold)
                    .build());
        } catch (DataIntegrityViolationException duplicate) {
            // Another application instance won the unique key; it owns this delivery.
            return;
        }

        emailService.sendEmail(root.getEmail(), subject(threshold), body(root, balance, threshold));
    }

    private String subject(int threshold) {
        return threshold == 100
                ? "Moov AI credits have been used up"
                : "Moov AI credits have reached 80%";
    }

    private String body(Partner root, CreditBalance balance, int threshold) {
        String status = threshold == 100
                ? "Your AI credit allowance has been used up. AI requests may be limited until you add credits or a new period starts."
                : "Your AI credit usage has reached 80%. Consider adding credits before the allowance is used up.";
        return "<p>Hello " + escape(root.getName()) + ",</p>"
                + "<p>" + status + "</p>"
                + "<p><strong>Used:</strong> " + balance.used() + " / " + balance.granted()
                + " credits (" + balance.percentUsed() + "%).</p>"
                + "<p>— MoovPark</p>";
    }

    private String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
