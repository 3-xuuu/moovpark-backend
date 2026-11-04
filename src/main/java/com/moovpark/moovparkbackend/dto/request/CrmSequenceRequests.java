package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceThreadMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Yêu cầu tạo/sửa/đăng ký chuỗi (Phase 7b: bước MANUAL và AUTO_EMAIL). */
public final class CrmSequenceRequests {

    private CrmSequenceRequests() {
    }

    /**
     * Một bước: MANUAL dùng {@code channel} + {@code title}; AUTO_EMAIL dùng {@code templateId} + {@code threadMode}.
     * Bỏ trống {@code kind} để tương thích client 7a (coi là MANUAL).
     */
    public record StepInput(
            @Size(max = 255) String title,
            CrmSequenceChannel channel,
            @NotNull @Min(0) @Max(30) Integer delayWorkingDays,
            CrmSequenceKind kind,
            Integer templateId,
            CrmSequenceThreadMode threadMode) {

        /** Client 7a chỉ biết ba trường; mặc định bước MANUAL. */
        public StepInput(String title, CrmSequenceChannel channel, Integer delayWorkingDays) {
            this(title, channel, delayWorkingDays, CrmSequenceKind.MANUAL, null, null);
        }
    }

    public record CreateSequence(
            @NotBlank @Size(max = 160) String name,
            @Size(max = 2000) String description,
            @NotEmpty @Size(max = 30) List<@Valid StepInput> steps) {
    }

    /** {@code steps = null} giữ nguyên bước; gửi danh sách mới chỉ khi chuỗi chưa có lượt nào. */
    public record UpdateSequence(
            @NotNull Integer expectedVersion,
            @NotBlank @Size(max = 160) String name,
            @Size(max = 2000) String description,
            @Size(max = 30) List<@Valid StepInput> steps) {
    }

    /**
     * Tối đa 100 id thô. Service dedupe theo id trước khi áp giới hạn, nên 100 id trùng vẫn là một khách;
     * 101 khách khác nhau bị từ chối.
     */
    public record EnrollContacts(
            @NotEmpty @Size(max = 100) List<@NotNull Integer> contactIds) {
    }
}
