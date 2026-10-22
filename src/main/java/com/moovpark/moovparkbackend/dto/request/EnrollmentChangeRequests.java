package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.ExitOutcome;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Thay đổi ghi danh do nhân viên thực hiện (docs/VONG_DOI_HOC_VIEN_PLAN.md L2). */
public final class EnrollmentChangeRequests {

    private EnrollmentChangeRequests() {}

    /**
     * {@code frozenUntil} null = lấy hạn tối đa của chính sách. Lý do bắt buộc để còn dấu vết. {@code limitOverrideReason}:
     * chỉ chủ trung tâm được vượt hạn tối đa hoặc số lần bảo lưu, kèm lý do.
     */
    public record FreezeRequest(
            @NotNull Integer studentId,
            @NotNull Integer classId,
            LocalDate frozenUntil,
            @NotBlank @Size(max = 500) String reason,
            @Size(max = 500) String limitOverrideReason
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
            @Size(max = 500) String capacityOverrideReason,
            Integer tuitionPlanId,
            @Size(max = 64) String quoteHash,
            com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod paymentMethod,
            Integer bankAccountIndex,
            @Size(max = 200) String paymentReference
    ) {
        public TransferRequest(Integer studentId, Integer fromClassId, Integer toClassId, String reason, String capacityOverrideReason) {
            this(studentId, fromClassId, toClassId, reason, capacityOverrideReason, null, null, null, null, null);
        }
    }

    /** Đặt học bù vào một buổi của lớp khác. */
    public record MakeupBookRequest(@NotNull Integer scheduleId) {}

    /** Trung tâm huỷ cả lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6): chỉ chủ trung tâm, bắt buộc lý do. */
    public record CancelClassRequest(
            @NotNull Integer classId,
            @NotBlank @Size(max = 500) String reason
    ) {}

    /**
     * Rút lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6). {@code amount} bắt buộc và dương với TUITION_CREDIT / REFUNDED_OUTSIDE (WALLET_CREDIT là alias cũ),
     * bị bỏ qua với NO_REFUND. Lễ tân / học vụ chỉ được tín dụng không vượt mức gợi ý; vượt mức và hoàn ngoài hệ thống
     * chỉ chủ trung tâm.
     */
    public record ExitRequest(
            @NotNull Integer studentId,
            @NotNull Integer classId,
            @NotNull ExitOutcome outcome,
            BigDecimal amount,
            @NotBlank @Size(max = 500) String reason,
            @Size(max = 200) String externalRef
    ) {}
}
