package com.moovpark.moovparkbackend.services.payment.dto;

import lombok.Builder;

import java.util.Map;

/**
 * Input đồng nhất khi tạo checkout, mọi gateway đều nhận format này.
 *
 * WHY tách DTO thay vì truyền nhiều tham số?
 * -> Gateway VNPAY cần IP, Stripe không. Stripe cần metadata, VNPAY không.
 *    Dùng 1 DTO chung + field nullable → caller chỉ build field cần thiết,
 *    không bị ép truyền tham số rác.
 *
 * @param orderId       ID đơn hàng nội bộ (sẽ pass-through vào provider để đối chiếu callback)
 * @param amount        Số tiền (đơn vị nhỏ nhất theo currency: VND nguyên, SGD/USD cents)
 * @param currency      ISO 4217 (VND, SGD, USD…) — VNPAY chỉ chấp nhận VND
 * @param description   Mô tả cho user thấy trên màn hình gateway (Stripe dùng làm product name)
 * @param clientIp      IP của user lúc bấm thanh toán — VNPAY bắt buộc, Stripe ignore
 * @param locale        Ngôn ngữ hiển thị trên gateway ("vn"/"en"); null → default
 * @param metadata      Key-value gắn kèm đơn (Stripe: lưu vào Session metadata để webhook lấy lại;
 *                      VNPAY: ignore vì spec không hỗ trợ custom field). Null hoặc empty đều OK.
 * @param returnUrl     Tuỳ chọn: trang đích sau khi thanh toán xong, thay cho URL cấu hình sẵn (VNPAY, PayPal). Dùng khi người
 *                      mua đến từ site khác MoovOS, vd nhà tuyển dụng Talent Lite quay về talent.moovpark.com. Null = dùng cấu hình.
 * @param cancelUrl     Tuỳ chọn: trang đích khi khách huỷ (PayPal). Null = dùng cấu hình.
 */
@Builder
public record PaymentInitRequest(
        String orderId,
        long amount,
        String currency,
        String description,
        String clientIp,
        String locale,
        Map<String, String> metadata,
        String returnUrl,
        String cancelUrl
) {}
