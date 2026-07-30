package com.moovpark.moovparkbackend.models.enums;

/**
 * Nguồn tạo ra bản ghi điểm danh.
 *
 * <p>WHY tồn tại: bảng {@code attendances} có 3 writer — teacher app (Flutter),
 * teacher-web, và {@code MoovPassServiceImpl} (quét cổng tự ghi PRESENT). Nếu
 * không tách nguồn thì báo cáo "tỉ lệ giáo viên tuân thủ điểm danh" sẽ đếm cả
 * bản ghi do máy quét sinh ra → số liệu sai mà rất khó phát hiện.</p>
 */
public enum AttendanceSource {
    /** Giáo viên điểm danh thủ công (app hoặc teacher-web). */
    TEACHER,
    /** Tự động sinh khi quét MoovPass ở cổng. */
    MOOVPASS_SCAN
}
