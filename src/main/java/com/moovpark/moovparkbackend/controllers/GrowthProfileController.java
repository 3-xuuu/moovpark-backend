package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.GrowthProfileContext;
import com.moovpark.moovparkbackend.dto.request.GrowthProfileRequests.GenerateGrowthProfileRequest;
import com.moovpark.moovparkbackend.dto.request.GrowthProfileRequests.ReviewGrowthProfileRequest;
import com.moovpark.moovparkbackend.dto.request.GrowthProfileRequests.UpdateGrowthProfileRequest;
import com.moovpark.moovparkbackend.dto.response.StudentGrowthProfileResponses.GrowthProfileDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.GrowthProfileService;
import com.moovpark.moovparkbackend.services.StudentGrowthProfileWorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

import java.util.List;

@RestController
@RequestMapping("/api/growth-profiles")
@RequiredArgsConstructor
@Tag(name = "Growth Profiles", description = "Deterministic student growth evidence and readiness")
public class GrowthProfileController {

    private final GrowthProfileService growthProfileService;
    private final StudentGrowthProfileWorkflowService workflowService;
    private final CallerContextService callerContextService;

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Growth profile readiness and skill series; no AI or credit cost")
    @GetMapping("/students/{studentId}/context")
    public ResponseEntity<GrowthProfileContext> getContext(
            @PathVariable Integer studentId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        callerContextService.requireStudent(caller, studentId);
        return ResponseEntity.ok(growthProfileService.getContext(
                studentId,
                caller.rootId(),
                caller.branchId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Manually generate and persist a PENDING growth profile; costs 8 AI credits")
    @PostMapping("/students/{studentId}/generate")
    public ResponseEntity<GrowthProfileDetail> generate(
            @PathVariable Integer studentId,
            @Valid @RequestBody(required = false) GenerateGrowthProfileRequest request,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        callerContextService.requireStudent(caller, studentId);
        return ResponseEntity.ok(workflowService.generate(studentId,
                request == null ? null : request.lang(), caller.rootId(), caller.branchId(), user.getId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] List persisted growth profiles for a student")
    @GetMapping("/students/{studentId}")
    public ResponseEntity<List<GrowthProfileDetail>> list(
            @PathVariable Integer studentId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        callerContextService.requireStudent(caller, studentId);
        return ResponseEntity.ok(workflowService.list(studentId, caller.rootId(), caller.branchId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Get one persisted growth profile")
    @GetMapping("/{id}")
    public ResponseEntity<GrowthProfileDetail> get(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        GrowthProfileDetail profile = workflowService.get(id, caller.rootId(), caller.branchId());
        callerContextService.requireStudent(caller, profile.studentId());
        return ResponseEntity.ok(profile);
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Edit a profile; any edit returns it to PENDING")
    @PutMapping("/{id}")
    public ResponseEntity<GrowthProfileDetail> update(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateGrowthProfileRequest request,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        GrowthProfileDetail profile = workflowService.get(id, caller.rootId(), caller.branchId());
        callerContextService.requireStudent(caller, profile.studentId());
        return ResponseEntity.ok(workflowService.update(id, request, caller.rootId(), caller.branchId(),
                user.getId(), caller.isTeacher()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Admin or academic approval, or return to PENDING")
    @PatchMapping("/{id}/approval")
    public ResponseEntity<GrowthProfileDetail> review(
            @PathVariable Integer id,
            @Valid @RequestBody ReviewGrowthProfileRequest request,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        GrowthProfileDetail profile = workflowService.get(id, caller.rootId(), caller.branchId());
        callerContextService.requireStudent(caller, profile.studentId());
        return ResponseEntity.ok(workflowService.review(id, request.status(), caller.rootId(), caller.branchId(),
                user.getId()));
    }
}
