package com.moovpark.moovparkbackend.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AcademicPolicyResponses {
    private AcademicPolicyResponses() {}
    public record PolicyDto(Integer id, AcademicPolicyScope scope, Integer scopeId, UUID lineageId, int version,
                            FrameworkStatus status, String packKey, JsonNode policy, LocalDateTime publishedAt) {}
    public record ResolvedPolicy(JsonNode policy, List<Integer> sourcePolicyIds) {}
    public record ReportPackSummary(String key, int version, Map<String, String> name,
                                    List<String> countryCodes, String defaultLocale, List<String> reportLocales) {}
    public record RegistrationTerms(String version, JsonNode terms, List<Integer> sourcePolicyIds) {}
}
