package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;

public class DataDeletionRequestRequests {

    public record SubmitRequest(
            @NotNull Integer studentId,
            String reason
    ) {}

    public record ResolveRequest(
            String note,
            /** true = admin đã thấy cảnh báo còn nợ (DUE) và vẫn muốn ẩn danh hoá học sinh. */
            Boolean acknowledgeOpenCharges
    ) {}
}
