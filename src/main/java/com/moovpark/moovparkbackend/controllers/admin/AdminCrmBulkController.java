package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.CrmBulkRequests.BulkAction;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.response.CrmBulkResponses.AuditEventView;
import com.moovpark.moovparkbackend.dto.response.CrmBulkResponses.BulkResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmBulkService;
import com.moovpark.moovparkbackend.services.crm.CrmExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Set;

/** Thao tác hàng loạt, xuất CSV và nhật ký kiểm toán (Phase 4). */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM bulk & export", description = "Hàng loạt, CSV, nhật ký — nội bộ Moov")
public class AdminCrmBulkController {

    private final CrmBulkService bulkService;
    private final CrmExportService exportService;
    private final CrmAccessGuard guard;

    @Operation(summary = "[CRM] Hàng loạt: gán phụ trách, đổi giai đoạn, thêm/gỡ tag. Marketing chỉ được tag. Trả {updated, skipped[]}")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/bulk")
    public ResponseEntity<BulkResult> bulk(@AuthenticationPrincipal User user, @Valid @RequestBody BulkAction request) {
        return ResponseEntity.ok(bulkService.run(request, user, guard.scopeOf(user)));
    }

    @Operation(summary = "[CRM] Xuất CSV theo bộ lọc (email/SĐT che). full=true: chỉ admin, cần lý do, tối đa 3 lần/ngày")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/export.csv")
    public ResponseEntity<byte[]> export(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) CrmStage stage,
            @RequestParam(required = false) CrmSource source,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(required = false) String province,
            @RequestParam(required = false) Integer minScore,
            @RequestParam(required = false) Integer silentDays,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer createdWithinDays,
            @RequestParam(required = false) Set<String> country,
            @RequestParam(required = false) String sla,
            @RequestParam(required = false) Boolean inSequence,
            @RequestParam(required = false) Integer sequenceId,
            @RequestParam(defaultValue = "false") boolean full,
            @RequestParam(required = false) String reason) {
        Set<String> countries = com.moovpark.moovparkbackend.services.crm.CrmCountries.parseFilter(country);
        var filter = new ContactFilter(q, stage, source, ownerId, mine, unassigned, province, minScore, silentDays, tag,
                createdWithinDays, countries, sla, inSequence, sequenceId);
        String csv = exportService.exportContacts(filter, full, reason, user, guard.scopeOf(user));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("crm-contacts.csv").build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @Operation(summary = "[ADMIN] Nhật ký kiểm toán CRM")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/audit")
    public ResponseEntity<PageResult<AuditEventView>> audit(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Integer actorUserId,
            @RequestParam(required = false) Integer contactId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(exportService.audit(action, actorUserId, contactId, from, to, page, size));
    }
}
