package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTOs cho luồng ứng tuyển (public) + quản lý kanban (partner admin).
 */
public class JobApplicationRequests {

    /**
     * Public — ứng viên nộp hồ sơ vào 1 JobPost cụ thể (talent.moovpark.com).
     * cvFile đi kèm dưới dạng multipart part riêng (mirror PublicTeacherApplyRequest),
     * không nằm trong record này.
     */
    public record ApplyToJobRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            String phone,
            String headline,
            Integer yearsExp,
            String bio,
            String videoUrl,
            String country,
            String province
    ) {}

    public record MoveStageRequest(
            @NotNull ApplicationStage stage,
            String note
    ) {}

    /**
     * Body của Hire — chỉ cần khi tin có roleKind = OTHER (vị trí tự do không map
     * được sang vai trò hệ thống nào). Các tin còn lại gửi body rỗng/không gửi,
     * vai trò lấy thẳng từ tin.
     */
    public record HireRequest(
            com.moovpark.moovparkbackend.models.enums.JobRoleKind roleOverride
    ) {}
}
