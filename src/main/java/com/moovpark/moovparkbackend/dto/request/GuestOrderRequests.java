package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class GuestOrderRequests {

    /**
     * Public: Khách web đặt vé.
     * WHY không cần tenantId? → Slug resolve từ URL path, không trust client gửi id.
     */
    @Builder
    public record CreateGuestOrderRequest(
            @NotBlank(message = "Name is required")
            String guestName,
            @NotBlank(message = "Phone is required")
            String guestPhone,
            // WHY @NotBlank: email là channel duy nhất giao Moov Pass (QR) cho khách —
            // bắt buộc để pipeline confirm → sendPassEmail không bao giờ rơi vào nhánh skip.
            @NotBlank(message = "Email is required")
            @Email(message = "Email format is invalid")
            String guestEmail,
            @NotNull(message = "Pass type is required")
            Integer passType,
            @NotNull @Min(value = 1, message = "Quantity must be at least 1")
            Integer quantity,
            // WHY: Khách phải chọn ngày đến để trung tâm sắp xếp slot.
            // @FutureOrPresent: không cho đặt vé cho ngày quá khứ.
            @NotNull(message = "Visit date is required")
            @FutureOrPresent(message = "Visit date must be today or in the future")
            LocalDate visitDate,
            String note,
            String source
    ) {}

    /**
     * Admin: Xác nhận đơn đã thanh toán → CONFIRMED.
     * Invoice fields tuỳ chọn — chỉ lưu khi invoiceRequested=true.
     *
     * <p>Đợt A (COLLECTION_HUB_PLAN): {@code paymentMethod} BANK_TRANSFER (mặc định khi
     * null — khách đã quét VietQR vào STK freeze trên order) hoặc CASH. Người gửi staff
     * gõ từ sao kê, toàn bộ optional. STK nhận KHÔNG chọn lại — lấy snapshot trên order.</p>
     */
    @Builder
    public record ConfirmGuestOrderRequest(
            String note,
            InvoicePaymentMethod paymentMethod,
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
        public static ConfirmGuestOrderRequest empty() {
            return ConfirmGuestOrderRequest.builder().build();
        }

        public InvoicePaymentMethod effectiveMethod() {
            return paymentMethod != null ? paymentMethod : InvoicePaymentMethod.BANK_TRANSFER;
        }
    }

    /**
     * Admin: Cập nhật status (CANCELLED, etc.)
     */
    @Builder
    public record UpdateGuestOrderStatusRequest(
            @NotBlank(message = "Status is required")
            String status
    ) {}
}
