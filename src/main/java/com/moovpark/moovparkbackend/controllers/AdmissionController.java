package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AdmissionRequests.*;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.*;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.PlacementTestService;
import com.moovpark.moovparkbackend.services.TrialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Tuyển sinh có lịch: kiểm tra đầu vào và học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3). Phạm vi lấy từ token. Đặt lịch trên lead
 * theo luật ghi lead (chủ phủ cả cây, nhân viên chỉ lead giao cho mình); chấm test và điểm danh / nhận xét học thử còn mở cho
 * giáo viên được giao và học vụ (xem {@code AdmissionAccess}).
 */
@RestController
@RequestMapping("/api/admissions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','TEACHER')")
@Tag(name = "Admissions", description = "Placement tests and trial classes")
public class AdmissionController {

    private static final String LEAD_STAFF = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')";

    /** Màn học thử trên web quản trị: SALES làm việc ở phễu center-web nên không nằm ở đây. */
    private static final String TRIAL_ADMIN = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')";

    private final PlacementTestService placementTestService;
    private final TrialService trialService;
    private final LeadService leadService;
    private final CallerContextService callerContextService;

    // ───────────────────────────── kiểm tra đầu vào ─────────────────────────────

    @Operation(summary = "Placement tests of a lead")
    @PreAuthorize(LEAD_STAFF)
    @GetMapping("/leads/{leadId}/placement-tests")
    public List<PlacementTestDto> placementTests(@PathVariable Integer leadId, @AuthenticationPrincipal User user) {
        return placementTestService.forLead(leadService.writableLead(user, leadId));
    }

    @Operation(summary = "Schedule a placement test for a lead; the lead moves to Consulted")
    @PreAuthorize(LEAD_STAFF)
    @PostMapping("/leads/{leadId}/placement-tests")
    public PlacementTestDto schedulePlacementTest(@PathVariable Integer leadId,
                                                  @Valid @RequestBody SchedulePlacementTestRequest request,
                                                  @AuthenticationPrincipal User user) {
        return placementTestService.schedule(leadService.writableLead(user, leadId), request, user);
    }

    @Operation(summary = "Upcoming placement tests of the school (a branch sees its own)")
    @PreAuthorize(LEAD_STAFF)
    @GetMapping("/placement-tests/upcoming")
    public List<PlacementTestDto> upcomingPlacementTests(@AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return placementTestService.upcoming(ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Move a scheduled placement test")
    @PreAuthorize(LEAD_STAFF)
    @PutMapping("/placement-tests/{id}/schedule")
    public PlacementTestDto reschedulePlacementTest(@PathVariable Integer id, @Valid @RequestBody RescheduleRequest request,
                                                    @AuthenticationPrincipal User user) {
        return placementTestService.reschedule(id, request.scheduledAt(), user);
    }

    @Operation(summary = "Record the result of a placement test (score, level, scores by framework or an external certificate)")
    @PutMapping("/placement-tests/{id}/result")
    public PlacementTestDto placementResult(@PathVariable Integer id, @Valid @RequestBody PlacementResultRequest request,
                                            @AuthenticationPrincipal User user) {
        return placementTestService.recordResult(id, request, user);
    }

    @Operation(summary = "The child did not come to the placement test; the salesperson is asked to call back")
    @PostMapping("/placement-tests/{id}/no-show")
    public PlacementTestDto placementNoShow(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return placementTestService.markNoShow(id, user);
    }

    @Operation(summary = "Cancel a scheduled placement test")
    @PreAuthorize(LEAD_STAFF)
    @DeleteMapping("/placement-tests/{id}")
    public PlacementTestDto cancelPlacementTest(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return placementTestService.cancel(id, user);
    }

    // ───────────────────────────── học thử ─────────────────────────────

    @Operation(summary = "Sessions that still accept a trial student (class allows trials, free seat, in the next 30 days)")
    @PreAuthorize(LEAD_STAFF)
    @GetMapping("/trial-slots")
    public List<TrialSlot> trialSlots(@RequestParam(required = false) Integer courseId, @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return trialService.slots(ctx.rootId(), branchOf(ctx), courseId);
    }

    @Operation(summary = "Allow or stop trial students in a class")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PutMapping("/classes/{classId}/trial")
    public void setClassTrial(@PathVariable Integer classId, @RequestBody TrialAllowedRequest request,
                              @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        trialService.setAllowTrial(classId, request.allowTrial(), ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Trial bookings of the school (or the caller's branch) by session date; from/to default to the last 30 and next 60 days")
    @PreAuthorize(TRIAL_ADMIN)
    @GetMapping("/trial-bookings")
    public List<TrialBookingDto> trialBookingsOfSchool(
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate from,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate to,
            @RequestParam(required = false) com.moovpark.moovparkbackend.models.enums.TrialBookingStatus status,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return trialService.listForTenant(ctx.rootId(), branchOf(ctx), from, to, status);
    }

    @Operation(summary = "Trial history of a student (the lead it came from)")
    @PreAuthorize(TRIAL_ADMIN)
    @GetMapping("/students/{studentId}/trial-bookings")
    public List<TrialBookingDto> trialBookingsOfStudent(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return trialService.forStudent(studentId, ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Trial bookings of a lead")
    @PreAuthorize(LEAD_STAFF)
    @GetMapping("/leads/{leadId}/trial-bookings")
    public List<TrialBookingDto> trialBookings(@PathVariable Integer leadId, @AuthenticationPrincipal User user) {
        return trialService.forLead(leadService.writableLead(user, leadId));
    }

    @Operation(summary = "Book a lead into a session as a trial student; the lead moves to Trial")
    @PreAuthorize(LEAD_STAFF)
    @PostMapping("/leads/{leadId}/trial-bookings")
    public TrialBookingDto bookTrial(@PathVariable Integer leadId, @Valid @RequestBody BookTrialRequest request,
                                     @AuthenticationPrincipal User user) {
        Lead lead = leadService.writableLead(user, leadId);
        CallerContext ctx = callerContextService.resolve(user);
        return trialService.book(lead, request.scheduleId(), user.getId(), ctx.staffId());
    }

    @Operation(summary = "Cancel an upcoming trial booking")
    @PreAuthorize(LEAD_STAFF)
    @DeleteMapping("/trial-bookings/{id}")
    public TrialBookingDto cancelTrial(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return trialService.cancel(id, user);
    }

    @Operation(summary = "Mark a trial student as attended or no-show (after the session starts)")
    @PutMapping("/trial-bookings/{id}/attendance")
    public TrialBookingDto trialAttendance(@PathVariable Integer id, @Valid @RequestBody TrialAttendanceRequest request,
                                           @AuthenticationPrincipal User user) {
        return trialService.markAttendance(id, request.status(), user);
    }

    @Operation(summary = "Teacher feedback and a recommended course after a trial")
    @PutMapping("/trial-bookings/{id}/feedback")
    public TrialBookingDto trialFeedback(@PathVariable Integer id, @Valid @RequestBody TrialFeedbackRequest request,
                                         @AuthenticationPrincipal User user) {
        return trialService.recordFeedback(id, request.feedback(), request.recommendedCourseId(), user);
    }

    @Operation(summary = "Trial students of a session, for the teacher of that session and the school")
    @GetMapping("/schedules/{scheduleId}/trial-bookings")
    public List<TrialBookingDto> scheduleTrials(@PathVariable Integer scheduleId, @AuthenticationPrincipal User user) {
        return trialService.forSchedule(scheduleId, user);
    }

    /** Chi nhánh của caller; null nếu caller ở trung tâm mẹ. */
    private static Integer branchOf(CallerContext ctx) {
        return ctx.isRootNode() ? null : ctx.partnerId();
    }
}
