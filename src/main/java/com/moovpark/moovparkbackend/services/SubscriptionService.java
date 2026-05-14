package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface SubscriptionService {

    /** Lấy overview: gói hiện tại + danh sách tất cả gói với pricing (cả monthly + yearly). */
    SubscriptionOverview getOverview(Integer partnerId);

    /** Tạo VNPay checkout URL để upgrade gói (cho user Việt Nam). centerCount nullable, chỉ áp dụng cho multi-center plan. */
    CheckoutResult createVnPayCheckout(String planName, BillingPeriod billingPeriod, Integer centerCount, Integer partnerId, HttpServletRequest httpRequest);

    /** Tạo Stripe Checkout Session (cho user quốc tế). */
    CheckoutResult createStripeCheckout(String planName, BillingPeriod billingPeriod, Integer centerCount, Integer partnerId);

    /**
     * Xử lý callback VNPay — full validation flow.
     *
     * WHY nhận Map toàn bộ params thay vì từng param?
     * -> Cần verify signature dựa trên ALL params. Nếu extract từng cái,
     *    caller phải tự build lại Map → redundant + dễ miss param.
     *
     * Validates:
     *   1. orderId existence + format (prefix SUB-)
     *   2. VNPay signature (HMAC-SHA512)
     *   3. Amount khớp với invoice
     *   4. Response code (00 = success, 24 = cancelled, khác = failed)
     *   5. Idempotency (đã PAID rồi → return ALREADY_PROCESSED)
     */
    CallbackResult handleVnPayCallback(Map<String, String> params);

    /**
     * Xử lý callback Stripe — verify session và upgrade plan.
     *
     * WHY endpoint riêng ngoài webhook?
     * -> Webhook không reach được localhost trong dev.
     *    Endpoint này là fallback: frontend gọi sau khi user redirect về với session_id.
     *    Stripe.retrieve() sẽ verify session thực sự tồn tại + status = complete.
     */
    CallbackResult handleStripeCallback(String sessionId);
}
