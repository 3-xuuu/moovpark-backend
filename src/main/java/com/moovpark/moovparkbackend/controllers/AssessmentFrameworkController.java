package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.dto.request.AssessmentFrameworkRequests.FrameworkRequest;
import com.moovpark.moovparkbackend.dto.request.AssessmentFrameworkRequests.PreviewRequest;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.FrameworkDetail;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.FrameworkExport;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.FrameworkSummary;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.ValidationResult;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AssessmentFrameworkService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import com.moovpark.moovparkbackend.services.CallerContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Khung đánh giá tuỳ biến (docs/HOC_BA_DIEN_TU_PLAN.md H2). Khung thuộc trung tâm mẹ: mọi nhân sự và giáo viên của chuỗi đọc
 * được; chỉ trung tâm mẹ (chủ + học vụ) soạn và công bố. Trung tâm lấy từ token, không từ tham số client.
 */
@RestController
@RequestMapping("/api/assessment-frameworks")
@RequiredArgsConstructor
@Tag(name = "Assessment frameworks", description = "Custom grading frameworks for report cards")
public class AssessmentFrameworkController {

    private static final String READERS = "hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')";
    private static final String WRITERS = "hasAnyRole('CENTER','COMPLEX','ACADEMIC')";

    private final AssessmentFrameworkService frameworkService;
    private final CallerContextService callerContextService;

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] List the center's assessment frameworks (all versions)")
    @GetMapping
    public List<FrameworkSummary> list(@AuthenticationPrincipal User user) {
        return frameworkService.list(callerContextService.templateScope(callerContextService.resolve(user)).rootTenantId());
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Get one framework version with its full definition")
    @GetMapping("/{id}")
    public FrameworkDetail get(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return frameworkService.get(callerContextService.templateScope(callerContextService.resolve(user)).rootTenantId(), id);
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Export a framework as JSON for sharing or backup")
    @GetMapping("/{id}/export")
    public FrameworkExport export(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return frameworkService.export(callerContextService.templateScope(callerContextService.resolve(user)).rootTenantId(), id);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Create a draft framework (empty, or imported from an export)")
    @PostMapping
    public ResponseEntity<FrameworkDetail> create(@Valid @RequestBody FrameworkRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = writeRoot(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(frameworkService.create(ctx.rootId(), user.getId(), request));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Update a draft framework")
    @PutMapping("/{id}")
    public FrameworkDetail update(@PathVariable Integer id, @Valid @RequestBody FrameworkRequest request,
                                  @AuthenticationPrincipal User user) {
        return frameworkService.update(writeRoot(user).rootId(), id, request);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Delete a draft framework")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        frameworkService.delete(writeRoot(user).rootId(), id);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Check a framework: types, references, cycles, weights, overlapping ranges")
    @PostMapping("/{id}/validate")
    public ValidationResult validate(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return frameworkService.validate(writeRoot(user).rootId(), id);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Publish a valid draft; the version becomes immutable")
    @PostMapping("/{id}/publish")
    public FrameworkDetail publish(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return frameworkService.publish(writeRoot(user).rootId(), user.getId(), id);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Start a new draft version copied from this one")
    @PostMapping("/{id}/new-version")
    public ResponseEntity<FrameworkDetail> newVersion(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(frameworkService.newVersion(writeRoot(user).rootId(), user.getId(), id));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Try the framework on sample scores; nothing is saved")
    @PostMapping("/{id}/preview")
    public AssessmentEngine.Output preview(@PathVariable Integer id, @RequestBody PreviewRequest request,
                                           @AuthenticationPrincipal User user) {
        return frameworkService.preview(writeRoot(user).rootId(), id, request);
    }

    /** Chỉ chủ trung tâm mẹ và nhân sự trung tâm mẹ được soạn khung. */
    private CallerContext writeRoot(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (ctx.persona() != Persona.ROOT_OWNER && ctx.persona() != Persona.ROOT_STAFF) {
            throw new ForbiddenException("Only the head office of the center can change assessment frameworks.");
        }
        return ctx;
    }
}
