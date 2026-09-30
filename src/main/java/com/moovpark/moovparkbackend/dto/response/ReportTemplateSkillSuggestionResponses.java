package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class ReportTemplateSkillSuggestionResponses {

    private ReportTemplateSkillSuggestionResponses() {}

    public record SkillSuggestionResponse(
            Integer id,
            Integer sectionId,
            String sectionHeading,
            String suggestedSkillKey,
            BigDecimal confidence,
            String reason,
            String status,
            String model,
            Integer reviewedBy,
            LocalDateTime reviewedAt
    ) {}
}
