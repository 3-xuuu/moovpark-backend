package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

public class VatInvoiceRequestResponses {

    /**
     * Một dòng "yêu cầu xuất VAT" gộp từ Guest Order + Event Registration — hai nguồn
     * khác bảng nhưng cùng 5 field invoice_* (xem V20260609_02 + V20260827_01). Kế toán
     * chỉ cần biết ai yêu cầu, thông tin công ty và trạng thái đã xuất hay chưa; không
     * cần biết chi tiết vé/sự kiện.
     */
    @Builder
    public record VatInvoiceRequestItem(
            /** "GUEST_ORDER" hoặc "EVENT_REGISTRATION" — dùng lại khi gọi markIssued. */
            String sourceType,
            Integer sourceId,
            /** Mã tra cứu hiển thị cho kế toán (orderCode hoặc ticketCode/registration id). */
            String reference,
            String customerName,
            String customerPhone,
            String customerEmail,
            BigDecimal amount,
            String currencyCode,
            String companyName,
            String taxCode,
            String invoiceAddress,
            String invoiceEmail,
            String createdAt,
            boolean invoiceIssued,
            String invoiceIssuedAt
    ) {}
}
