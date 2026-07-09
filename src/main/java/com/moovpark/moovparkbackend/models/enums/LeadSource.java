package com.moovpark.moovparkbackend.models.enums;

/** Nguồn lead đến từ đâu — phục vụ báo cáo kênh. */
public enum LeadSource {
    WEB_FORM,   // Form public trên trang tenant
    FANPAGE,    // Facebook fanpage webhook
    ZALO,       // Zalo OA webhook
    HOTLINE,    // Gọi điện tới trường
    WALK_IN,    // Đến trực tiếp
    MANUAL,     // Nhân viên nhập tay
    OTHER
}
