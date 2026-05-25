package com.moovpark.moovparkbackend.services.payment.dto;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;

import java.util.Map;

/**
 * Bridge DTO từ SubscriptionService → PaymentService.
 *
 * WHY tách layer này?
 * -> SubscriptionService chịu trách nhiệm "tính giá + build invoice" (business),
 *    PaymentService chịu trách nhiệm "gọi gateway tạo URL" (infrastructure).
 *    Subscription KHÔNG cần biết VNPAY/Stripe; Payment KHÔNG cần biết plan logic.
 *    CheckoutPreparation là contract trung gian, gọn nhẹ.
 *
 * @param invoice     Invoice đã build, CHƯA save (PaymentService quyết định save khi nào)
 * @param amount      Số tiền user phải trả, đơn vị NHỎ NHẤT theo currency (VND nguyên, SGD/USD cents)
 * @param currency    ISO 4217 — "VND" hoặc "SGD"
 * @param description Mô tả dùng cho gateway (Stripe product name, VNPAY OrderInfo)
 * @param metadata    Key-value gắn vào gateway (planName, billingPeriod, purchaseType)
 */
public record CheckoutPreparation(
        InvoiceSubscription invoice,
        long amount,
        String currency,
        String description,
        Map<String, String> metadata
) {}
