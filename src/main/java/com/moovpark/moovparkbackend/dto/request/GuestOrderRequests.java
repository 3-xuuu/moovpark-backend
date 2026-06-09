package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.time.LocalDate;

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
     */
    @Builder
    public record ConfirmGuestOrderRequest(
            String note,
            Boolean invoiceRequested,
            String companyName,
            String taxCode,
            String invoiceAddress,
            String invoiceEmail
    ) {}

    /**
     * Admin: Cập nhật status (CANCELLED, etc.)
     */
    @Builder
    public record UpdateGuestOrderStatusRequest(
            @NotBlank(message = "Status is required")
            String status
    ) {}
}
