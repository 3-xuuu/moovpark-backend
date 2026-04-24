package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

public class GuestOrderResponses {

    /**
     * Response trả cho public (sau khi khách đặt vé thành công).
     * Chứa thông tin bank để hiển thị QR + nội dung chuyển khoản.
     */
    @Builder
    public record GuestOrderCreatedResponse(
            Integer orderId,
            String orderCode,
            String passTypeName,
            int quantity,
            BigDecimal totalAmount,
            String currencyCode,
            String bankName,
            String bankAccountNumber,
            String accountHolder,
            String bankQrUrl,
            String transferContent
    ) {}

    /**
     * Response cho Admin dashboard — danh sách đơn hàng Guest.
     */
    @Builder
    public record GuestOrderSummary(
            Integer id,
            String orderCode,
            String guestName,
            String guestPhone,
            String guestEmail,
            String passTypeName,
            int passType,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal totalAmount,
            String currencyCode,
            String bankName,
            String status,
            String note,
            String source,
            String createdAt
    ) {}

    /**
     * Response cho public: thông tin bank + ticket configs của tenant.
     * Dùng khi khách vào trang tickets để xem giá + bank info TRƯỚC KHI đặt.
     */
    @Builder
    public record PublicTicketInfo(
            List<TicketOption> tickets,
            List<BankDisplay> banks
    ) {}

    @Builder
    public record TicketOption(
            int passType,
            String passTypeName,
            BigDecimal price,
            String currencyCode,
            String marketingName,
            String marketingFeatures
    ) {}

    @Builder
    public record BankDisplay(
            String bankName,
            String accountHolder,
            String bankAccountNumber,
            String qrCodeUrl
    ) {}
}
