package com.moovpark.moovparkbackend.models.enums;

/** Kênh khách hàng bị gắn (attributed) với 1 affiliate. */
public enum AffiliateAttributionSource {
    /** Click link giới thiệu → cookie 90 ngày → đăng ký trong hạn cookie. */
    LINK,
    /** Khách tự nhập mã giới thiệu ở form đăng ký. */
    MANUAL,
    /** SYSTEM_ADMIN gán tay (chốt deal qua điện thoại/Hyper Live). */
    ADMIN
}
