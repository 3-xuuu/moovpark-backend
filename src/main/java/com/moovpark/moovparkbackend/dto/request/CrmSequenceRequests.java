package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Yêu cầu tạo/sửa/đăng ký chuỗi (Phase 7a, chỉ bước MANUAL). */
public final class CrmSequenceRequests {

    private CrmSequenceRequests() {
    }

    /** Một bước MANUAL: kênh, tiêu đề việc và số ngày làm việc chờ sau bước trước. */
    public record StepInput(
            @NotBlank @Size(max = 255) String title,
            @NotNull CrmSequenceChannel channel,
            @NotNull @Min(0) @Max(30) Integer delayWorkingDays) {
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
