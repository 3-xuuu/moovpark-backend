package com.moovpark.moovparkbackend.dto.email;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * View-model phang cho email "thanh toan thanh cong".
 *
 * WHY dung record DTO thay vi truyen InvoiceSubscription vao EmailService?
 *   • Tach lop: EmailService la lop ha tang (gui mail), KHONG nen biet ve JPA
 *     entity / lazy proxy. Nhan primitives → format thuan tuy, de unit test.
 *   • An toan tx: listener da extract het field trong transaction cua no roi moi
 *     dung sang email → khong rui ro lazy-load ngoai session.
 *
 * @param lang  Locale code (vi/en/zh/th/id/ms) — resolve theo country cua nguoi mua
 *              o listener. Quyet dinh ngon ngu email.
 */
public record SubscriptionPaidEmailData(
        String lang,
        String recipientEmail,
        String buyerName,
        String orderId,
        String planName,
        String purchaseType,    // UPGRADE | TOP_UP
        String billingPeriod,   // MONTHLY | YEARLY
        BigDecimal totalAmount,
        String currency,        // VND | SGD
        LocalDateTime paymentDate,
        boolean invoiceRequested,
        String companyName,
        String taxCode
) {}
