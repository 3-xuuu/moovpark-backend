package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại vai trò mà 1 tin tuyển dụng (JobPost) nhắm tới.
 *
 * WHY tách khỏi StaffRole (thay vì tái dùng thẳng): StaffRole không có giá trị
 * TEACHER (Teacher là entity riêng, không phải 1 StaffRole). JobRoleKind = StaffRole
 * + TEACHER, dùng làm "công tắc" quyết định lúc Hire sinh ra Teacher hay Staff.
 */
public enum JobRoleKind {
    TEACHER,        // Giáo viên — Hire sinh Teacher
    RECEPTION,      // Lễ tân — Hire sinh Staff(role=RECEPTION)
    ACADEMIC,       // Học vụ — Hire sinh Staff(role=ACADEMIC)
    SALES,          // Kinh doanh — Hire sinh Staff(role=SALES)
    ACCOUNTANT,     // Kế toán — Hire sinh Staff(role=ACCOUNTANT)
    GATE_SCANNER    // Nhân viên quét cổng — Hire sinh Staff(role=GATE_SCANNER)
}
