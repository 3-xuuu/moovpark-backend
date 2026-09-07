package com.moovpark.moovparkbackend.services.payment.dto;

import lombok.Builder;

import java.math.BigDecimal;

/**
 * Input tạo checkout thu học phí — tách khỏi {@link PaymentInitRequest} (dùng
 * cho subscription) vì 2 luồng tiền độc lập, xem TuitionPaymentGateway javadoc.
 *
 * @param orderCode     Mã đơn dạng số — PayOS yêu cầu Long (không alphanumeric
 *                      như vnp_TxnRef). Dùng thẳng {@code TuitionPaymentIntent.id}
 *                      (đã unique toàn hệ thống) — không cần tự sinh mã riêng.
 * @param amount        Số tiền ở ĐƠN VỊ CHÍNH, đúng như lưu trong DB (120.50 SGD =
 *                      {@code 120.50}, không phải 12050).
 *                      <p><b>ĐỔI 2026-09-07 (trước là {@code Long} VND nguyên):</b>
 *                      quy đổi sang con số vendor thật sự nhận là việc của
 *                      {@code TuitionPaymentGateway.toVendorAmount} — bảng
 *                      "currency không có phần lẻ" khác nhau giữa các vendor nên
 *                      caller KHÔNG được tự nhân/chia (xem javadoc hàm đó).</p>
 * @param currency      ISO 4217 viết hoa ("VND", "SGD", "USD"). Gateway tự
 *                      lowercase/uppercase theo yêu cầu vendor.
 * @param description   Hiển thị cho phụ huynh trên trang checkout.
 * @param returnUrl     Redirect sau khi thanh toán xong (family-web).
 * @param cancelUrl     Redirect khi phụ huynh huỷ.
 * @param customerEmail Email phụ huynh, nullable. Stripe dùng để prefill +
 *                      tự gửi biên lai; PayOS/VNPAY bỏ qua.
 */
@Builder
public record TuitionCheckoutRequest(
        Long orderCode,
        BigDecimal amount,
        String currency,
        String description,
        String returnUrl,
        String cancelUrl,
        String customerEmail
) {}
