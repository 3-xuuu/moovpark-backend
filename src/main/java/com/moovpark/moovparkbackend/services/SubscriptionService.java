package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import jakarta.servlet.http.HttpServletRequest;

public interface SubscriptionService {

    /** Lấy overview: gói hiện tại + danh sách tất cả gói với pricing. */
    SubscriptionOverview getOverview(Integer partnerId);

    /** Tạo VNPay checkout URL để upgrade gói (cho user Việt Nam). */
    CheckoutResult createVnPayCheckout(String planName, Integer partnerId, HttpServletRequest httpRequest);

    /** Tạo Stripe Checkout Session (cho user quốc tế). */
    CheckoutResult createStripeCheckout(String planName, Integer partnerId);

    /** Xử lý sau khi VNPay IPN confirm thành công — upgrade Partner plan. */
    void handleVnPaySuccess(String orderId);

    /** Xử lý sau khi Stripe webhook confirm thành công. */
    void handleStripeSuccess(String sessionId);
}
