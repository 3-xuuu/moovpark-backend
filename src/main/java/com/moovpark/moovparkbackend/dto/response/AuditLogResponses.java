package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public class AuditLogResponses {

    public record AuditLogItem(
            Long id,
            LocalDateTime occurredAt,
            String actorUsername,
            String actorRole,
            Integer actorPartnerId,
            Integer rootPartnerId,
            String httpMethod,
            String path,
            String queryString,
            int statusCode,
            String ipAddress
    ) {}

    public record AuditLogPage(
            List<AuditLogItem> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}
