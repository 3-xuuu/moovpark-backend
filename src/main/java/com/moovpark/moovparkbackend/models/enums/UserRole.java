package com.moovpark.moovparkbackend.models.enums;

/**
 * PHÂN CẤP QUYỀN HỆ THỐNG MOOVPARK:
 *
 *   SYSTEM_ADMIN → quản trị toàn bộ nền tảng MoovPark, quản lý Centers
 *   CENTER       → quản lý chuỗi trung tâm nhỏ (Partners)
 *   PARTNER      → admin trung tâm nhỏ, sử dụng đầy đủ chức năng vận hành
 *   RECEPTION    → lễ tân — đăng ký học viên, MoovPass, thu học phí
 *   ACADEMIC     → học vụ — quản lý chương trình, khóa học, bài giảng
 *   SALES        → kinh doanh — marketplace, thanh toán, báo cáo doanh thu
 *   GATE_SCANNER → nhân viên quét cổng MoovPass (App only)
 *   TEACHER      → giáo viên (mobile app)
 *   PARENT       → phụ huynh (mobile app)
 *
 * NOTE: ADMIN và STAFF đã bị xóa vì không còn sử dụng.
 * GATE_SCANNER, TEACHER, PARENT chỉ dành cho mobile app.
 */
public enum UserRole {
    SYSTEM_ADMIN,   // MoovPark system admin — quản trị toàn bộ nền tảng
    CENTER,         // Center admin — quản lý chuỗi trung tâm nhỏ
    PARTNER,        // Partner admin — sử dụng chức năng vận hành
    RECEPTION,      // Lễ tân
    ACADEMIC,       // Học vụ
    SALES,          // Kinh doanh
    GATE_SCANNER,   // Nhân viên quét cổng MoovPass (App)
    TEACHER,        // Giáo viên (mobile app)
    PARENT          // Phụ huynh (mobile app)
}
