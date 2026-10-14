package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import jakarta.validation.constraints.Size;

import java.util.Map;

public final class ClassEndRequests {
    private ClassEndRequests() {}

    /**
     * Chốt kết quả cuối khoá. {@code overrides}: học vụ chọn tay kết quả cho từng học viên (khác gợi ý của policy) —
     * ghi vào {@code completion_detail} để truy ra sau. Học viên không có trong map lấy theo gợi ý.
     */
    public record CompleteRequest(Map<Integer, CompletionResult> overrides, @Size(max = 500) String note) {}
}
