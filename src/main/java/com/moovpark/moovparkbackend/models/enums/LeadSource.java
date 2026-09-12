package com.moovpark.moovparkbackend.models.enums;

/** Nguồn lead đến từ đâu — phục vụ báo cáo kênh. */
public enum LeadSource {
    WEB_FORM,   // Form public trên trang tenant
    FANPAGE,    // Facebook fanpage (Lead Ads / Messenger webhook)
    INSTAGRAM,  // Instagram business (Lead Ads / Direct webhook)
    ZALO,       // Zalo OA webhook — DEPRECATED (giữ cho data cũ, không còn intake mới)
    HOTLINE,    // Gọi điện tới trường
    WALK_IN,    // Đến trực tiếp
    MANUAL,     // Nhân viên nhập tay
    AI_CHAT,    // Trợ lý AI trên widget chat (moovpark-ai-service create_lead)
    OTHER
}
