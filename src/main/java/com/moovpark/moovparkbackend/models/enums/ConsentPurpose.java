package com.moovpark.moovparkbackend.models.enums;

/**
 * Mục đích xử lý dữ liệu cần đồng ý riêng (Luật BVDLCN 91/2025/QH15 Điều 9; audit A13-01/Q37).
 * Một ô đồng ý chung không còn hợp lệ — mỗi mục đích ghi nhận và rút được độc lập.
 */
public enum ConsentPurpose {
    /** Vận hành học tập (điểm danh, học bạ, sổ buổi…) — bắt buộc để học, không rút được khi còn ghi danh. */
    LEARNING_OPERATIONS,
    /** AI đọc dữ liệu học tập của bé để nháp nhận xét / tư vấn (xem ReportServiceImpl.generateAiDraft). */
    AI_PROCESSING,
    /** Công bố hình ảnh / tên bé (bảng tin, website, mạng xã hội của trung tâm). */
    IMAGE_NAME_PUBLICATION,
    /** Nhận tin ưu đãi / mời quay lại — đã có từ V74 (Parent.marketingConsent), ghi song song ở đây để cùng một sổ. */
    MARKETING
}
