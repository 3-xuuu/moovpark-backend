package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class EventRegistrationRequests {

    /**
     * Đăng ký sự kiện từ khách vãng lai. Có chủ đích KHÔNG bind thẳng vào entity: client không được
     * chạm tới status, ticketCode, partnerId... Service vẫn ép lại các field nhạy cảm và kẹp số người.
     */
    public record PublicRegistrationRequest(
            @NotBlank @Size(max = 255) String customerName,
            @NotBlank @Size(max = 50) String customerPhone,
            @Email @Size(max = 255) String customerEmail,
            Integer numberOfPeople,
            @Size(max = 1000) String notes,
            /** Token xác minh người thật; không bao giờ lưu hay log. */
            @Size(max = 2048) String botToken
    ) {}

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
