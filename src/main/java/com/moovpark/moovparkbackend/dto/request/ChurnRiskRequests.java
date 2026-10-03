package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ChurnRiskRequests {

    private ChurnRiskRequests() {}

    public record UpdateHandlingStatusRequest(
            @NotBlank
            @Pattern(regexp = "CONTACTED|RESOLVED|DISMISSED")
            String status,
            @Size(max = 2000)
            String note
    ) {}

    public record UpdateMessageDraftRequest(
            @NotBlank
            @Size(max = 2000)
            String messageDraft
    ) {}
}
