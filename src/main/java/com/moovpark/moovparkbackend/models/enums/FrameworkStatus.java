package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời một phiên bản khung đánh giá ({@code assessment_frameworks.status}, V55). */
public enum FrameworkStatus {
    /** Đang soạn, sửa được. */
    DRAFT,
    /** Đã công bố: bất biến, dùng cho kỳ mới. */
    PUBLISHED,
    /** Bị phiên bản công bố sau thay thế; phiếu đã tạo vẫn tham chiếu và tính theo phiên bản này. */
    ARCHIVED
}
