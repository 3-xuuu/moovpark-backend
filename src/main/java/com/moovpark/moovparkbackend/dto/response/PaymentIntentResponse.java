package com.moovpark.moovparkbackend.dto.response;

/**
 * @param intentId    TuitionPaymentIntent.id — cũng chính là orderCode gửi PayOS.
 * @param checkoutUrl Trang thanh toán PayOS-hosted — gửi link này cho phụ huynh.
 * @param qrCode      Chuỗi EMV QR (KHÔNG phải URL ảnh) — FE tự render nếu muốn hiện QR trực tiếp.
 */
public record PaymentIntentResponse(
        Long intentId,
        String checkoutUrl,
        String qrCode
) {}
