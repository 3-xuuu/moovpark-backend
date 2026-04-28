package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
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
            LocalDate visitDate,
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
            LocalDate visitDate,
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

    /**
     * Response cho public pass-view page: hiển thị QR sau khi khách click link trong email.
     * <p>WHY tách record riêng thay vì re-dùng MoovPassKey entity? — Không leak DB entity ra
     * controller. Đồng thời lọc bớt các field nhạy cảm (studentId, parentId, scanLogs).</p>
     */
    @Builder
    public record GuestOrderPassView(
            String orderCode,
            String guestName,
            String passTypeName,
            int quantity,
            LocalDate visitDate,
            String partnerName,
            String partnerAddress,
            String partnerHotline,
            List<PassQrItem> passes
    ) {}

    @Builder
    public record PassQrItem(
            String keyCode,
            String qrCodeData, // base64 PNG, frontend render trực tiếp <img src="data:image/png;base64,...">
            int passType,
            String passTypeName
    ) {}
}
