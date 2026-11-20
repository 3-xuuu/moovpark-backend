package com.moovpark.moovparkbackend.services.payment.dto;

/**
 * Trang đích sau thanh toán khi người mua không đến từ MoovOS (vd nhà tuyển dụng Talent Lite quay về
 * talent.moovpark.com/employer/wallet). Null ở mọi chỗ nhận = dùng URL đã cấu hình cho cổng.
 */
public record CheckoutReturnTarget(String returnUrl, String cancelUrl) {}
