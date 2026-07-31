package com.moovpark.moovparkbackend.services.affiliate;

/**
 * 1 KOL vừa tự nộp hồ sơ đăng ký (status=PENDING), chờ SYSTEM_ADMIN duyệt.
 *
 * WHY event riêng thay vì tái dùng AffiliateAccountDecidedEvent?
 * -> Decided là hành động CỦA ADMIN (duyệt/từ chối), Registered là hành động
 *    CỦA KOL (nộp hồ sơ) — 2 thời điểm, 2 người nhận mail khác nhau (đây chỉ
 *    báo admin có việc cần duyệt, không gửi gì cho KOL vì họ vừa tự bấm submit).
 */
public record AffiliateAccountRegisteredEvent(Long accountId) {}
