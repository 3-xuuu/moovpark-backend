package com.moovpark.moovparkbackend.services.affiliate;

/**
 * 1 khách vừa được gắn (attribute) với 1 affiliate — bất kể sau này có mua gói
 * hay không. Dùng để báo KOL "có khách mới" NGAY khi đăng ký, thay vì im lặng
 * cho tới lúc commission được duyệt (rất muộn — có thể vài tháng sau).
 */
public record AffiliateReferralCreatedEvent(Long referralId) {}
