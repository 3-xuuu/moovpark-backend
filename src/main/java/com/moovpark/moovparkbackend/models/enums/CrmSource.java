package com.moovpark.moovparkbackend.models.enums;

/** Khách CRM đến từ đâu — dùng để lọc và để biết có thể đồng bộ lại từ bảng gốc hay không. */
public enum CrmSource {
    PARTNER,            // Trung tâm đã có trong hệ thống (partners)
    EMPLOYER_INQUIRY,   // Trung tâm đăng ký đăng tin tuyển gia sư trên Talent
    WEB_CONTACT,        // Form liên hệ trên website
    IMPORT,             // MKT nhập file Excel
    MANUAL,             // Nhân viên nhập tay
    INBOUND,            // Người lạ tự viết thư tới địa chỉ nhận của CRM (chưa xác minh)
    META_LEAD,          // Lead Ads của page Moov (Facebook/Instagram) đổ về CRM
    LINKEDIN_LEAD,      // Lead Gen Forms của LinkedIn đổ về CRM
    FORM                // Form công khai do marketing tạo trong CRM (moovpark.com/f/<slug>)
}
