package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest;
import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import com.moovpark.moovparkbackend.services.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * AttendanceController — Endpoints điểm danh, check-in giáo viên và đơn nghỉ phép.
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY toàn bộ endpoint đều [APP]: attendance + leave-request là chức năng
 * chỉ dùng trên mobile (Teacher + Parent). Web portal không có UI cho flow này.
 * Nếu sau này có sẽ thêm endpoint riêng không đổi existing.</p>
 */
@RestController
@RequestMapping("/api/app/attendance")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Attendance", description = "Attendance, check-in & leave requests — [APP] only")
public class AttendanceController {

    private final AttendanceService attendanceService;

    // ══════════════════════════════════════════════════════════════
    //                      [APP - Teacher] Attendance
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Teacher] Điểm danh 1 học sinh.
     */
    @Operation(summary = "[APP] Teacher submits attendance for a student")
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

    /**
     * [APP - Teacher] Danh sách điểm danh của 1 buổi học.
     */
    @Operation(summary = "[APP] Get attendance list for a schedule")
    @GetMapping("/{scheduleId}")
    public ResponseEntity<?> getAttendance(@PathVariable Integer scheduleId) {
        return ResponseEntity.ok(attendanceService.getBySchedule(scheduleId));
    }

    /**
     * [APP - Teacher] Teacher check-in buổi học.
     */
    @Operation(summary = "[APP] Teacher checks in for a class session")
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

    // ══════════════════════════════════════════════════════════════
    //                      [APP - Parent] Leave Requests
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Parent] Parent gửi đơn nghỉ kèm file ảnh minh chứng (optional).
     * <p>Thay thế endpoint .NET cũ {@code /api/Kidsmoov/submit/leave-request}.</p>
     *
     * <p>Body multipart:</p>
     * <ul>
     *   <li>{@code studentId}, {@code parentId}, {@code classScheduleId}: form field</li>
     *   <li>{@code reasonType}: enum string (SICK | FAMILY_EVENT | PERSONAL | OTHER)</li>
     *   <li>{@code customReason}: text (nullable)</li>
     *   <li>{@code file}: file ảnh minh chứng (nullable)</li>
     * </ul>
     */
    @Operation(summary = "[APP] Parent submits a leave request (with optional image file)")
    @PostMapping(value = "/leave-requests", consumes = "multipart/form-data")
    public ResponseEntity<?> submitLeaveRequest(
            @RequestParam Integer classScheduleId,
            @RequestParam Integer studentId,
            @RequestParam Integer parentId,
            @RequestParam(required = false) String reasonType,
            @RequestParam(required = false) String customReason,
            @RequestParam(value = "file", required = false) MultipartFile file) {
        try {
            // WHY parse enum defensive: mobile có thể gửi string case-sensitive sai.
            LeaveReasonType parsedReason = null;
            if (reasonType != null && !reasonType.isBlank()) {
                try {
                    parsedReason = LeaveReasonType.valueOf(reasonType.trim().toUpperCase());
                } catch (IllegalArgumentException ignore) {
                    parsedReason = LeaveReasonType.OTHER;
                }
            }

            var leaveRequest = attendanceService.submitLeaveRequest(
                    classScheduleId, studentId, parentId, parsedReason, customReason, file);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Leave request submitted successfully",
                    "data", leaveRequest
            ));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
            log.error("Error submitting leave request: {}", ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Failed to submit leave request"));
        }
    }

    /**
     * [APP - Parent] Lấy danh sách đơn nghỉ của parent.
     * <p>Thay thế endpoint .NET cũ
     * {@code /api/Kidsmoov/get-leaveRequest-byParent}.</p>
     */
    @Operation(summary = "[APP] Get all leave requests by parent")
    @GetMapping("/leave-requests")
    public ResponseEntity<?> getLeaveRequestsByParent(@RequestParam Integer parentId) {
        var leaveRequests = attendanceService.getLeaveRequestsByParent(parentId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", leaveRequests
        ));
    }

    /**
     * [APP - Teacher] Duyệt đơn nghỉ.
     */
    @Operation(summary = "[APP] Teacher approves a leave request")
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

    /**
     * [APP - Teacher] Từ chối đơn nghỉ.
     */
    @Operation(summary = "[APP] Teacher rejects a leave request")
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
