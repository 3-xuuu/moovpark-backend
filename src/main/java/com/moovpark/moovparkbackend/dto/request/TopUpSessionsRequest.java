package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Request nạp thêm buổi vào 1 MoovPass Session Pass hiện có.
 * {@code amount} optional — lớn hơn 0 thì ghi nhận doanh thu và luôn tạo invoice
 * giao dịch; không có hoặc bằng 0 thì chỉ cộng buổi.
 *
 * Invoice fields (optional): {@code invoiceRequested} chỉ thể hiện yêu cầu xuất
 * VAT. Khi true, FE gửi kèm thông tin pháp nhân và amount phải lớn hơn 0.
 * Mirror pattern của ConfirmInvoiceRequest (registration flow).
 */
public record TopUpSessionsRequest(
        @NotNull @Positive Integer additionalSessions,
        BigDecimal amount,
        String note,
        /** Index tài khoản ngân hàng nhận tiền (trong list của ROOT tenant). */
        Integer bankAccountIndex,

        /**
         * Yêu cầu xuất hóa đơn VAT — khi true, company/tax/email phải có
         * (FE validate). BE tạo Invoice record gắn với moovPassKeyId.
         */
        Boolean invoiceRequested,
        String companyName,
        String taxCode,
        String invoiceAddress,
        String invoiceEmail
) {}
