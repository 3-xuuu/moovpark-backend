package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogItem;
import com.moovpark.moovparkbackend.dto.response.AuditLogResponses.AuditLogPage;
import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
    private final PartnerRepository partnerRepository;
    private final PartnerService partnerService;

    @Operation(summary = "List audit log của tenant caller, mới nhất trước")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<AuditLogPage> list(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        Integer callerPartnerId = partnerService.findByUserId(user.getId()).id();
        Integer rootPartnerId = resolveRootPartnerId(callerPartnerId);

        var pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "occurredAt"));
        Page<AuditLog> pageResult = auditLogRepository.findByRootPartnerIdOrderByOccurredAtDesc(rootPartnerId, pageable);

        var items = pageResult.getContent().stream().map(this::toItem).toList();

        return ResponseEntity.ok(new AuditLogPage(
                items, safePage, safeSize,
                pageResult.getTotalElements(),
                pageResult.getTotalPages()));
    }

    /** Zone con → resolve lên Center/Complex gốc, mirror PlanQuotaValidator/TrialReadOnlyFilter. */
    private Integer resolveRootPartnerId(Integer callerPartnerId) {
        Partner caller = partnerRepository.findById(callerPartnerId).orElseThrow();
        return caller.getParentId() != null ? caller.getParentId() : caller.getId();
    }

    private AuditLogItem toItem(AuditLog log) {
        return new AuditLogItem(
                log.getId(), log.getOccurredAt(),
                log.getActorUsername(), log.getActorRole(), log.getActorPartnerId(),
                log.getRootPartnerId(), log.getHttpMethod(), log.getPath(),
                log.getStatusCode(), log.getIpAddress());
    }
}
