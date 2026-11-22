package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogItem;
import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogPage;
import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import com.moovpark.moovparkbackend.services.AuditLogQueries;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;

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
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt"));

        Page<AuditLog> pageResult = auditLogRepository.findAll(
                AuditLogQueries.spec(rootPartnerId, actor, action, from, to, false), pageable);

        var items = pageResult.getContent().stream().map(this::toItem).toList();

        return ResponseEntity.ok(new AuditLogPage(
                items, safePage, safeSize,
                pageResult.getTotalElements(),
                pageResult.getTotalPages()));
    }

    @Operation(summary = "Export audit log as CSV")
    @GetMapping("/export")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Integer rootPartnerId,
                                         @RequestParam(required = false) String actor,
                                         @RequestParam(required = false) String action,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        var rows = auditLogRepository.findAll(AuditLogQueries.spec(rootPartnerId, actor, action, from, to, false),
                PageRequest.of(0, 100_000, Sort.by(Sort.Direction.DESC, "occurredAt")));
        StringBuilder csv = new StringBuilder(AuditLogQueries.CSV_HEADER);
        for (AuditLog log : rows.getContent()) csv.append(AuditLogQueries.csvRow(log));
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"audit-logs-" + java.time.LocalDate.now() + ".csv\"")
                .body(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private AuditLogItem toItem(AuditLog log) {
        return new AuditLogItem(
                log.getId(), log.getOccurredAt(),
                log.getActorUsername(), log.getActorRole(), log.getActorPartnerId(),
                log.getRootPartnerId(), log.getHttpMethod(), log.getPath(), log.getQueryString(),
                AuditLogQueries.actionOf(log.getHttpMethod()), AuditLogQueries.targetOf(log.getPath()),
                log.getStatusCode(), log.getIpAddress(), AuditLogQueries.changesOf(log));
    }
}
