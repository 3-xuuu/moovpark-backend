package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Request nạp thêm buổi vào 1 MoovPass Session Pass hiện có.
 * {@code amount} optional — có thì ghi nhận doanh thu, không thì chỉ cộng buổi.
 *
 * Invoice fields (optional): khi {@code invoiceRequested=true}, FE gửi kèm
 * thông tin pháp nhân — BE tạo Invoice record gắn với moov_pass_key_id.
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
