package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.GuestOrderRequests.*;
import com.moovpark.moovparkbackend.dto.response.GuestOrderResponses.*;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import org.springframework.data.domain.Page;

public interface GuestOrderService {

    /**
     * Public: Lấy thông tin ticket (giá + bank) cho landing page.
     */
    PublicTicketInfo getPublicTicketInfo(String slug);

    /**
     * Public: Khách web đặt vé → tạo GuestOrder PENDING.
     * Returns: Thông tin bank + mã đơn để khách chuyển khoản.
     */
    GuestOrderCreatedResponse createOrder(String slug, CreateGuestOrderRequest request);

    /**
     * Public: tạo link thanh toán online (PayOS) cho order PENDING — thay thế
     * chuyển khoản tay. Chỉ hỗ trợ đơn VND (PayOS không nhận currency khác).
     */
    PaymentIntentResponse createPaymentIntent(int orderId);

    /**
     * Admin: Danh sách đơn hàng Guest theo partner.
     */
    Page<GuestOrderSummary> getOrders(int partnerId, String status, int page, int size);

    /**
     * Admin: Xác nhận đơn đã thanh toán → CONFIRMED.
     */
    /** @param staffUserId users.id của staff xác nhận — ghi Invoice.confirmedBy (đợt A). */
    void confirmOrder(int orderId, int partnerId, ConfirmGuestOrderRequest request, Integer staffUserId);

    /**
     * Admin: Cập nhật status (cancel, etc.)
     */
    void updateOrderStatus(int orderId, int partnerId, UpdateGuestOrderStatusRequest request);

    /**
     * Admin: Gửi lại email Moov Pass cho đơn đã CONFIRMED.
     * <p>WHY: Email gửi qua SMTP @Async — có thể fail âm thầm (rate limit, spam folder).
     * Endpoint này load lại key cũ + render lại email, KHÔNG tạo key mới
     * (tránh lãng phí key + giữ nguyên QR code khách đã có).</p>
     */
    void resendPassEmail(int orderId, int partnerId);

    /**
     * Public: Khách click link trong email → load pass + QR để hiển thị.
     * <p>Chỉ trả khi order đã CONFIRMED — các trạng thái khác → ResourceNotFoundException
     * (không leak rằng order tồn tại nhưng chưa confirm).</p>
     */
    GuestOrderPassView getPassesByOrderCode(String orderCode);
}
