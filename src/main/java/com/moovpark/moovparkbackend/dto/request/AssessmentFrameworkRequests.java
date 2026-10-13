package com.moovpark.moovparkbackend.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class AssessmentFrameworkRequests {

    private AssessmentFrameworkRequests() {}

    /**
     * Tạo / sửa / nhập khung. {@code definition} null khi tạo = khung rỗng; khi sửa = giữ nguyên nội dung cũ.
     * Nội dung chỉ cần đọc được; kiểm nghiệp vụ nằm ở bước kiểm / công bố.
     */
    public record FrameworkRequest(
            @NotBlank @Size(max = 200) String name,
            Integer courseId,
            @Size(max = 64) String packKey,
            JsonNode definition
    ) {}

    /** Một lần chấm mẫu để xem trước kết quả tính. */
    public record PreviewEntry(String item, String component, Integer seq, BigDecimal score, String level, BigDecimal weight) {}

    public record PreviewRequest(List<PreviewEntry> entries, Map<String, BigDecimal> autoValues) {}
}
