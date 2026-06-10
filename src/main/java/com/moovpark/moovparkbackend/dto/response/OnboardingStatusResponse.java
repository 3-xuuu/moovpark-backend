package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Trạng thái hoàn tất đào tạo vận hành của partner hiện tại.
 *
 * @param completed     true nếu đã đọc hết file bắt buộc (hoặc không có file bắt buộc nào).
 * @param requiredTotal tổng số file bắt buộc (đã lọc theo ngôn ngữ partner + 'all').
 * @param readCount     số file bắt buộc partner đã tick "đã đọc".
 * @param readIds       danh sách id file partner đã đọc (để FE đánh dấu checkbox).
 */
public record OnboardingStatusResponse(
        boolean completed,
        int requiredTotal,
        int readCount,
        List<Integer> readIds
) {}
