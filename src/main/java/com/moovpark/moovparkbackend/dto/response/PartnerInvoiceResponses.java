package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho trang /admin/invoices của partner (học phí + top-up MoovPass). */
public class PartnerInvoiceResponses {

    /**
     * Item đơn lẻ — gộp cả REGISTRATION và MOOVPASS_TOPUP trong 1 DTO.
     *
     * WHY sourceType thay vì 2 list riêng?
     *   FE cần render 1 bảng duy nhất với badge nguồn gốc. Client phân biệt
     *   bằng sourceType để show icon/label. Đơn giản hơn 2 endpoint.
     */
    public record PartnerInvoiceItem(
            Integer id,
            /** REGISTRATION | MOOVPASS_TOPUP */
            String sourceType,
            /** registrationRequestId HOẶC moovPassKeyId tùy sourceType. */
            Integer sourceId,
            Integer partnerId,
            BigDecimal amount,
            String note,
            /** InvoiceStatus: PENDING | CONFIRMED */
            String status,
            LocalDateTime confirmedAt,
            LocalDateTime createdAt,
            boolean invoiceRequested,
            String companyName,
            String taxCode,
            String invoiceAddress,
            String invoiceEmail,
            /** NONE | PENDING | ISSUED | FAILED */
            String einvoiceStatus,
            /** Số hoá đơn điện tử kế toán nhập khi đánh dấu ISSUED; null khi chưa xuất. */
            String einvoiceNumber,
            /** Từ RegistrationRequest.student.fullName HOẶC MoovPassKey.student.fullName */
            String studentName,
            /** Từ RegistrationRequest.classEntity.className HOẶC MoovPassKey.classEntity.className */
            String className,
            /** Chỉ có khi sourceType=MOOVPASS_TOPUP — keyCode để nhận dạng thẻ. */
            String keyCode,
            String currency,

            // ── Chứng cứ thanh toán (đợt A, docs/COLLECTION_HUB_PLAN.md) ──
            /** REGISTRATION: parent.fullName. Nguồn khác null (guest/event = studentName đã là tên khách). */
            String parentName,
            /** BANK_TRANSFER | CASH | PAYOS | VNPAY | STRIPE | null (invoice cũ không chứng cứ). */
            String paymentMethod,
            String paymentProvider,
            String paymentReference,
            String paymentProofUrl,
            /** STK nhận snapshot lúc xác nhận — null với CASH / online / invoice cũ. */
            String receivingBankName,
            String receivingAccountNumber,
            String receivingAccountHolder,
            PaymentSenderResponse sender,
            Integer confirmedBy,
            /** users.fullName (fallback username) của staff xác nhận; null = webhook tự động. */
            String confirmedByName,
            /** Why the invoice was cancelled (TC-E-03); null otherwise. */
            String cancelReason,
            /** E-invoice number this one replaces after a VAT reissue; null when never reissued. */
            String einvoiceReplacesNumber
    ) {}

    public record PartnerInvoicePage(
            List<PartnerInvoiceItem> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}
