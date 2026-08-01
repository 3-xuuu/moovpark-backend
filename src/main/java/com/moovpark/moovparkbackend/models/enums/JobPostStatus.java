package com.moovpark.moovparkbackend.models.enums;

public enum JobPostStatus {
    DRAFT,      // Chưa hiển thị public — center còn đang soạn
    PUBLISHED,  // Hiển thị trên talent.moovpark.com
    CLOSED      // Đã đóng — ẩn khỏi public, application cũ vẫn giữ
}
