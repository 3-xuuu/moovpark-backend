package com.moovpark.moovparkbackend.services.payment.dto;

import com.moovpark.moovparkbackend.services.payment.PaymentProvider;

/**
 * Kết quả tạo checkout — URL để FE redirect user sang gateway.
 *
 * @param paymentUrl       URL đầy đủ FE bấm window.location.href
 * @param provider         Tag để FE biết loại gateway (đôi khi cần render UI khác nhau)
 * @param providerOrderRef ID phía provider (Stripe Session ID, VNPAY null vì chưa tạo)
 */
public record PaymentInitResult(
        String paymentUrl,
        PaymentProvider provider,
        String providerOrderRef
) {
    public static PaymentInitResult of(PaymentProvider provider, String url) {
        return new PaymentInitResult(url, provider, null);
    }

    public static PaymentInitResult of(PaymentProvider provider, String url, String providerRef) {
        return new PaymentInitResult(url, provider, providerRef);
    }
}
