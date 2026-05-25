package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho /admin/system/invoices.
 *
 * WHY tach file rieng thay vi nhet vao SubscriptionResponses?
 *   SubscriptionResponses phuc vu user-facing flow (overview, plan info).
 *   Admin invoice listing co audience + concern khac (audit, manual e-invoice
 *   workflow). Tach giup mod code o 1 noi khong scroll qua user-facing DTOs.
 */
public class AdminInvoiceResponses {

    /**
     * 1 row trong bang invoice cua admin.
     *
     * WHY include CA company info LAN partner info?
     *   - Company (companyName/taxCode/invoiceEmail): de admin copy/paste sang
     *     portal MISA/VNPT xuat hoa don thu cong. Day la field load-bearing
     *     cua trang nay.
     *   - Partner (name/email): de admin biet "ai mua" — context kiem tra,
     *     contact lai khi MST sai.
     *
     * WHY tra BigDecimal cho totalAmount thay vi Long?
     *   Entity dung BigDecimal (precision 18,0). Tra Long can co convert se mat
     *   precision neu tuong lai support currency le (USD cents da co cot rieng).
     *   FE Number() handle BigDecimal serialize as plain number OK voi gia tri
     *   nay (< 2^53). Khong over-engineer.
     */
    public record AdminInvoiceItem(
            Integer id,
            String orderId,
            String paymentStatus,
            String purchaseType,
            String planName,
            String billingPeriod,
            BigDecimal totalAmount,
            String currency,
            LocalDateTime createdAt,
            LocalDateTime paymentDate,
            String transactionId,

            // Buyer (partner)
            Integer partnerId,
            String partnerName,
            String buyerEmail,
            String country,

            // Corporate invoice
            Boolean invoiceRequested,
            String companyName,
            String taxCode,
            String invoiceEmail,
            String billingAddress,
            String einvoiceStatus
    ) {}

    /**
     * Page wrapper — KHONG dung Spring Page<> truc tiep vi serialize ra co
     * 12 field internal khong can ("pageable", "sort", "first", "last", etc.).
     * DTO go gon hon, FE chi can du info de phan trang.
     */
    public record AdminInvoicePage(
            List<AdminInvoiceItem> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    /**
     * Stats widget cho header trang admin invoices.
     *
     * WHY 3 counter rieng thay vi tra 1 Map<String, Long>?
     *   Type-safe + autocomplete o FE. Map<> can guess key, de typo. Record
     *   record co structure ro rang, generated TS type tu OpenAPI cung dep.
     */
    public record InvoiceStats(
            long pendingEinvoice,   // user yeu cau xuat, admin chua xuat
            long issuedEinvoice,    // da xuat thanh cong
            long failedEinvoice     // admin thu xuat nhung loi (MST sai, etc.)
    ) {}
}
