package com.moovpark.moovparkbackend.models.enums;

/** Khớp CHECK constraint của crm_campaigns.status (V104_6). */
public enum CrmCampaignStatus {
    DRAFT,      // Dành chỗ cho bản nháp; hiện chưa dùng — tạo là xếp hàng luôn
    QUEUED,     // Còn thư chờ gửi
    SENDING,    // Dành chỗ; hiện chưa dùng
    DONE,       // Không còn thư nào chờ gửi
    CANCELLED   // Bị huỷ: thư chưa gửi bị huỷ, thư đã gửi giữ nguyên
}
