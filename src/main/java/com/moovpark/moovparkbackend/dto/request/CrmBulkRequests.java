package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

/** Thao tác hàng loạt trên khách (Phase 4). */
public final class CrmBulkRequests {

    private CrmBulkRequests() {
    }

    /** Thao tác hàng loạt. Marketing chỉ được ADD_TAGS / REMOVE_TAGS. */
    public enum BulkOp { ASSIGN_OWNER, CHANGE_STAGE, ADD_TAGS, REMOVE_TAGS }

    /**
     * Đích: hoặc {@code ids} (tối đa 100), hoặc {@code filter} + {@code expectedCount} (tối đa 1.000; số khớp bộ lọc lúc gửi
     * khác {@code expectedCount} thì {@code CRM_BULK_STALE}: người dùng đã thấy "Chọn tất cả 412" mà dữ liệu đổi thành 430
     * thì không được lặng lẽ áp cho 430 người).
     */
    public record BulkAction(
            @NotNull BulkOp op,
            @Size(max = 100) List<@NotNull Integer> ids,
            ContactFilter filter,
            Integer expectedCount,
            /** ASSIGN_OWNER: người nhận; null = bỏ gán. */
            Integer ownerUserId,
            /** CHANGE_STAGE. */
            CrmStage stage,
            /** CHANGE_STAGE sang LOST: lý do chữ tự do bắt buộc. */
            @Size(max = 500) String lostReason,
            /** ADD_TAGS / REMOVE_TAGS. */
            Set<String> tags) {}
}
