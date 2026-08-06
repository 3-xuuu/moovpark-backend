package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.OnboardingStatusResponse;

/**
 * OnboardingService — tiến độ "đào tạo vận hành" bắt buộc.
 *
 * <p>Gate: CENTER phải HOÀN THÀNH các khoá Academy được đánh dấu bắt buộc trước
 * khi vận hành dashboard.</p>
 *
 * <p>WHY không còn {@code markRead}/{@code unmarkRead}?
 * → Trước đây "hoàn tất" = tự tick vào từng file PDF, ai cũng tick được mà không
 * cần đọc. Giờ tiến độ sinh ra từ việc học thật trong Academy
 * ({@code POST /api/academy/lessons/{id}/complete}), nên không còn endpoint nào
 * để tự khai đã học xong. Bảng {@code training_material_reads} vẫn nằm trong DB
 * (dữ liệu đã được migrate sang enrollment), chỉ là không ai đọc nó nữa.</p>
 */
public interface OnboardingService {

    /** Trạng thái hoàn tất đào tạo của user đang đăng nhập. */
    OnboardingStatusResponse getStatus(Integer userId);
}
