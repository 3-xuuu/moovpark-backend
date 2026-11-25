package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * TC-F-04 — minimal dunning for an unpaid subscription renewal invoice.
 *
 * <p>Timeline from {@code due_date} (= end of the paid period): reminder mails at +1, +3 and +7 days overdue
 * (each exactly once: {@code dunning_stage} is advanced with a compare-and-set before the mail is queued), and once
 * the {@code demote-after-days} window (default 7) has fully elapsed the tenant is downgraded to the Trial (free)
 * plan, like {@link SubscriptionExpiryJob} does for expired plans. Paying again goes through the normal upgrade flow
 * ({@code applyPaidInvoice}), which restores the plan and closes the dunning ({@link #closeOnPayment}).</p>
 *
 * <p>Only a renewal of the plan the tenant currently has is dunned (invoice plan == tenant plan, tenant not on Trial):
 * an abandoned upgrade or a trial checkout must neither spam mails nor downgrade a working paid plan.
 * One mail per tenant per run, driven by its oldest open invoice.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionDunningService {

    private final InvoiceSubscriptionRepository invoices;
    private final PartnerRepository partners;
    private final EmailService emailService;
    private final SubscriptionService subscriptionService;

    @Value("${app.billing.dunning.reminder-days:1,3,7}")
    private List<Integer> reminderDays;

    @Value("${app.billing.dunning.demote-after-days:7}")
    private int demoteAfterDays;

    public record Result(int reminders, int demotions) {}

    /** Days after expiry during which an unpaid renewal keeps the paid plan (read by {@link SubscriptionExpiryJob}). */
    public int graceDays() {
        return demoteAfterDays;
    }

    @Value("${app.billing.dunning.enabled:true}")
    private boolean enabled;

    /**
     * Time-based grace: a paid plan that expired less than {@code demote-after-days + 2} days ago is left to the dunning
     * job (renewal invoice, reminders, downgrade). Older ones fall through to {@link SubscriptionExpiryJob}'s own demotion,
     * so a tenant can never stay on a paid plan forever if the dunning job cannot act on it.
     */
    public boolean inGrace(Partner center, LocalDateTime now) {
        return enabled && center.getSubscriptionExpiry() != null
                && center.getSubscriptionExpiry().isAfter(now.minusDays(demoteAfterDays + 2L));
    }

    /**
     * The product has no postpaid billing: a paid plan simply reaches {@code subscription_expiry}. When that happens
     * (and the tenant has no open renewal invoice yet) the renewal invoice is generated here, due at the expiry, so the
     * reminders have a real invoice to point at and "overdue" has a date. Same plan, same billing period as the last
     * paid order, priced by the normal checkout rules.
     */
    @Transactional
    public int generateRenewalInvoices(LocalDateTime now) {
        int created = 0;
        for (Partner center : partners.findExpiredCenters(now)) {
            if (center.isTrialPlan() || center.getSubscriptionExpiry() == null
                    || center.getSubscriptionExpiry().isBefore(now.minusDays(demoteAfterDays + 1L))) continue;
            // A scheduled downgrade is applied by renewing onto the LOWER plan (code review 25/11: scheduleDowngrade() only wrote
            // scheduledPlanName and nothing ever read it, so the tenant was demoted to Trial or renewed on the old plan).
            // The tenant keeps its current plan until that renewal is paid (applyPaidInvoice switches the plan and clears the
            // schedule); unpaid past the grace window it falls to Trial like any other lapsed plan.
            String renewalPlan = renewalPlanOf(center);
            if (invoices.existsRenewalInGrace(center.getId(), renewalPlan,
                    now.minusDays(demoteAfterDays + 1L))) continue; // an open renewal already exists
            try {
                BillingPeriod period = invoices
                        .findFirstByPartnerIdAndPaymentStatusAndPurchaseTypeOrderByPaymentDateDesc(center.getId(), "PAID", "UPGRADE")
                        .map(InvoiceSubscription::getBillingPeriod).orElse(BillingPeriod.MONTHLY);
                String orderId = "SUB" + String.format("%06d", center.getId()) + java.util.UUID.randomUUID().toString().substring(0, 8);
                var prep = subscriptionService.prepareUpgradeCheckout(center, renewalPlan, period,
                        center.getPartnerQuota(), null, null, null, null, false, null, orderId);
                invoices.save(prep.invoice());
                created++;
                log.info("Dunning: renewal invoice {} generated for partner {} ({}), due {}", orderId, center.getId(),
                        renewalPlan, center.getSubscriptionExpiry());
            } catch (RuntimeException e) {
                log.warn("Dunning: could not generate renewal invoice for partner {}: {}", center.getId(), e.getMessage());
            }
        }
        return created;
    }

    /** Plan the next renewal is billed for: the scheduled downgrade target when there is one, else the current plan. */
    static String renewalPlanOf(Partner center) {
        String scheduled = center.getScheduledPlanName();
        return scheduled != null && !scheduled.isBlank() ? scheduled : center.getPlanName();
    }

    @Transactional
    public Result run(LocalDateTime now) {
        generateRenewalInvoices(now);
        List<Integer> days = new ArrayList<>(reminderDays);
        days.sort(Integer::compare);
        int first = days.isEmpty() ? demoteAfterDays : days.get(0);
        int reminders = 0, demotions = 0;
        Set<Integer> seenPartners = new HashSet<>();
        for (InvoiceSubscription inv : invoices.findOpenOverdueRenewals(now.minusDays(Math.min(first, demoteAfterDays)))) {
            if (!seenPartners.add(inv.getPartnerId())) continue; // oldest open invoice leads
            Partner partner = partners.findById(inv.getPartnerId()).orElse(null);
            if (partner == null || partner.isTrialPlan() || !sameText(renewalPlanOf(partner), inv.getPlanName())
                    && !sameText(partner.getPlanName(), inv.getPlanName())) continue;
            if (partner.getSubscriptionExpiry() != null && partner.getSubscriptionExpiry().isAfter(now)) {
                // Renewed by other means (admin extension, other order): nothing is overdue any more.
                invoices.closeOpenDunning(partner.getId(), now);
                continue;
            }
            LocalDateTime due = inv.getDueDate();
            int reached = 0;
            for (int d : days) if (!now.isBefore(due.plusDays(d))) reached = d;
            // One action per run: a due reminder always goes out first (the day-7 notice must not be swallowed by the
            // downgrade that becomes due in the very same run); the downgrade follows on the next run.
            if (reached > inv.getDunningStage()) {
                if (invoices.advanceDunningStage(inv.getId(), reached, now) == 1) {
                    sendReminderMail(partner, inv, reached);
                    reminders++;
                    log.info("Dunning: reminder day {} sent for partner {} invoice {}", reached, partner.getId(), inv.getOrderId());
                }
                continue;
            }
            if (now.isAfter(due.plusDays(demoteAfterDays)) && invoices.markDunningDemoted(inv.getId(), now) == 1) {
                SubscriptionExpiryJob.demoteToTrial(partners, partner);
                sendDemotedMail(partner, inv);
                demotions++;
                log.info("Dunning: partner {} downgraded to Trial, invoice {} unpaid {} days after due", partner.getId(),
                        inv.getOrderId(), demoteAfterDays);
            }
        }
        return new Result(reminders, demotions);
    }

    /** A paid purchase supersedes every other open renewal invoice: stop reminders (the upgrade flow restores the plan). */
    @Transactional
    public void closeOnPayment(Integer partnerId) {
        if (partnerId != null) invoices.closeOpenDunning(partnerId, LocalDateTime.now());
    }

    private void sendReminderMail(Partner partner, InvoiceSubscription inv, int day) {
        String to = inv.getEmail();
        if (to == null || to.isBlank()) return;
        boolean vi = isVi(partner);
        int left = Math.max(0, demoteAfterDays - day);
        String subject = vi
                ? "Nhắc thanh toán: hoá đơn gói " + inv.getPlanName() + " đã quá hạn " + day + " ngày"
                : "Payment reminder: your " + inv.getPlanName() + " invoice is " + day + " day(s) overdue";
        String body = vi
                ? "<p>Hoá đơn <b>" + inv.getOrderId() + "</b> (gói " + inv.getPlanName() + ") đã quá hạn " + day + " ngày."
                  + " Vui lòng thanh toán trong " + left + " ngày tới để giữ các tính năng trả phí; sau đó tài khoản sẽ được hạ về gói miễn phí.</p>"
                : "<p>Invoice <b>" + inv.getOrderId() + "</b> (" + inv.getPlanName() + " plan) is " + day + " day(s) overdue."
                  + " Please pay within " + left + " day(s) to keep your paid features; afterwards the account moves to the free plan.</p>";
        emailService.sendEmail(to, subject, body);
    }

    private void sendDemotedMail(Partner partner, InvoiceSubscription inv) {
        String to = inv.getEmail();
        if (to == null || to.isBlank()) return;
        boolean vi = isVi(partner);
        emailService.sendEmail(to,
                vi ? "Tài khoản đã được hạ về gói miễn phí" : "Your account was moved to the free plan",
                vi ? "<p>Hoá đơn <b>" + inv.getOrderId() + "</b> chưa được thanh toán sau " + demoteAfterDays
                        + " ngày quá hạn nên tính năng trả phí đã bị khoá. Thanh toán lại để khôi phục ngay.</p>"
                   : "<p>Invoice <b>" + inv.getOrderId() + "</b> stayed unpaid " + demoteAfterDays
                        + " days after its due date, so paid features were locked. Pay again to restore them immediately.</p>");
    }

    private static boolean isVi(Partner partner) {
        String lang = partner.getSourceLang();
        if (lang == null || lang.isBlank()) lang = LanguageResolver.fromCountry(partner.getCountry());
        return "vi".equalsIgnoreCase(lang);
    }

    private static boolean sameText(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    /** Free plan name used when downgrading. */
    static String freePlan() {
        return PlanType.TRIAL.getDisplayName();
    }
}
