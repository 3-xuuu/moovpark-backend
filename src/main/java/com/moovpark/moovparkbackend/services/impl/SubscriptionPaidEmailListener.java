package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.email.SubscriptionPaidEmailData;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.SubscriptionPaidEvent;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Listener gui email xac nhan thanh toan subscription.
 *
 * WHY @TransactionalEventListener(AFTER_COMMIT) + @Async?
 *   • AFTER_COMMIT: event duoc publish TRONG transaction cua applyPaidInvoice.
 *     Neu gui email ngay (default @EventListener) ma sau do tx rollback (vd
 *     cascadePlanToChildren throw) → khach nhan email "thanh cong" nhung DB
 *     khong nang cap → mat dong bo nghiem trong. Cho commit xong moi gui.
 *   • @Async: gui mail qua SMTP ~vai tram ms. Khong block payment callback/IPN
 *     (VNPAY co timeout → tra RspCode cham se bi danh dau IPN fail).
 *
 * WHY re-load invoice trong listener thay vi nhan entity qua event?
 *   AFTER_COMMIT chay ngoai persistence context goc. Entity truyen vao se la
 *   detached → cham lazy field (partner) se nem LazyInitializationException.
 *   Re-load bang orderId trong tx REQUIRES_NEW rieng = an toan, va vi da
 *   AFTER_COMMIT nen chac chan doc duoc state PAID moi nhat.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionPaidEmailListener {

    private final InvoiceSubscriptionRepository invoiceRepository;
    private final EmailService emailService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onSubscriptionPaid(SubscriptionPaidEvent event) {
        InvoiceSubscription invoice = invoiceRepository.findByOrderId(event.orderId()).orElse(null);
        if (invoice == null) {
            log.warn("SubscriptionPaidEmail: invoice not found orderId={}", event.orderId());
            return;
        }

        // Defence: chi gui khi that su PAID (tranh gui nham neu event lac).
        if (!"PAID".equalsIgnoreCase(invoice.getPaymentStatus())) {
            log.warn("SubscriptionPaidEmail: skip — orderId={} status={}",
                    event.orderId(), invoice.getPaymentStatus());
            return;
        }

        String recipient = invoice.getEmail();
        if (recipient == null || recipient.isBlank()) {
            log.warn("SubscriptionPaidEmail: skip — orderId={} co email rong", event.orderId());
            return;
        }

        SubscriptionPaidEmailData data = new SubscriptionPaidEmailData(
                resolveLang(invoice),
                recipient,
                buyerName(invoice),
                invoice.getOrderId(),
                invoice.getPlanName(),
                invoice.getPurchaseType(),
                invoice.getBillingPeriod() != null ? invoice.getBillingPeriod().name() : null,
                invoice.getTotalAmount(),
                invoice.getCurrency(),
                invoice.getDisplayAmount(),
                invoice.getDisplayCurrency(),
                invoice.getPaymentDate(),
                Boolean.TRUE.equals(invoice.getInvoiceRequested()),
                invoice.getCompanyName(),
                invoice.getTaxCode());

        emailService.sendSubscriptionPaidEmail(data);
        log.info("SubscriptionPaidEmail queued: orderId={}, to={}", event.orderId(), recipient);
    }

    /**
     * Resolve ngon ngu email theo nguoi mua.
     *
     * WHY uu tien Partner.sourceLang truoc, roi moi fromCountry?
     *   sourceLang la canonical truth set luc tao account (mirror TranslationListener).
     *   Nhung account cu co the chua migrate (sourceLang null) → fallback derive lai
     *   tu Partner.country qua LanguageResolver (cung map voi luc tao account).
     *   Het ca 2 → LanguageResolver default "en" (brand quoc te).
     *
     * WHY doc qua getPartner() (lazy) duoc?
     *   Listener chay trong @Transactional(REQUIRES_NEW) → session con mo, lazy load OK.
     */
    private String resolveLang(InvoiceSubscription inv) {
        Partner partner = inv.getPartner();
        if (partner != null) {
            String src = partner.getSourceLang();
            if (src != null && !src.isBlank()) return src;
            return LanguageResolver.fromCountry(partner.getCountry());
        }
        // Khong co partner (hiem) → thu country snapshot tren invoice, cuoi cung default.
        return LanguageResolver.fromCountry(inv.getCountry());
    }

    /** Ten hien thi nguoi mua — uu tien fullName, fallback ten cong ty roi email. */
    private String buyerName(InvoiceSubscription inv) {
        if (inv.getFullName() != null && !inv.getFullName().isBlank()) return inv.getFullName();
        if (inv.getCompanyName() != null && !inv.getCompanyName().isBlank()) return inv.getCompanyName();
        return inv.getEmail();
    }
}
