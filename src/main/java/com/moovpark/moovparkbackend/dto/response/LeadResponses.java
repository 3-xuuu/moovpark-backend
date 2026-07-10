package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

public class LeadResponses {

    /** Card trong kanban + chi tiết. */
    @Builder
    public record LeadResponse(
            Integer id,
            /** Node sở hữu lead — root tenant hoặc chi nhánh. */
            Integer partnerId,
            /** Tên node sở hữu — chủ trung tâm cần để biết lead thuộc chi nhánh nào. */
            String partnerName,
            Integer assignedStaffId,
            String assignedStaffName,
            String parentName,
            String parentPhone,
            String parentEmail,
            String childName,
            String source,
            String stage,
            BigDecimal expectedValue,
            String note,
            /** Quan tâm gì — form public điền; null với lead nhập tay. */
            String interests,
            /** Ngày muốn ghé thăm, giữ nguyên chuỗi khách gõ. */
            String preferredVisitDate,
            Integer convertedStudentId,
            /** Hẹn liên hệ lại. Ở quá khứ = quá hạn; client so với đồng hồ máy. */
            String nextFollowUpAt,
            /** Lần chăm sóc gần nhất — thẻ im lâu thì cần nổi bật. */
            String lastActivityAt,
            String createdAt,
            String updatedAt
    ) {}

    /** Một dòng lịch sử chuyển stage. */
    @Builder
    public record StageEventResponse(
            Integer id,
            String fromStage,
            String toStage,
            Integer actorStaffId,
            String createdAt
    ) {}

    /** Một dòng nhật ký chăm sóc (gọi / Zalo / gặp / ghi chú). */
    @Builder
    public record ActivityResponse(
            Integer id,
            String type,
            String outcome,
            String content,
            Integer durationSeconds,
            Integer actorStaffId,
            String actorStaffName,
            /** Lúc việc THỰC SỰ xảy ra — dòng thời gian sắp theo mốc này. */
            String occurredAt,
            /** Lúc bản ghi được tạo. Lệch với occurredAt khi SALES ghi bù. */
            String createdAt
    ) {}

    /**
     * Trạng thái webhook intake — KHÔNG chứa bí mật.
     *
     * <p>Đọc được nhiều lần, nên tuyệt đối không đặt token vào đây. Muốn biết token
     * là gì thì phải xoay cái mới ({@link IntakeTokenSecret}).</p>
     */
    @Builder
    public record IntakeTokenStatus(
            /** Đã bật webhook chưa. */
            boolean enabled,
            /** Đường dẫn webhook, tương đối với base URL của API. */
            String webhookPath,
            /** Tên header mà bên gọi phải đặt chữ ký HMAC-SHA256 vào. */
            String signatureHeader
    ) {}

    /**
     * Token webhook vừa sinh. Trả về ĐÚNG MỘT LẦN, ngay sau khi xoay.
     *
     * <p>WHY không có endpoint đọc lại: token là bí mật ký HMAC. Một endpoint đọc
     * được nghĩa là bất kỳ tài khoản staff nào bị chiếm cũng lấy được nó và giả mạo
     * lead từ fanpage. Mất token thì xoay cái mới, không phải đi tra.</p>
     */
    @Builder
    public record IntakeTokenSecret(
            String token,
            String webhookPath,
            String signatureHeader
    ) {}

    /** Chi tiết lead: dòng thời gian stage + nhật ký chăm sóc. */
    @Builder
    public record LeadDetailResponse(
            LeadResponse lead,
            List<StageEventResponse> timeline,
            /** Mới nhất trước. */
            List<ActivityResponse> activities
    ) {}
}
