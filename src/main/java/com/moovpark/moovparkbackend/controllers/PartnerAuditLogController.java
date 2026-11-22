package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogItem;
import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogPage;
import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import com.moovpark.moovparkbackend.services.AuditLogQueries;
import com.moovpark.moovparkbackend.services.CallerContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * PartnerAuditLogController — chủ tenant (CENTER/COMPLEX/PARTNER) tự xem vết
 * thao tác ghi trên hệ thống của mình. Đáp ứng nhu cầu minh bạch: "ai trong
 * đội của tôi vừa sửa/xoá cái gì" — không cần liên hệ SYSTEM_ADMIN.
 *
 * <b>Auth scope:</b> Luôn scope theo rootPartnerId của caller (resolve zone
 * con lên Center/Complex gốc) — KHÔNG nhận partnerId qua query param, tránh
 * xem chéo tenant khác.
 */
@RestController
@RequestMapping("/api/partner/audit-logs")
@RequiredArgsConstructor
@Tag(name = "Partner - Audit Log", description = "Vết thao tác ghi của tenant caller")
public class PartnerAuditLogController {

    private final AuditLogRepository auditLogRepository;
    private final CallerContextService callerContextService;

    @Operation(summary = "List audit log của tenant caller, mới nhất trước. Mặc định chỉ thao tác ghi; action=READ|ALL để xem GET")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<AuditLogPage> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        // Root tenant từ CallerContextService (zone → cha) — audit log neo ở root.
        Integer rootPartnerId = callerContextService.resolve(user).rootId();

        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt"));
        Page<AuditLog> pageResult = auditLogRepository.findAll(
                AuditLogQueries.spec(rootPartnerId, actor, action, from, to, true), pageable);

        var items = pageResult.getContent().stream().map(this::toItem).toList();

        return ResponseEntity.ok(new AuditLogPage(
                items, safePage, safeSize,
                pageResult.getTotalElements(),
                pageResult.getTotalPages()));
    }

    @Operation(summary = "Export audit log của tenant caller as CSV (cùng bộ lọc với list)")
    @GetMapping("/export")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> export(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        Integer rootPartnerId = callerContextService.resolve(user).rootId();
        var rows = auditLogRepository.findAll(AuditLogQueries.spec(rootPartnerId, actor, action, from, to, true),
                PageRequest.of(0, 100_000, Sort.by(Sort.Direction.DESC, "occurredAt")));
        StringBuilder csv = new StringBuilder(AuditLogQueries.CSV_HEADER);
        for (AuditLog log : rows.getContent()) csv.append(AuditLogQueries.csvRow(log));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"audit-logs-" + LocalDate.now() + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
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
