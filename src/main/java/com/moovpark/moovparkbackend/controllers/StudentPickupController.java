package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PickupRequests.PersonRequest;
import com.moovpark.moovparkbackend.dto.request.PickupRequests.RecordRequest;
import com.moovpark.moovparkbackend.dto.request.PickupRequests.RestrictionRequest;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.PersonDto;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.PickupDto;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.RecordResult;
import com.moovpark.moovparkbackend.dto.response.PickupResponses.StatusDto;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.StudentPickupService;
import com.moovpark.moovparkbackend.services.StudentScopeGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Người được đón và ghi nhận đón về (audit A9-01). Phụ huynh quản lý danh sách của con mình; giáo viên (của buổi học vừa
 * tan) và nhân viên trung tâm ghi "đã đón bởi …". Mỗi audience tự kiểm quyền với học viên ở đây, service không kiểm lại.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Student pickup", description = "Authorized pickup people and pickup records")
public class StudentPickupController {

    private static final String STAFF = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')";
    private static final String STAFF_BASE = "/api/partner/enrollments/students/{studentId}";

    private final StudentPickupService service;
    private final AppIdentityGuard identityGuard;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;
    private final StudentScopeGuard studentScopeGuard;
    private final TeacherRepository teacherRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final StudentClassRepository studentClassRepository;

    // ───────────────────────────── phụ huynh ─────────────────────────────

    @Operation(summary = "Pickup list, restriction note and whether a list is required for the child")
    @GetMapping("/api/app/students/{studentId}/pickup")
    @PreAuthorize("hasRole('PARENT')")
    public StatusDto parentStatus(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        requireOwnChild(user, studentId);
        return service.status(studentId);
    }

    @Operation(summary = "Parent adds a person allowed to pick the child up")
    @PostMapping("/api/app/students/{studentId}/pickup-persons")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PARENT')")
    public PersonDto parentAdd(@PathVariable Integer studentId, @Valid @RequestBody PersonRequest request,
                               @AuthenticationPrincipal User user) {
        requirePickupRights(user, studentId);
        return service.addPerson(studentId, request, user.getId());
    }

    @Operation(summary = "Parent edits a person on the pickup list")
    @PutMapping("/api/app/students/{studentId}/pickup-persons/{personId}")
    @PreAuthorize("hasRole('PARENT')")
    public PersonDto parentUpdate(@PathVariable Integer studentId, @PathVariable Integer personId,
                                  @Valid @RequestBody PersonRequest request, @AuthenticationPrincipal User user) {
        requirePickupRights(user, studentId);
        return service.updatePerson(studentId, personId, request);
    }

    @Operation(summary = "Parent removes a person from the pickup list")
    @DeleteMapping("/api/app/students/{studentId}/pickup-persons/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('PARENT')")
    public void parentRemove(@PathVariable Integer studentId, @PathVariable Integer personId,
                             @AuthenticationPrincipal User user) {
        requirePickupRights(user, studentId);
        service.removePerson(studentId, personId);
    }

    @Operation(summary = "Parent sets who must not pick the child up (e.g. a court decision)")
    @PutMapping("/api/app/students/{studentId}/pickup-restriction")
    @PreAuthorize("hasRole('PARENT')")
    public StatusDto parentRestriction(@PathVariable Integer studentId, @Valid @RequestBody RestrictionRequest request,
                                       @AuthenticationPrincipal User user) {
        requirePickupRights(user, studentId);
        return service.setRestriction(studentId, request.note());
    }

    @Operation(summary = "Who picked the child up recently")
    @GetMapping("/api/app/students/{studentId}/pickups")
    @PreAuthorize("hasRole('PARENT')")
    public List<PickupDto> parentHistory(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        requireOwnChild(user, studentId);
        return service.history(studentId);
    }

    // ───────────────────────────── giáo viên ─────────────────────────────

    @Operation(summary = "Teacher reads the pickup list of a student of the session just taught")
    @GetMapping("/api/app/pickups/schedules/{scheduleId}/students/{studentId}")
    @PreAuthorize("hasRole('TEACHER')")
    public StatusDto teacherStatus(@PathVariable Integer scheduleId, @PathVariable Integer studentId,
                                   @AuthenticationPrincipal User user) {
        requireTeacherOfSession(user, scheduleId, studentId);
        return service.status(studentId);
    }

    @Operation(summary = "Teacher records who picked a student up after the session")
    @PostMapping("/api/app/pickups")
    @PreAuthorize("hasRole('TEACHER')")
    public RecordResult teacherRecord(@Valid @RequestBody RecordRequest request, @AuthenticationPrincipal User user) {
        if (request.scheduleId() == null) {
            throw new BusinessException("PICKUP_SCHEDULE_REQUIRED", "Teachers record a pickup against the session just taught.");
        }
        requireTeacherOfSession(user, request.scheduleId(), request.studentId());
        return service.record(request, user.getId());
    }

    // ───────────────────────────── nhân viên trung tâm ─────────────────────────────

    @Operation(summary = "Staff reads the pickup list of a student of the school")
    @GetMapping(STAFF_BASE + "/pickup")
    @PreAuthorize(STAFF)
    public StatusDto staffStatus(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return service.status(studentId);
    }

    @Operation(summary = "Staff adds a person to the pickup list (e.g. from a signed paper form)")
    @PostMapping(STAFF_BASE + "/pickup-persons")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(STAFF)
    public PersonDto staffAdd(@PathVariable Integer studentId, @Valid @RequestBody PersonRequest request,
                              @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return service.addPerson(studentId, request, user.getId());
    }

    @Operation(summary = "Staff edits a person on the pickup list")
    @PutMapping(STAFF_BASE + "/pickup-persons/{personId}")
    @PreAuthorize(STAFF)
    public PersonDto staffUpdate(@PathVariable Integer studentId, @PathVariable Integer personId,
                                 @Valid @RequestBody PersonRequest request, @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return service.updatePerson(studentId, personId, request);
    }

    @Operation(summary = "Staff removes a person from the pickup list")
    @DeleteMapping(STAFF_BASE + "/pickup-persons/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(STAFF)
    public void staffRemove(@PathVariable Integer studentId, @PathVariable Integer personId,
                            @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        service.removePerson(studentId, personId);
    }

    @Operation(summary = "Staff records the restriction note of a student (e.g. a court decision shown by the parent)")
    @PutMapping(STAFF_BASE + "/pickup-restriction")
    @PreAuthorize(STAFF)
    public StatusDto staffRestriction(@PathVariable Integer studentId, @Valid @RequestBody RestrictionRequest request,
                                      @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return service.setRestriction(studentId, request.note());
    }

    @Operation(summary = "Staff reads who picked the student up recently")
    @GetMapping(STAFF_BASE + "/pickups")
    @PreAuthorize(STAFF)
    public List<PickupDto> staffHistory(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return service.history(studentId);
    }

    @Operation(summary = "Staff records who picked a student up; a person outside the list needs a written reason")
    @PostMapping("/api/partner/enrollments/pickups")
    @PreAuthorize(STAFF)
    public RecordResult staffRecord(@Valid @RequestBody RecordRequest request, @AuthenticationPrincipal User user) {
        scoped(user, request.studentId());
        return service.record(request, user.getId());
    }

    // ───────────────────────────── guards ─────────────────────────────

    /** Sửa danh sách người đón cần quyền đón của người giám hộ (người chính luôn có). */
    private void requirePickupRights(User user, Integer studentId) {
        identityGuard.requireChildWith(identityGuard.requireParent(user, null), studentId,
                com.moovpark.moovparkbackend.services.GuardianAccessService.Right.PICKUP);
    }

    private void requireOwnChild(User user, Integer studentId) {
        identityGuard.requireChild(identityGuard.requireParent(user, null), studentId);
    }

    private void requireTeacherOfSession(User user, Integer scheduleId, Integer studentId) {
        Integer teacherId = teacherRepository.findByUserId(user.getId()).map(t -> t.getId())
                .orElseThrow(() -> new ForbiddenException("Only teachers may access teacher pickup."));
        var schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        if (!teacherId.equals(schedule.getTeacherId())) {
            throw new ForbiddenException("Teachers may only record pickups for their assigned sessions.");
        }
        var enrollment = studentClassRepository.findByStudentIdAndClassId(studentId, schedule.getClassId());
        if (enrollment.isEmpty() || enrollment.get().isWithdrawn()) {
            throw new ForbiddenException("Student is not actively enrolled in this session's class.");
        }
    }

    private void scoped(User user, Integer studentId) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer branchId = ctx.isRootNode() ? null : ctx.partnerId();
        if (branchId != null) {
            delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_STUDENTS);
        }
        studentScopeGuard.assertInScope(studentId, ctx.rootId(), branchId);
    }
}
