package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request DTOs cho luồng ứng tuyển (yêu cầu đăng nhập, xem TalentSelfController)
 * + quản lý kanban (partner admin).
 */
public class JobApplicationRequests {

    public record MoveStageRequest(
            @NotNull ApplicationStage stage,
            String note
    ) {}

    /** Chuyển stage hàng loạt (bulk action kanban) — mirror MoveStageRequest, không có note riêng từng hồ sơ. */
    public record BulkMoveStageRequest(
            @NotEmpty List<Integer> applicationIds,
            @NotNull ApplicationStage stage
    ) {}

    /**
     * Body của Hire — chỉ cần khi category của tin KHÔNG có defaultStaffRole
     * (Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo trì). Các tin còn lại gửi body
     * rỗng/không gửi, vai trò lấy thẳng từ category.defaultStaffRole.
     */
    public record HireRequest(
            com.moovpark.moovparkbackend.models.enums.StaffRole staffRoleOverride
    ) {}
}
