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
            /** Derived business action + target; the request log itself has no entity metadata. */
            String businessAction,
            String target,
            int statusCode,
            String ipAddress,
            /** TC-A-14: {"field":{"before":..,"after":..}} for sensitive changes; null otherwise. */
            com.fasterxml.jackson.databind.JsonNode changes
    ) {
        /** Backward-compatible constructor for callers that only log HTTP-level data. */
        public AuditLogItem(Long id, LocalDateTime occurredAt, String actorUsername, String actorRole,
                            Integer actorPartnerId, Integer rootPartnerId, String httpMethod, String path,
                            String queryString, int statusCode, String ipAddress) {
            this(id, occurredAt, actorUsername, actorRole, actorPartnerId, rootPartnerId, httpMethod, path,
                    queryString, actionOf(httpMethod), targetOf(path), statusCode, ipAddress, null);
        }

        static String actionOf(String method) {
            if (method == null) return "UNKNOWN";
            return switch (method.toUpperCase()) {
                case "GET" -> "READ";
                case "POST" -> "CREATE";
                case "PUT", "PATCH" -> "UPDATE";
                case "DELETE" -> "DELETE";
                default -> method.toUpperCase();
            };
        }

        static String targetOf(String path) {
            if (path == null) return null;
            String cleaned = path.replaceFirst("^/api/", "");
            String[] parts = cleaned.split("/");
            if (parts.length >= 2) {
                String resource = parts[1];
                String id = parts.length >= 3 && parts[2].matches("\\d+") ? parts[2] : null;
                return id == null ? resource : resource + "/" + id;
            }
            return cleaned;
        }
    }

    public record AuditLogPage(
            List<AuditLogItem> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}
