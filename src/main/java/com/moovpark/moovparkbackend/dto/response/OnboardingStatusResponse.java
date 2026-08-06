package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Trạng thái hoàn tất đào tạo vận hành của người dùng hiện tại.
 *
 * <p>Từ 2026-08-06 nguồn dữ liệu là KHOÁ HỌC Academy (khoá bật cờ
 * {@code is_mandatory}), không còn là từng file tài liệu của train.moovpark.com.
 * "Hoàn tất" giờ có nghĩa là học xong khoá, không phải tick vào một file PDF.</p>
 *
 * @param completed     true nếu đã hoàn thành hết khoá bắt buộc (hoặc không có khoá nào).
 * @param requiredTotal tổng số khoá bắt buộc áp dụng cho người dùng này.
 * @param completedCount số khoá bắt buộc đã hoàn thành.
 * @param pendingSlugs  slug các khoá còn dang dở — FE dựng thẳng link "Học ngay"
 *                      tới đúng khoá đầu tiên thay vì đổ người dùng ra trang chủ.
 */
public record OnboardingStatusResponse(
        boolean completed,
        int requiredTotal,
        int completedCount,
        List<String> pendingSlugs
) {}
