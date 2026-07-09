package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

import java.math.BigDecimal;

public class LeadRequests {

    /** Staff nhập tay 1 lead. */
    @Builder
    public record CreateLeadRequest(
            @NotBlank(message = "Parent name is required")
            String parentName,
            String parentPhone,
            String parentEmail,
            String childName,
            String source,          // LeadSource; null → MANUAL
            String note,
            BigDecimal expectedValue,
            /** Gán ngay cho SALES (staffId). Null → tự gán người tạo nếu là SALES. */
            Integer assignedStaffId
    ) {}

    /** Public intake (form/fanpage/Zalo) — không auth, không gán SALES. */
    @Builder
    public record PublicLeadRequest(
            @NotBlank(message = "Parent name is required")
            String parentName,
            String parentPhone,
            String parentEmail,
            String childName,
            String source,          // LeadSource; null → WEB_FORM
            String note
    ) {}

    /** Kéo-thả đổi stage. */
    public record UpdateStageRequest(
            @NotBlank(message = "Stage is required")
            String stage
    ) {}

    /** Gán / đổi SALES phụ trách (chủ trường). */
    public record AssignRequest(
            Integer staffId
    ) {}

    /** Chốt WON. expectedValue = doanh thu snapshot; studentId link tuỳ chọn. */
    public record ConvertRequest(
            BigDecimal expectedValue,
            Integer studentId
    ) {}
}
