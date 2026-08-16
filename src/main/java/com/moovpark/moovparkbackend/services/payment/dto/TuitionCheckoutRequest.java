package com.moovpark.moovparkbackend.services.payment.dto;

import lombok.Builder;

/**
 * Input tạo checkout thu học phí — tách khỏi {@link PaymentInitRequest} (dùng
 * cho subscription) vì 2 luồng tiền độc lập, xem TuitionPaymentGateway javadoc.
 *
 * @param orderCode   Mã đơn dạng số — PayOS yêu cầu Long (không alphanumeric
 *                    như vnp_TxnRef). Dùng thẳng registrationRequestId (đã
 *                    unique toàn hệ thống) — không cần tự sinh mã riêng.
 * @param amount      Số tiền VND (PayOS chỉ hỗ trợ VND, không nhân/chia đơn vị
 *                    như VNPAY).
 * @param description Hiển thị cho phụ huynh trên trang checkout.
 * @param returnUrl   Redirect sau khi thanh toán xong (family-web).
 * @param cancelUrl   Redirect khi phụ huynh huỷ.
 */
@Builder
public record TuitionCheckoutRequest(
        Long orderCode,
        Long amount,
        String description,
        String returnUrl,
        String cancelUrl
) {}
