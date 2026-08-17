package com.moovpark.moovparkbackend.services.payment.dto;

/**
 * @param checkoutUrl   Trang thanh toán PayOS-hosted — FE redirect phụ huynh tới đây.
 * @param qrCode        Nội dung QR (chuỗi EMV, KHÔNG phải URL ảnh) — FE tự render
 *                      thành ảnh QR nếu muốn hiện trực tiếp thay vì redirect.
 * @param orderCode     Echo lại orderCode đã tạo — FE lưu để tra cứu sau.
 * @param paymentLinkId ID phía PayOS (KHÁC orderCode của ta) — cần để gọi API
 *                      huỷ/tra cứu link sau này qua chính PayOS, không phải
 *                      orderCode nội bộ.
 */
public record TuitionCheckoutResult(
        String checkoutUrl,
        String qrCode,
        Long orderCode,
        String paymentLinkId
) {}
