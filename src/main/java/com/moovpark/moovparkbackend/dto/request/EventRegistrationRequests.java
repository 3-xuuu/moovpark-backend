package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;

import java.time.LocalDateTime;

public class EventRegistrationRequests {

    /**
     * Admin duyệt đăng ký sự kiện.
     *
     * <p>Đợt A (COLLECTION_HUB_PLAN): event có giá → {@code paymentMethod} BANK_TRANSFER
     * (mặc định khi null) hoặc CASH. BANK_TRANSFER + trung tâm có STK → {@code bankAccountIndex}
     * bắt buộc (vị trí trong mảng gốc, xem BankAccountDetail.index). Event miễn phí bỏ qua
     * toàn bộ nhóm thanh toán. Người gửi staff gõ từ sao kê, optional.</p>
     */
    public record ApproveRegistrationRequest(
            InvoicePaymentMethod paymentMethod,
            Integer bankAccountIndex,
            String senderName,
            String senderBank,
            String senderAccountLast4,
            LocalDateTime transferredAt,
            String transferRef,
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
}
