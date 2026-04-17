package com.moovpark.moovparkbackend.models.enums;

/**
 * PHÂN CẤP QUYỀN HỆ THỐNG MOOVPARK:
 */
public enum UserRole {
    SYSTEM_ADMIN,   // MoovPark system admin — quản trị toàn bộ nền tảng
    CENTER,         // Center admin — quản lý chuỗi trung tâm nhỏ
    COMPLEX,        // Complex admin — quản lý tổ hợp Hyper
    PARTNER,        // Partner admin — sử dụng chức năng vận hành
    RECEPTION,      // Lễ tân
    ACADEMIC,       // Học vụ
    SALES,          // Kinh doanh
    GATE_SCANNER,   // Nhân viên quét cổng MoovPass (App)
    TEACHER,        // Giáo viên (mobile app)
    PARENT          // Phụ huynh (mobile app)
}
