package com.moovpark.moovparkbackend.dto.request;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import jakarta.validation.constraints.NotNull;

public final class AcademicPolicyRequests {
    private AcademicPolicyRequests() {}
    public record PolicyRequest(@NotNull AcademicPolicyScope scope, @NotNull Integer scopeId,
                                String packKey, @NotNull JsonNode policy) {}
}
