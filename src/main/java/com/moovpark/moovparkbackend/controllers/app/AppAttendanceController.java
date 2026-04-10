package com.moovpark.moovparkbackend.controllers.app;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.*;
import com.moovpark.moovparkbackend.services.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AppAttendanceController — Mobile app endpoints for attendance, teacher check-in, leave requests.
 * WHY tách từ KidsmoovController: Gộp attendance + leave request vì cùng domain điểm danh.
 */
@RestController
@RequestMapping("/api/app/attendance")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "App - Attendance", description = "Attendance, check-in & leave requests (mobile app)")
public class AppAttendanceController {

    private final AttendanceService attendanceService;

    // ──────────────────── Attendance ────────────────────

    @Operation(summary = "Teacher submits attendance for a student")
    @PostMapping
    public ResponseEntity<?> submitAttendance(@Valid @RequestBody AttendanceRequest request) {
        try {
            var attendance = attendanceService.recordAttendance(
                    request.scheduleId(), request.studentId(), request.status(), request.note());
            return ResponseEntity.ok(Map.of("success", true, "data", attendance));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Get attendance list for a schedule")
    @GetMapping("/{scheduleId}")
    public ResponseEntity<?> getAttendance(@PathVariable Integer scheduleId) {
        var attendanceList = attendanceService.getBySchedule(scheduleId);
        return ResponseEntity.ok(attendanceList);
    }

    @Operation(summary = "Teacher checks in for a class session")
    @PostMapping("/teacher-checkin")
    public ResponseEntity<?> teacherCheckIn(@RequestParam Integer scheduleId,
                                            @RequestParam Integer teacherId) {
        try {
            var checkIn = attendanceService.teacherCheckIn(scheduleId, teacherId);
            return ResponseEntity.ok(Map.of("success", true, "data", checkIn));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── Leave Requests ────────────────────

    @Operation(summary = "Parent submits a leave request")
    @PostMapping("/leave-requests")
    public ResponseEntity<?> submitLeaveRequest(@Valid @RequestBody LeaveRequestSubmit request) {
        try {
            var leaveRequest = attendanceService.submitLeaveRequest(
                    request.scheduleId(), request.studentId(), request.parentId(), request.reason());
            return ResponseEntity.ok(Map.of("success", true, "data", leaveRequest));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Teacher approves a leave request")
    @PutMapping("/leave-requests/{id}/approve")
    public ResponseEntity<?> approveLeaveRequest(@PathVariable Integer id,
                                                  @RequestParam Integer teacherId) {
        try {
            var result = attendanceService.approveLeaveRequest(id, teacherId);
            return ResponseEntity.ok(Map.of("success", true, "data", result));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Teacher rejects a leave request")
    @PutMapping("/leave-requests/{id}/reject")
    public ResponseEntity<?> rejectLeaveRequest(@PathVariable Integer id,
                                                 @RequestParam Integer teacherId) {
        try {
            var result = attendanceService.rejectLeaveRequest(id, teacherId);
            return ResponseEntity.ok(Map.of("success", true, "data", result));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }
}
