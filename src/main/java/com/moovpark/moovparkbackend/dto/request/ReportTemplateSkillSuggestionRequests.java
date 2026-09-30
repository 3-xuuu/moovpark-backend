package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class ReportTemplateSkillSuggestionRequests {

    private ReportTemplateSkillSuggestionRequests() {}

    public record ReviewRequest(@NotEmpty List<@Valid ReviewDecision> decisions) {}

    public record ReviewDecision(
            @NotNull Integer sectionId,
            @NotBlank String decision,
            /** Optional admin override for ACCEPT; null uses the AI suggestion. */
            String skillKey
    ) {}
}
