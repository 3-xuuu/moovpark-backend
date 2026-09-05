package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;

public class DataDeletionRequestRequests {

    public record SubmitRequest(
            @NotNull Integer studentId,
            String reason
    ) {}

    public record ResolveRequest(
            String note
    ) {}
}
