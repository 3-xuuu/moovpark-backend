package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Tạo link thanh toán online (PayOS) cho 1 registration đã PAID (đã duyệt).
 * Mirror {@link ConfirmInvoiceRequest} TRỪ bankAccountIndex (không cần chọn —
 * STK nhận tiền do center tự cấu hình trong dashboard vendor) — xem
 * TuitionPaymentIntent javadoc.
 */
public record CreatePaymentIntentRequest(
        @NotNull @Positive BigDecimal amount,
        String note,
        @Positive Integer sessions,
        Boolean invoiceRequested,
        String companyName,
        String taxCode,
        String invoiceAddress,
        String invoiceEmail
) {}
