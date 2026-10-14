package com.moovpark.moovparkbackend.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import com.moovpark.moovparkbackend.models.enums.ReportLayoutScope;

import java.time.LocalDateTime;
import java.util.UUID;

public final class ReportLayoutResponses {
    private ReportLayoutResponses() {}

    public record LayoutDto(Integer id, UUID lineageId, int version, FrameworkStatus status, ReportLayoutScope scope, Integer scopeId, String name, JsonNode layout,
                            LocalDateTime publishedAt, LocalDateTime createdAt) {}
}
