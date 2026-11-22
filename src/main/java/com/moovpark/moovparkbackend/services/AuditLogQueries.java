package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AuditLog;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Filter and CSV rules shared by the SYSTEM_ADMIN and tenant-owner audit log endpoints. */
public final class AuditLogQueries {

    public static final String CSV_HEADER =
            "﻿id,occurredAt,actorUsername,actorRole,rootPartnerId,method,path,action,target,statusCode,ipAddress,changes\n";

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();

    private AuditLogQueries() {}

    /**
     * @param writesOnlyByDefault when no action is given, hide GET rows (read noise); {@code action=READ} or
     *                            {@code ALL} still returns them
     */
    public static Specification<AuditLog> spec(Integer rootPartnerId, String actor, String action,
                                               LocalDate from, LocalDate to, boolean writesOnlyByDefault) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (rootPartnerId != null) where.add(cb.equal(root.get("rootPartnerId"), rootPartnerId));
            if (actor != null && !actor.isBlank()) {
                where.add(cb.like(cb.lower(root.get("actorUsername")), "%" + actor.trim().toLowerCase() + "%"));
            }
            String wanted = action == null ? "" : action.trim().toUpperCase();
            if (wanted.isEmpty() && writesOnlyByDefault) {
                where.add(cb.notEqual(root.get("httpMethod"), "GET"));
            } else if (!wanted.isEmpty() && !wanted.equals("ALL")) {
                List<String> methods = switch (wanted) {
                    case "READ" -> List.of("GET");
                    case "CREATE" -> List.of("POST");
                    case "UPDATE" -> List.of("PUT", "PATCH");
                    case "DELETE" -> List.of("DELETE");
                    default -> List.of(wanted);
                };
                where.add(root.get("httpMethod").in(methods));
            }
            if (from != null) where.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), from.atStartOfDay()));
            if (to != null) where.add(cb.lessThan(root.get("occurredAt"), to.plusDays(1).atStartOfDay()));
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    public static String csvRow(AuditLog log) {
        return log.getId() + "," + csv(log.getOccurredAt() == null ? "" : log.getOccurredAt().toString()) + ","
                + csv(log.getActorUsername()) + "," + csv(log.getActorRole()) + ","
                + (log.getRootPartnerId() == null ? "" : log.getRootPartnerId()) + ","
                + csv(log.getHttpMethod()) + "," + csv(log.getPath()) + "," + actionOf(log.getHttpMethod()) + ","
                + csv(targetOf(log.getPath())) + "," + log.getStatusCode() + "," + csv(log.getIpAddress()) + ","
                + csv(log.getChangeDetail()) + "\n";
    }

    /** Parsed change_detail for the API item; null when the row has none or it is not valid JSON. */
    public static com.fasterxml.jackson.databind.JsonNode changesOf(AuditLog log) {
        if (log.getChangeDetail() == null || log.getChangeDetail().isBlank()) return null;
        try {
            return JSON.readTree(log.getChangeDetail());
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            return null;
        }
    }

    public static String actionOf(String method) {
        if (method == null) return "UNKNOWN";
        return switch (method.toUpperCase()) {
            case "GET" -> "READ";
            case "POST" -> "CREATE";
            case "PUT", "PATCH" -> "UPDATE";
            case "DELETE" -> "DELETE";
            default -> method.toUpperCase();
        };
    }

    public static String targetOf(String path) {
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

    private static String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")
                ? "\"" + escaped + "\"" : escaped;
    }
}
