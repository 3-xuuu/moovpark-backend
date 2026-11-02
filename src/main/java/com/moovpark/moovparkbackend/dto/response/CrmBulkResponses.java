package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** Phản hồi thao tác hàng loạt, xuất file và nhật ký (Phase 4). */
public final class CrmBulkResponses {

    private CrmBulkResponses() {
    }

    /** Một khách bị bỏ qua và vì sao: mã ổn định (NOT_FOUND, FORBIDDEN, CONFLICT hoặc mã lỗi nghiệp vụ như CRM_LOST_REASON_REQUIRED). */
    public record Skipped(Integer id, String reason) {}

    public record BulkResult(int requested, int updated, List<Skipped> skipped) {}

    public record AuditEventView(Long id, String action, Integer actorUserId, Integer contactId, Integer campaignId,
                                 String detail, LocalDateTime createdAt) {}
}
