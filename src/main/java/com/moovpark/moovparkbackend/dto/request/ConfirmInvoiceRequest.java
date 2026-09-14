package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ConfirmInvoice — critical workflow.
 * File upload (payment proof) is handled separately as MultipartFile.
 */
public record ConfirmInvoiceRequest(
        @NotNull Integer registrationRequestId,
        BigDecimal amount,
        String note,
        Integer bankAccountIndex,
        /**
         * Số buổi HS này thực mua — linh hoạt theo từng đơn (vd lớp 20 buổi
         * nhưng HS chỉ học 4). Optional: null → BE tự resolve theo lớp
         * (class.numberOfSessions → đếm schedule → config → 10).
         */
        @Positive Integer sessions,

        /**
         * BANK_TRANSFER (mặc định khi null — giữ contract cũ) hoặc CASH.
         * BANK_TRANSFER: STK nhận + ảnh chứng từ bắt buộc. CASH: cả hai optional.
         * Online (PAYOS/VNPAY/STRIPE) không đi qua endpoint này — bị từ chối.
         */
        InvoicePaymentMethod paymentMethod,

        /** Người thực chuyển — staff gõ từ sao kê (đợt A). Toàn bộ optional. */
        String senderName,
        String senderBank,
        String senderAccountLast4,
        LocalDateTime transferredAt,
        String transferRef,

        /**
         * Xuất hóa đơn VAT (MVP — chỉ lưu yêu cầu + pháp nhân). Khi
         * invoiceRequested=true thì company/tax/email nên có (FE validate).
         */
        Boolean invoiceRequested,
        String companyName,
        String taxCode,
        String invoiceAddress,
        String invoiceEmail
) {
    /** Method hiệu lực — null từ FE cũ = chuyển khoản (hành vi trước đợt A). */
    public InvoicePaymentMethod effectiveMethod() {
        return paymentMethod != null ? paymentMethod : InvoicePaymentMethod.BANK_TRANSFER;
    }
}
