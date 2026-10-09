package com.moovpark.moovparkbackend.models.enums;

/**
 * Phân loại vai trò nhân viên trong Partner.
 * WHY: .NET legacy tách 4 bảng (Staff, Reception, Academic, Sales) với schema gần y hệt.
 * Java gộp thành 1 entity Staff + Enum discriminator, giảm ~75% code lặp.
 */
public enum StaffRole {
    RECEPTION,      // Lễ tân — quản lý học viên, đăng ký, MoovPass
    ACADEMIC,       // Học vụ — quản lý chương trình, khóa học, bài học
    SALES,          // Kinh doanh — quản lý bán hàng, marketplace
    ACCOUNTANT,     // Kế toán — quản lý hóa đơn (học phí/MoovPass + lịch sử mua gói)
    HR,             // Nhân sự — đăng tin tuyển dụng, hồ sơ ứng viên, phỏng vấn, hire
    GATE_SCANNER,   // Nhân viên quét cổng — scan MoovPass tại điểm vào
    CASHIER;        // Thu ngân — chỉ trừ điểm ví tại quầy (không nạp điểm, không xem ví khách)

    /**
     * Vai trò mà HR được phép cấp / sửa / hire (ROLE-AUDIT H5).
     * ACCOUNTANT và HR chỉ chủ trường mới được gán — nếu không HR tự cấp cho mình
     * toàn bộ quyền tài chính hoặc nhân bản thêm HR khác.
     */
    public static final java.util.Set<StaffRole> HR_ASSIGNABLE =
            java.util.Set.of(RECEPTION, ACADEMIC, SALES, GATE_SCANNER);
}
