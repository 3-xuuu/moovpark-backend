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
    HR,             // Nhân sự — Hire sinh Staff(role=HR)
    GATE_SCANNER,   // Nhân viên quét cổng — Hire sinh Staff(role=GATE_SCANNER)

    /**
     * Vị trí không thuộc vai trò hệ thống nào (bảo vệ, tạp vụ, trợ giảng...).
     * Tên nhóm thật do trung tâm tự gõ, lưu ở {@code JobPost.roleOther}.
     *
     * <p>KHÔNG map được sang một {@code UserRole} cố định, nên lúc Hire người
     * duyệt PHẢI chọn vai trò hệ thống muốn cấp (xem JobApplicationService#hire
     * tham số {@code roleOverride}). Mọi khâu còn lại — đăng tin, hiển thị
     * public, nhận hồ sơ, kéo kanban — chạy y hệt các vai trò khác.</p>
     */
    OTHER
}
