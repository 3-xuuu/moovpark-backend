package com.moovpark.moovparkbackend.models.enums;

/** Xem migration V20260905_03 — không có trạng thái trung gian "đã duyệt chưa xoá". */
public enum DataDeletionRequestStatus {
    PENDING,
    COMPLETED,
    REJECTED,
    /** TC-C-17: phụ huynh tự rút yêu cầu khi còn PENDING. Không đụng dữ liệu học viên. */
    CANCELLED
}
