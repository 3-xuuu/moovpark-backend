package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTOs cho luồng ứng tuyển (yêu cầu đăng nhập, xem TalentSelfController)
 * + quản lý kanban (partner admin).
 */
public class JobApplicationRequests {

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
