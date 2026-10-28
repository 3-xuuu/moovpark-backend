package com.moovpark.moovparkbackend.models.enums;

/**
 * PHÂN CẤP QUYỀN HỆ THỐNG MOOVPARK:
 */
public enum UserRole {
    SYSTEM_ADMIN,       // MoovPark system admin — quản trị toàn bộ nền tảng
    SYSTEM_ACCOUNTANT,  // Kế toán hệ thống MoovPark — chỉ quản lý hóa đơn subscription
    SYSTEM_SALES,       // Sales hệ thống MoovPark — quản lý investment/deal portal (KHÁC role SALES = staff tenant)
    SYSTEM_MARKETING,   // Marketing hệ thống MoovPark — CRM email: khách, template, chiến dịch (KHÔNG đụng investment/deal portal)
    CENTER,             // Center admin — quản lý chuỗi trung tâm nhỏ
    COMPLEX,            // Complex admin — quản lý tổ hợp Hyper
    PARTNER,            // Partner admin — sử dụng chức năng vận hành
    RECEPTION,          // Lễ tân
    ACADEMIC,           // Học vụ
    SALES,              // Kinh doanh
    ACCOUNTANT,         // Kế toán center/complex — quản lý hóa đơn của tenant
    HR,                 // Nhân sự center/complex — quản lý tin tuyển dụng + ứng viên (KHÁC SALES = phễu tuyển sinh phụ huynh)
    GATE_SCANNER,       // Nhân viên quét cổng MoovPass (App)
    CASHIER,            // Thu ngân quầy ví điểm — chỉ trừ điểm / huỷ đơn của mình (Web)
    TEACHER,            // Giáo viên (mobile app)
    PARENT              // Phụ huynh (mobile app)
}
