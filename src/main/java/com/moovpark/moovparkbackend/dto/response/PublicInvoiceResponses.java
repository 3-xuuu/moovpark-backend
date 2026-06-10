package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response DTO cho luong public "nhap thong tin xuat hoa don qua link email".
 */
public class PublicInvoiceResponses {

    /**
     * Tom tat don + trang thai hoa don — FE dung de hien thong tin don hang va
     * prefill form (neu khach da nhap mot phan tu truoc).
     *
     * WHY co ca {@code editable} thay vi de FE tu suy?
     *   Quy tac "co duoc sua khong" la NGHIEP VU (PAID + chua ISSUED) → phai chot
     *   o BE, single source of truth. FE chi render theo co → khong the bypass bang
     *   cach goi POST truc tiep (BE van guard lai khi submit).
     *
     * WHY KHONG tra email nguoi mua / so tien chi tiet nhay cam khac?
     *   Endpoint public (chi can token). Chi lo nhung field can de khach xac nhan
     *   "dung don cua minh" + prefill hoa don. Toi thieu hoa be mat lo thong tin.
     */
    public record InvoiceRequestView(
            String orderId,
            String planName,
            String purchaseType,
            String billingPeriod,
            BigDecimal totalAmount,
            String currency,
            String paymentStatus,   // PENDING | PAID | FAILED | CANCELLED
            LocalDateTime paymentDate,
            boolean invoiceRequested,
            String einvoiceStatus,
            boolean editable,
            // Prefill — null neu khach chua tung nhap.
            String companyName,
            String taxCode,
            String invoiceAddress,
            String invoiceEmail
    ) {}
}
