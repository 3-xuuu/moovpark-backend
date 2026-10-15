package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

public final class WinbackRequests {
    private WinbackRequests() {}

    /**
     * Cựu học viên có lớp kết thúc / rút trong khoảng từ {@code endedToMonthsAgo} tháng trước đến {@code endedFromMonthsAgo} tháng
     * trước (to ≥ from), tuỳ chọn chỉ khoá {@code courseId}.
     */
    public record Audience(@NotNull @Min(0) @Max(60) Integer endedFromMonthsAgo,
                           @NotNull @Min(0) @Max(60) Integer endedToMonthsAgo,
                           Integer courseId) {}

    /** Nội dung một ngôn ngữ. Có thể dùng {@code {studentName}} và {@code {parentName}} trong tiêu đề và nội dung. */
    public record Message(@NotBlank @Size(max = 120) String title, @NotBlank @Size(max = 1000) String body) {}

    public record CampaignRequest(@NotBlank @Size(max = 200) String name, @NotNull @Valid Audience audience,
                                  @NotEmpty Map<String, @Valid Message> messages) {}

    public record ConsentRequest(@NotNull Boolean consent) {}
}
