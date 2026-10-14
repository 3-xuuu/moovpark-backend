package com.moovpark.moovparkbackend.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.moovpark.moovparkbackend.models.enums.ReportLayoutScope;

public final class ReportLayoutRequests {
    private ReportLayoutRequests() {}

    public record LayoutRequest(@NotBlank @Size(max = 120) String name, @NotNull JsonNode layout,
                                ReportLayoutScope scope, Integer scopeId) {}

    /** Xem thử không lưu: kiểm rồi render với dữ liệu mẫu. */
    public record PreviewRequest(@NotNull JsonNode layout) {}
}
