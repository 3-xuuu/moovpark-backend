package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.PaymentSenderInfo;

import java.time.LocalDateTime;

/**
 * Người thực chuyển tiền — mirror {@link PaymentSenderInfo}, dùng chung cho
 * ProofSummary (hàng chờ duyệt) và PartnerInvoiceItem (chi tiết hoá đơn).
 */
public record PaymentSenderResponse(
        String senderName,
        String senderBank,
        String senderAccountLast4,
        LocalDateTime transferredAt,
        String transferRef
) {
    public static PaymentSenderResponse from(PaymentSenderInfo s) {
        if (s == null) return null;
        return new PaymentSenderResponse(s.getSenderName(), s.getSenderBank(), s.getSenderAccountLast4(),
                s.getTransferredAt(), s.getTransferRef());
    }
}
