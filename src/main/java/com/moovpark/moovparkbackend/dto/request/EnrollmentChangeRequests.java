package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Thay đổi ghi danh do nhân viên thực hiện (docs/VONG_DOI_HOC_VIEN_PLAN.md L2). */
public final class EnrollmentChangeRequests {

    private EnrollmentChangeRequests() {}

    /** {@code frozenUntil} null = bảo lưu không hạn. Lý do bắt buộc để còn dấu vết. */
    public record FreezeRequest(
            @NotNull Integer studentId,
            @NotNull Integer classId,
            LocalDate frozenUntil,
            @NotBlank @Size(max = 500) String reason
    ) {}

    /** {@code capacityOverrideReason}: chỉ chủ trung tâm được vượt sĩ số khi lớp đã đầy. */
    public record UnfreezeRequest(
            @NotNull Integer studentId,
            @NotNull Integer classId,
            @Size(max = 500) String capacityOverrideReason
    ) {}

    public record TransferRequest(
            @NotNull Integer studentId,
            @NotNull Integer fromClassId,
            @NotNull Integer toClassId,
            @Size(max = 500) String reason,
            @Size(max = 500) String capacityOverrideReason
    ) {}
}
