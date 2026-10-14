package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.RenewalOutcomeType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class RenewalPlanRequests {
    private RenewalPlanRequests() {}

    /** Đề nghị tự động: mỗi học viên của lớp được đề nghị lớp gợi ý đầu tiên còn chỗ. */
    public record AutoOfferRequest(@NotNull Integer classId, String note) {}

    public record OutcomeRequest(@NotNull Integer studentId, @NotNull Integer fromClassId, @NotNull RenewalOutcomeType outcome,
                                 @Size(max = 500) String reason, Integer assigneeUserId) {}
}
