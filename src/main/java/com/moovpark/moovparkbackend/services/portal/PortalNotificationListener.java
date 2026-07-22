package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Set;

/**
 * Gửi mail cho các sự kiện investor↔admin — xem PORTAL_NOTIFICATIONS_PLAN.md mục 3.
 * Mirror {@code SubscriptionPaidEmailListener}: AFTER_COMMIT + @Async + re-load
 * entity trong tx REQUIRES_NEW riêng (event publish trong tx nghiệp vụ gốc, entity
 * truyền thẳng sẽ detached/lazy vỡ khi listener chạy ngoài persistence context đó).
 *
 * WHY fallbackExecution=true: khác SubscriptionPaidEmailListener (publish TRONG
 * applyPaidInvoice có @Transactional), phần lớn controller portal (registration,
 * submit-review, sign, negotiate...) KHÔNG @Transactional — repository.save() tự
 * commit rồi, lúc publishEvent không còn tx đang mở. Mặc định (fallback=false)
 * AFTER_COMMIT sẽ NUỐT event khi không có tx → mail không bao giờ gửi. fallback=true
 * cho listener chạy ngay khi không có tx; nếu CÓ tx (vd initializeCenter) vẫn đợi commit.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PortalNotificationListener {

    private final InvestmentRepository investmentRepository;
    private final EmailService emailService;
    private final PortalRecipientResolver recipientResolver;

    @Value("${app.portal.url:https://portal.moovpark.com}")
    private String portalBaseUrl;

    @Value("${app.admin.url:https://admin.moovpark.com}")
    private String adminBaseUrl;

    private static final Set<PortalNotificationType> TO_ADMIN = Set.of(
            PortalNotificationType.NEW_REGISTRATION,
            PortalNotificationType.PROFILE_SUBMITTED,
            PortalNotificationType.CONTRACT_SIGNED,
            PortalNotificationType.PHYSICAL_CONTRACT_UPLOADED,
            PortalNotificationType.CLAUSE_COMMENT_FROM_INVESTOR,
            PortalNotificationType.FINANCE_APPROVED,
            PortalNotificationType.FINANCE_REJECTED
    );

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onPortalEvent(PortalNotificationEvent event) {
        Investment investment = investmentRepository.findById(event.investmentId()).orElse(null);
        if (investment == null) {
            log.warn("PortalNotification: investment not found id={} type={}", event.investmentId(), event.type());
            return;
        }

        PortalEmailTemplates.Mail mail = PortalEmailTemplates.build(
                event.type(), investment, event.payload(), adminBaseUrl, portalBaseUrl);

        if (TO_ADMIN.contains(event.type())) {
            List<String> recipients = recipientResolver.adminRecipients(investment);
            if (recipients.isEmpty()) {
                log.warn("PortalNotification: no admin recipient resolved for investment #{} type={}",
                        investment.getId(), event.type());
                return;
            }
            recipients.forEach(to -> emailService.sendEmail(to, mail.subject(), mail.html()));
        } else {
            emailService.sendEmail(recipientResolver.investorRecipient(investment), mail.subject(), mail.html());
        }
    }
}
