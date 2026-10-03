package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.Dashboard;
import com.moovpark.moovparkbackend.dto.request.ChurnRiskRequests.UpdateHandlingStatusRequest;
import com.moovpark.moovparkbackend.dto.request.ChurnRiskRequests.UpdateMessageDraftRequest;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.DashboardSummary;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskSnapshotResponses.SnapshotDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ChurnRiskService;
import com.moovpark.moovparkbackend.services.ChurnRiskWorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import jakarta.validation.Valid;

import static org.springframework.data.domain.Sort.Direction.DESC;

@RestController
@RequestMapping("/api/churn-risks")
@RequiredArgsConstructor
@Tag(name = "Churn Risks", description = "Deterministic early-warning evidence; no AI or credit cost")
public class ChurnRiskController {

    private final ChurnRiskService churnRiskService;
    private final ChurnRiskWorkflowService workflowService;
    private final CallerContextService callerContextService;

    @GetMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] List students needing attention using deterministic rules")
    public ResponseEntity<Dashboard> list(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        LocalDate effectiveDate = asOf == null ? LocalDate.now() : asOf;
        return ResponseEntity.ok(churnRiskService.assess(
                caller.rootId(), caller.branchId(), caller.visiblePartnerIds(), effectiveDate));
    }

    @GetMapping("/snapshots")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] List persisted weekly churn-risk snapshots")
    public ResponseEntity<Page<SnapshotDetail>> listSnapshots(
            @RequestParam(required = false) Integer branchId,
            @RequestParam(required = false) ChurnRiskHandlingStatus status,
            @RequestParam(required = false) String level,
            @PageableDefault(size = 20, sort = {"assessmentWeek", "score"}, direction = DESC) Pageable pageable,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(workflowService.list(
                caller.rootId(), caller.branchId(), branchId, status, level, pageable));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Churn-risk dashboard counters and frozen 60-day retention outcomes")
    public ResponseEntity<DashboardSummary> dashboard(
            @RequestParam(required = false) Integer branchId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(workflowService.dashboard(
                caller.rootId(), caller.branchId(), branchId, LocalDate.now()));
    }

    @GetMapping("/snapshots/{id}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Get one churn-risk snapshot with evidence and outreach draft")
    public ResponseEntity<SnapshotDetail> getSnapshot(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(workflowService.get(id, caller.rootId(), caller.branchId()));
    }

    @PatchMapping("/snapshots/{id}/status")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Mark churn-risk snapshot contacted, resolved, or dismissed")
    public ResponseEntity<SnapshotDetail> updateStatus(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateHandlingStatusRequest request,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(workflowService.updateStatus(id, request.status(), request.note(),
                caller.rootId(), caller.branchId(), user.getId()));
    }

    @PatchMapping("/snapshots/{id}/message-draft")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Edit a parent outreach draft before contact")
    public ResponseEntity<SnapshotDetail> updateMessageDraft(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateMessageDraftRequest request,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(workflowService.updateMessageDraft(
                id, request.messageDraft(), caller.rootId(), caller.branchId()));
    }
}
