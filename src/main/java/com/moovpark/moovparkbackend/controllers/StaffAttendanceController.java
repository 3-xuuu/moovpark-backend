package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.LeaveRequestResponse.LeaveRequestDto;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Đường của nhân viên cho điểm danh và đơn nghỉ (audit A4-03/A4-04, Q8/Q10): học vụ, lễ tân và chủ duyệt đơn nghỉ khi
 * giáo viên vắng; học vụ và chủ sửa điểm danh ngoài cửa sổ sửa tự do của giáo viên, kèm lý do và nhật ký.
 */
@RestController
@RequestMapping("/api/partner/attendance")
@RequiredArgsConstructor
@Tag(name = "Staff attendance", description = "Leave request approval and attendance corrections by staff")
public class StaffAttendanceController {

    private static final String LEAVE_STAFF = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')";
    private static final String CORRECTION_STAFF = "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')";

    private final AttendanceServiceImpl attendanceService;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;

    public record CorrectionRequest(@NotBlank String status, String note, @NotBlank String reason) {}

    @Operation(summary = "Leave requests waiting for a decision in the caller's center or branch")
    @GetMapping("/leave-requests/pending")
    @PreAuthorize(LEAVE_STAFF)
    public List<LeaveRequestDto> pending(@AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        return attendanceService.pendingLeaveRequests(ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Staff approves a leave request")
    @PutMapping("/leave-requests/{id}/approve")
    @PreAuthorize(LEAVE_STAFF)
    public LeaveRequestDto approve(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        return attendanceService.approveLeaveRequestByStaff(ctx.rootId(), branchOf(ctx), id, user.getId());
    }

    @Operation(summary = "Staff rejects a leave request")
    @PutMapping("/leave-requests/{id}/reject")
    @PreAuthorize(LEAVE_STAFF)
    public LeaveRequestDto reject(@PathVariable Integer id,
                                  @RequestParam(required = false) String reason,
                                  @AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        return attendanceService.rejectLeaveRequestByStaff(ctx.rootId(), branchOf(ctx), id, user.getId(), reason);
    }

    @Operation(summary = "Academic office reads attendance and roster state for a session")
    @GetMapping("/schedules/{scheduleId}")
    @PreAuthorize(CORRECTION_STAFF)
    public List<Attendance> getByStaff(@PathVariable Integer scheduleId, @AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        return attendanceService.getByScheduleForStaff(ctx.rootId(), branchOf(ctx), scheduleId);
    }

    @Operation(summary = "Academic office enters attendance for a whole session")
    @PutMapping("/schedules/{scheduleId}")
    @PreAuthorize(CORRECTION_STAFF)
    public Map<String, Object> saveByStaff(@PathVariable Integer scheduleId,
                                           @RequestBody List<@Valid AttendanceRequest> rows,
                                           @AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        int saved = attendanceService.recordAttendanceByStaff(ctx.rootId(), branchOf(ctx), scheduleId, rows);
        return Map.of("success", true, "saved", saved);
    }

    @Operation(summary = "Academic office corrects attendance outside the teacher's edit window; a reason is mandatory")
    @PutMapping("/schedules/{scheduleId}/students/{studentId}")
    @PreAuthorize(CORRECTION_STAFF)
    public Map<String, Object> correct(@PathVariable Integer scheduleId, @PathVariable Integer studentId,
                                       @Valid @RequestBody CorrectionRequest request,
                                       @AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        Attendance saved = attendanceService.correctAttendance(ctx.rootId(), branchOf(ctx), scheduleId, studentId,
                request.status(), request.note(), request.reason(), user.getId());
        return Map.of("success", true, "status", saved.getStatus().name());
    }

    private CallerContext scope(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (branchOf(ctx) != null) {
            delegationGuard.assertDelegated(ctx.partnerId(), DelegatedCapability.MANAGE_STUDENTS);
        }
        return ctx;
    }

    private static Integer branchOf(CallerContext ctx) {
        return ctx.isRootNode() ? null : ctx.partnerId();
    }
}
