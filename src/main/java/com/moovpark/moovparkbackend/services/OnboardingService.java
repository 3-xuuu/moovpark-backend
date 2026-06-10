package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.OnboardingStatusResponse;

/**
 * OnboardingService — quản lý tiến độ "đào tạo vận hành" bắt buộc của partner.
 *
 * <p>Gate: CENTER phải đọc hết các tài liệu đào tạo bắt buộc (file mandatory,
 * lọc theo ngôn ngữ) trước khi được vận hành dashboard.</p>
 */
public interface OnboardingService {

    /** Trạng thái hoàn tất đào tạo của partner thuộc {@code userId} đang đăng nhập. */
    OnboardingStatusResponse getStatus(Integer userId);

    /** Đánh dấu partner đã đọc 1 file đào tạo (idempotent). */
    void markRead(Integer userId, Integer attachmentId);

    /** Bỏ đánh dấu đã đọc (cho phép sửa). */
    void unmarkRead(Integer userId, Integer attachmentId);
}
