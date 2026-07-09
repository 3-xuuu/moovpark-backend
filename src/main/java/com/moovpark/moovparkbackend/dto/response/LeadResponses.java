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

    /** Chi tiết lead: dòng thời gian stage + nhật ký chăm sóc. */
    @Builder
    public record LeadDetailResponse(
            LeadResponse lead,
            List<StageEventResponse> timeline,
            /** Mới nhất trước. */
            List<ActivityResponse> activities
    ) {}
}
