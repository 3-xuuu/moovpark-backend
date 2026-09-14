package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Request nạp thêm buổi vào 1 MoovPass Session Pass hiện có.
 * {@code amount} optional — lớn hơn 0 thì ghi nhận doanh thu và luôn tạo invoice
 * giao dịch; không có hoặc bằng 0 thì chỉ cộng buổi.
 *
 * Invoice fields (optional): {@code invoiceRequested} chỉ thể hiện yêu cầu xuất
 * VAT. Khi true, FE gửi kèm thông tin pháp nhân và amount phải lớn hơn 0.
 * Mirror pattern của ConfirmInvoiceRequest (registration flow).
 *
 * Đợt A (COLLECTION_HUB_PLAN): khi amount > 0, {@code paymentMethod} BANK_TRANSFER
 * (mặc định khi null) hoặc CASH; BANK_TRANSFER + có STK → bankAccountIndex bắt buộc.
 * Người gửi staff gõ từ sao kê, optional.
 */
public record TopUpSessionsRequest(
        @NotNull @Positive Integer additionalSessions,
        BigDecimal amount,
        String note,
        /** Index tài khoản ngân hàng nhận tiền (trong list của ROOT tenant). */
        Integer bankAccountIndex,

        InvoicePaymentMethod paymentMethod,
        String senderName,
        String senderBank,
        String senderAccountLast4,
        LocalDateTime transferredAt,
        String transferRef,

        /**
         * Yêu cầu xuất hóa đơn VAT — khi true, company/tax/email phải có
         * (FE validate). BE tạo Invoice record gắn với moovPassKeyId.
         */
        Boolean invoiceRequested,
        String companyName,
        String taxCode,
        String invoiceAddress,
        String invoiceEmail
) {
    public InvoicePaymentMethod effectiveMethod() {
        return paymentMethod != null ? paymentMethod : InvoicePaymentMethod.BANK_TRANSFER;
    }
}
