package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.GuestOrderRequests.*;
import com.moovpark.moovparkbackend.dto.response.GuestOrderResponses.*;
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
     * Admin: Danh sách đơn hàng Guest theo partner.
     */
    Page<GuestOrderSummary> getOrders(int partnerId, String status, int page, int size);

    /**
     * Admin: Xác nhận đơn đã thanh toán → CONFIRMED.
     */
    void confirmOrder(int orderId, int partnerId, ConfirmGuestOrderRequest request);

    /**
     * Admin: Cập nhật status (cancel, etc.)
     */
    void updateOrderStatus(int orderId, int partnerId, UpdateGuestOrderStatusRequest request);
}
