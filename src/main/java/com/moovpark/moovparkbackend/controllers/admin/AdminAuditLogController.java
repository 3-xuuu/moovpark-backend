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

    private AuditLogItem toItem(AuditLog log) {
        return new AuditLogItem(
                log.getId(), log.getOccurredAt(),
                log.getActorUsername(), log.getActorRole(), log.getActorPartnerId(),
                log.getRootPartnerId(), log.getHttpMethod(), log.getPath(), log.getQueryString(),
                log.getStatusCode(), log.getIpAddress());
    }
}
