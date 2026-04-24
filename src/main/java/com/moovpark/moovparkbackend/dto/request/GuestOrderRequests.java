package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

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
            String guestEmail,
            @NotNull(message = "Pass type is required")
            Integer passType,
            @NotNull @Min(value = 1, message = "Quantity must be at least 1")
            Integer quantity,
            String note,
            String source
    ) {}

    /**
     * Admin: Xác nhận đơn đã thanh toán → CONFIRMED.
     */
    @Builder
    public record ConfirmGuestOrderRequest(
            String note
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
