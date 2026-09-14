package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PartnerResponses;
import com.moovpark.moovparkbackend.models.ImportJob;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ImportJobKind;
import com.moovpark.moovparkbackend.repositories.ImportJobRepository;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Lịch sử import Excel của tenant (đợt A — A6). Chỉ đọc; ghi do {@code ImportJobRecorder}.
 * Đường /api/partner/** → nhóm STAFF_ROUTES ở SecurityConfig.
 */
@RestController
@RequestMapping("/api/partner/import-jobs")
@RequiredArgsConstructor
@Tag(name = "Partner - Import history")
public class ImportJobController {

    private final ImportJobRepository importJobRepository;
    private final PartnerService partnerService;

    public record ImportJobItem(Long id, ImportJobKind kind, String fileName, ImportJob.Mode mode,
                                ImportJob.Status status, int rowsTotal, int created, int linked,
                                int duplicates, int errors, Integer actorUserId, LocalDateTime createdAt) {}

    @Operation(summary = "Recent Excel import runs of the current tenant (root + zones), newest first")
    @GetMapping
    public ResponseEntity<List<ImportJobItem>> list(
            @RequestParam(required = false) ImportJobKind kind,
            @RequestParam(defaultValue = "50") int limit,
            @AuthenticationPrincipal User user) {
        PartnerResponses.PartnerDetail partner = partnerService.findByUserId(user.getId());
        Integer rootId = partner.parentId() != null ? partner.parentId() : partner.id();
        var page = PageRequest.of(0, Math.max(1, Math.min(limit, 200)));
        List<ImportJob> jobs = kind == null
                ? importJobRepository.findByRootPartnerIdOrderByCreatedAtDesc(rootId, page)
                : importJobRepository.findByRootPartnerIdAndKindOrderByCreatedAtDesc(rootId, kind, page);
        return ResponseEntity.ok(jobs.stream().map(j -> new ImportJobItem(
                j.getId(), j.getKind(), j.getFileName(), j.getMode(), j.getStatus(), j.getRowsTotal(),
                j.getCreatedCount(), j.getLinkedCount(), j.getDuplicateCount(), j.getErrorCount(),
                j.getActorUserId(), j.getCreatedAt())).toList());
    }
}
