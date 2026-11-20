package com.moovpark.moovparkbackend.models.enums;

public enum JobPostStatus {
    DRAFT,      // Chưa hiển thị public — center còn đang soạn
    PUBLISHED,  // Hiển thị trên talent.moovpark.com
    CLOSED,     // Đã đóng — ẩn khỏi public, application cũ vẫn giữ
    PENDING_REVIEW, // Talent Lite đã gửi, chờ admin duyệt (hoặc bị bộ lọc rủi ro gắn cờ) — chưa public
    REJECTED        // Admin từ chối (có lý do) — sửa rồi gửi duyệt lại được
}
