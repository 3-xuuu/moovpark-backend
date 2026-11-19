package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogItem;
import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogPage;
import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * AdminAuditLogController — SYSTEM_ADMIN xem toàn bộ audit_logs, lọc theo
 * rootPartnerId nếu cần điều tra 1 tenant cụ thể (khiếu nại, tranh chấp dữ liệu).
 */
@RestController
@RequestMapping("/api/admin/system/audit-logs")
@RequiredArgsConstructor
@Tag(name = "Admin - Audit Log", description = "Vết thao tác ghi toàn hệ thống")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminAuditLogController {

    private final AuditLogRepository auditLogRepository;

    @Operation(summary = "List audit log toàn hệ thống, lọc theo rootPartnerId nếu truyền vào")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<AuditLogPage> list(
            @RequestParam(required = false) Integer rootPartnerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt"));

        Page<AuditLog> pageResult = rootPartnerId != null
                ? auditLogRepository.findByRootPartnerIdOrderByOccurredAtDesc(rootPartnerId, pageable)
                : auditLogRepository.findAllByOrderByOccurredAtDesc(pageable);

        var items = pageResult.getContent().stream().map(this::toItem).toList();

        return ResponseEntity.ok(new AuditLogPage(
                items, safePage, safeSize,
                pageResult.getTotalElements(),
                pageResult.getTotalPages()));
    }

    @Operation(summary = "Export audit log as CSV")
    @GetMapping("/export")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Integer rootPartnerId) {
        var rows = rootPartnerId != null
                ? auditLogRepository.findByRootPartnerIdOrderByOccurredAtDesc(rootPartnerId,
                        PageRequest.of(0, 100_000, Sort.by(Sort.Direction.DESC, "occurredAt")))
                : auditLogRepository.findAllByOrderByOccurredAtDesc(
                        PageRequest.of(0, 100_000, Sort.by(Sort.Direction.DESC, "occurredAt")));
        StringBuilder csv = new StringBuilder("\uFEFFid,occurredAt,actorUsername,actorRole,rootPartnerId,method,path,action,target,statusCode,ipAddress\n");
        for (AuditLog log : rows.getContent()) {
            csv.append(log.getId()).append(',')
                    .append(csv(log.getOccurredAt() == null ? "" : log.getOccurredAt().toString())).append(',')
                    .append(csv(log.getActorUsername())).append(',')
                    .append(csv(log.getActorRole())).append(',')
                    .append(log.getRootPartnerId() == null ? "" : log.getRootPartnerId()).append(',')
                    .append(csv(log.getHttpMethod())).append(',')
                    .append(csv(log.getPath())).append(',')
                    .append(actionOf(log.getHttpMethod())).append(',')
                    .append(csv(targetOf(log.getPath()))).append(',')
                    .append(log.getStatusCode()).append(',')
                    .append(csv(log.getIpAddress())).append('\n');
        }
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"audit-logs-" + java.time.LocalDate.now() + ".csv\"")
                .body(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")
                ? "\"" + escaped + "\"" : escaped;
    }

    private AuditLogItem toItem(AuditLog log) {
        return new AuditLogItem(
                log.getId(), log.getOccurredAt(),
                log.getActorUsername(), log.getActorRole(), log.getActorPartnerId(),
                log.getRootPartnerId(), log.getHttpMethod(), log.getPath(), log.getQueryString(),
                actionOf(log.getHttpMethod()), targetOf(log.getPath()), log.getStatusCode(), log.getIpAddress());
    }

    private static String actionOf(String method) {
        if (method == null) return "UNKNOWN";
        return switch (method.toUpperCase()) {
            case "GET" -> "READ";
            case "POST" -> "CREATE";
            case "PUT", "PATCH" -> "UPDATE";
            case "DELETE" -> "DELETE";
            default -> method.toUpperCase();
        };
    }

    private static String targetOf(String path) {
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
