package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AcademicCalendarRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicCalendarResponses.*;
import com.moovpark.moovparkbackend.dto.response.AssessmentFrameworkResponses.FrameworkDetail;
import com.moovpark.moovparkbackend.services.AssessmentFrameworkService;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PeriodStatus;
import com.moovpark.moovparkbackend.services.AcademicCalendarService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TemplateScope;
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
import java.util.function.Predicate;

/**
 * Lịch học vụ: năm học, loại kỳ, kỳ và lớp thuộc kỳ (docs/HOC_BA_DIEN_TU_PLAN.md H1).
 *
 * <p>Lịch thuộc trung tâm mẹ: mọi nhân sự và giáo viên của chuỗi đọc được; chỉ trung tâm mẹ (chủ + nhân sự học vụ) ghi.
 * Chi nhánh không tự dựng lịch riêng — học bạ của một học viên phải xếp theo một lịch duy nhất dù học viên chuyển chi
 * nhánh (plan Q13). Root tenant luôn lấy từ token, không từ tham số client.</p>
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Academic calendar", description = "Academic years, period types and periods for report cards")
public class AcademicCalendarController {

    private static final String READERS = "hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')";
    private static final String WRITERS = "hasAnyRole('CENTER','COMPLEX','ACADEMIC')";

    private final AcademicCalendarService calendarService;
    private final CallerContextService callerContextService;
    private final AssessmentFrameworkService frameworkService;
    private final com.moovpark.moovparkbackend.services.ClassGraderService graderService;

    // ─── Năm học ───

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] List academic years of the center")
    @GetMapping("/api/academic-years")
    public List<YearResponse> listYears(@AuthenticationPrincipal User user) {
        return calendarService.listYears(readScope(user).rootTenantId());
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Create an academic year")
    @PostMapping("/api/academic-years")
    public ResponseEntity<YearResponse> createYear(@Valid @RequestBody YearRequest request,
                                                   @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(calendarService.createYear(writeRoot(user).rootId(), request));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Update an academic year")
    @PutMapping("/api/academic-years/{id}")
    public YearResponse updateYear(@PathVariable Integer id, @Valid @RequestBody YearRequest request,
                                   @AuthenticationPrincipal User user) {
        return calendarService.updateYear(writeRoot(user).rootId(), id, request);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Delete an academic year that has no periods")
    @DeleteMapping("/api/academic-years/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteYear(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        calendarService.deleteYear(writeRoot(user).rootId(), id);
    }

    // ─── Loại kỳ ───

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] List period types of the center")
    @GetMapping("/api/period-types")
    public List<PeriodTypeResponse> listPeriodTypes(@AuthenticationPrincipal User user) {
        return calendarService.listPeriodTypes(readScope(user).rootTenantId());
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Create a period type")
    @PostMapping("/api/period-types")
    public ResponseEntity<PeriodTypeResponse> createPeriodType(@Valid @RequestBody PeriodTypeRequest request,
                                                               @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(calendarService.createPeriodType(writeRoot(user).rootId(), request));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Update a period type")
    @PutMapping("/api/period-types/{id}")
    public PeriodTypeResponse updatePeriodType(@PathVariable Integer id, @Valid @RequestBody PeriodTypeRequest request,
                                               @AuthenticationPrincipal User user) {
        return calendarService.updatePeriodType(writeRoot(user).rootId(), id, request);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Delete a period type that no period uses")
    @DeleteMapping("/api/period-types/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePeriodType(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        calendarService.deletePeriodType(writeRoot(user).rootId(), id);
    }

    // ─── Kỳ ───

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] List periods, optionally of one academic year")
    @GetMapping("/api/academic-periods")
    public List<PeriodResponse> listPeriods(@RequestParam(required = false) Integer yearId,
                                            @RequestParam(required = false) Integer classId,
                                            @RequestParam(required = false) PeriodStatus status,
                                            @AuthenticationPrincipal User user) {
        return calendarService.listPeriods(readScope(user).rootTenantId(), yearId, classId, status);
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Get one period")
    @GetMapping("/api/academic-periods/{id}")
    public PeriodResponse getPeriod(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return calendarService.getPeriod(readScope(user).rootTenantId(), id);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Create a period")
    @PostMapping("/api/academic-periods")
    public ResponseEntity<PeriodResponse> createPeriod(@Valid @RequestBody PeriodRequest request,
                                                       @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(calendarService.createPeriod(writeRoot(user).rootId(), request));
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Update a period that is not locked")
    @PutMapping("/api/academic-periods/{id}")
    public PeriodResponse updatePeriod(@PathVariable Integer id, @Valid @RequestBody PeriodRequest request,
                                       @AuthenticationPrincipal User user) {
        return calendarService.updatePeriod(writeRoot(user).rootId(), id, request);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Delete an open period that has no sub-periods")
    @DeleteMapping("/api/academic-periods/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePeriod(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        calendarService.deletePeriod(writeRoot(user).rootId(), id);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Move a period OPEN → GRADING → LOCKED; reopening a locked period needs the owner and a reason")
    @PatchMapping("/api/academic-periods/{id}/status")
    public PeriodResponse changeStatus(@PathVariable Integer id, @Valid @RequestBody PeriodStatusRequest request,
                                       @AuthenticationPrincipal User user) {
        CallerContext ctx = writeRoot(user);
        return calendarService.changeStatus(ctx.rootId(), id, request, user.getId(), ctx.persona() == Persona.ROOT_OWNER);
    }

    // ─── Lớp thuộc kỳ ───

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Classes of a period that the caller can see")
    @GetMapping("/api/academic-periods/{id}/classes")
    public List<PeriodClassResponse> listPeriodClasses(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        TemplateScope scope = readScope(user);
        // Chi nhánh chỉ thấy lớp của mình; giáo viên thấy lớp của trung tâm mẹ và các chi nhánh được phân công.
        Predicate<Integer> visible = null;
        if (scope.isBranch()) {
            visible = scope.branchId()::equals;
        } else if (scope.branchIds() != null) {
            visible = branch -> scope.rootTenantId().equals(branch) || scope.branchIds().contains(branch);
        }
        return calendarService.listPeriodClasses(scope.rootTenantId(), id, visible);
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] The assessment framework locked for a class in a period; 204 when the class has none")
    @GetMapping("/api/academic-periods/{id}/classes/{classId}/framework")
    public ResponseEntity<FrameworkDetail> classFramework(@PathVariable Integer id, @PathVariable Integer classId,
                                                          @AuthenticationPrincipal User user) {
        Integer root = readScope(user).rootTenantId();
        return calendarService.classFrameworkId(root, id, classId)
                .map(frameworkId -> ResponseEntity.ok(frameworkService.get(root, frameworkId)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Pick the assessment framework of a class for the period (null clears it)")
    @PutMapping("/api/academic-periods/{id}/classes/{classId}/framework")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setClassFramework(@PathVariable Integer id, @PathVariable Integer classId,
                                  @RequestBody ClassFrameworkRequest request, @AuthenticationPrincipal User user) {
        calendarService.setClassFramework(writeRoot(user).rootId(), id, classId, request.frameworkId());
    }

    @PreAuthorize(READERS)
    @Operation(summary = "[WEB] Subject teachers of a class in a period (subjects without one belong to the homeroom teacher)")
    @GetMapping("/api/academic-periods/{id}/classes/{classId}/graders")
    public List<com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.GraderInfo> graders(
            @PathVariable Integer id, @PathVariable Integer classId, @AuthenticationPrincipal User user) {
        return graderService.list(readScope(user).rootTenantId(), id, classId);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Replace the subject teachers of a class in a period")
    @PutMapping("/api/academic-periods/{id}/classes/{classId}/graders")
    public List<com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.GraderInfo> setGraders(
            @PathVariable Integer id, @PathVariable Integer classId,
            @Valid @RequestBody GraderAssignmentsRequest request, @AuthenticationPrincipal User user) {
        return graderService.replace(writeRoot(user).rootId(), id, classId,
                request.assignments().stream()
                        .map(a -> new com.moovpark.moovparkbackend.services.ClassGraderService.Assignment(a.itemCode(), a.teacherId()))
                        .toList(),
                user.getId());
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Put classes into an open period")
    @PostMapping("/api/academic-periods/{id}/classes")
    public List<PeriodClassResponse> addClasses(@PathVariable Integer id, @Valid @RequestBody PeriodClassesRequest request,
                                                @AuthenticationPrincipal User user) {
        return calendarService.addClasses(writeRoot(user).rootId(), id, request);
    }

    @PreAuthorize(WRITERS)
    @Operation(summary = "[WEB] Take a class out of an open period")
    @DeleteMapping("/api/academic-periods/{id}/classes/{classId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeClass(@PathVariable Integer id, @PathVariable Integer classId, @AuthenticationPrincipal User user) {
        calendarService.removeClass(writeRoot(user).rootId(), id, classId);
    }

    // ─── Helpers ───

    /** Phạm vi đọc: mọi nhân sự và giáo viên của chuỗi; phụ huynh / quản trị hệ thống bị chặn trong templateScope. */
    private TemplateScope readScope(User user) {
        return callerContextService.templateScope(callerContextService.resolve(user));
    }

    /** Chỉ chủ trung tâm mẹ và nhân sự trung tâm mẹ được ghi lịch học vụ. */
    private CallerContext writeRoot(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (ctx.persona() != Persona.ROOT_OWNER && ctx.persona() != Persona.ROOT_STAFF) {
            throw new ForbiddenException("Only the head office of the center can change the academic calendar.");
        }
        return ctx;
    }
}
