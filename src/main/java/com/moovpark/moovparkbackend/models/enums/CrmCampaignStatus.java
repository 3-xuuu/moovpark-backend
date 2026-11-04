package com.moovpark.moovparkbackend.models.enums;

/** Khớp CHECK constraint của crm_campaigns.status (V104_6). */
public enum CrmCampaignStatus {
    DRAFT,      // Bản nháp (Phase 5): chưa tạo thư; có scheduled_at nghĩa là đã hẹn giờ, job sẽ chuyển QUEUED
    QUEUED,     // Còn thư chờ gửi, outbox chưa gửi thư nào của chiến dịch
    SENDING,    // Outbox đã gửi (hoặc đang gửi) ít nhất một thư và vẫn còn thư chờ; do outbox đặt, không phải API đọc
    DONE,       // Không còn thư nào chờ gửi; do outbox đặt khi hết hàng
    CANCELLED   // Bị huỷ: thư chưa gửi bị huỷ, thư đã gửi giữ nguyên
}
