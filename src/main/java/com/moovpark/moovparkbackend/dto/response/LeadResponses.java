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

    /** Chi tiết lead kèm dòng thời gian stage. */
    @Builder
    public record LeadDetailResponse(
            LeadResponse lead,
            List<StageEventResponse> timeline
    ) {}
}
