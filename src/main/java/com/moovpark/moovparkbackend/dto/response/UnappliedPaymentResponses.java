package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Màn kế toán "Tiền chưa áp được" (docs/VONG_DOI_HOC_VIEN_PLAN.md, Đợt 0 / B3). */
public final class UnappliedPaymentResponses {

    private UnappliedPaymentResponses() {}

    /**
     * @param paidAmountVendor số tiền vendor báo về theo ĐƠN VỊ CỦA VENDOR (VND nguyên; Stripe = đơn vị nhỏ nhất)
     *                         — so với {@code expectedAmount} (đơn vị hiển thị) để biết sai số tiền hay không.
     */
    public record Row(
            Integer id,
            Integer partnerId,
            String partnerName,
            Long intentId,
            String sourceType,
            Integer sourceRefId,
            String provider,
            String transactionId,
            Long paidAmountVendor,
            BigDecimal expectedAmount,
            String currencyCode,
            String reason,
            String status,
            String resolution,
            String resolutionNote,
            LocalDateTime createdAt,
            LocalDateTime resolvedAt) {}
}
