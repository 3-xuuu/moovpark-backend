package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest;
import com.moovpark.moovparkbackend.dto.response.AttendanceResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.services.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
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
    private final com.moovpark.moovparkbackend.services.ScheduleService scheduleService;
    private final com.moovpark.moovparkbackend.repositories.TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassScheduleRepository classScheduleRepository;

    // ══════════════════════════════════════════════════════════════
    //                      [APP - Teacher] Attendance
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Teacher] Điểm danh 1 học sinh.
     */
    @Operation(summary = "[APP] Teacher submits attendance for a student")
    @PostMapping
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> submitAttendance(@Valid @RequestBody AttendanceRequest request,
                                              @AuthenticationPrincipal User user) {
        Integer teacherId = requireTeacher(user, null);
        var attendance = attendanceService.recordAttendance(
                request.scheduleId(), request.studentId(), teacherId, request.status(), request.note());
        return ResponseEntity.ok(Map.of("success", true, "data", attendance));
    }

    /**
     * [APP - Teacher] Điểm danh nhiều học sinh trong 1 request.
     *
     * <p>WHY: app trước đây gửi {@code POST /api/app/attendance} lần lượt cho TỪNG học sinh — lớp 25
     * em là 25 vòng mạng tuần tự, mỗi vòng lại qua JWT filter (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.5).</p>
     *
     * <p>Lưu theo đúng thứ tự trong MỘT transaction: gặp bản ghi lỗi đầu tiên thì ném đúng lỗi đó ra và KHÔNG bản ghi nào
     * được lưu (trước đây các bản ghi đứng trước dòng lỗi đã bị ghi — TC-B-12). Gửi lại cả lô sau khi sửa là an toàn vì
     * điểm danh là upsert. Endpoint đơn lẻ giữ nguyên cho app bản cũ.</p>
     */
    @Operation(summary = "[APP] Teacher submits attendance for many students in one request")
    @PostMapping("/bulk")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> submitAttendanceBulk(@Valid @RequestBody com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceBulkRequest request,
                                                  @AuthenticationPrincipal User user) {
        Integer teacherId = requireTeacher(user, null);
        int saved = attendanceService.recordAttendanceBatch(teacherId, request.records());
        // TC-B-12: roster thiếu học viên không chặn (giáo viên có thể điểm danh dần) nhưng phải được báo.
        var missing = attendanceService.missingRoster(request.records());
        if (missing == null || missing.isEmpty()) {
            return ResponseEntity.ok(Map.of("success", true, "saved", saved));
        }
        var warnings = missing.entrySet().stream()
                .<Map<String, Object>>map(e -> Map.of("code", "ROSTER_INCOMPLETE", "scheduleId", e.getKey(),
                        "missingStudentIds", e.getValue()))
                .toList();
        return ResponseEntity.ok(Map.of("success", true, "saved", saved, "warnings", warnings));
    }

    /**
     * [APP - Teacher] Danh sách điểm danh của 1 buổi học.
     */
    @Operation(summary = "[APP] Get attendance list for a schedule")
    @GetMapping("/{scheduleId}")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> getAttendance(@PathVariable Integer scheduleId,
                                           @AuthenticationPrincipal User user) {
        assertTeacherSchedule(user, scheduleId);
        return ResponseEntity.ok(attendanceService.getBySchedule(scheduleId));
    }

    /**
     * [APP - Teacher] Teacher check-in buổi học.
     */
    @Operation(summary = "[APP] Teacher checks in for a class session")
    @PostMapping("/teacher-checkin")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> teacherCheckIn(@RequestParam Integer scheduleId,
                                            @RequestParam Integer teacherId,
                                            @AuthenticationPrincipal User user) {
        teacherId = requireTeacher(user, teacherId);
        attendanceService.teacherCheckIn(scheduleId, teacherId);
        return ResponseEntity.ok(buildCheckinResponse(teacherId));
    }

    /**
     * [APP - Teacher] Check-out cuối buổi, multipart kèm ảnh ({@code file}, bắt buộc). Giờ do máy chủ ghi; phải đã check-in chính
     * buổi này và đang trong cửa sổ check-out. Gọi không kèm ảnh (app cũ) nhận lỗi {@code CHECKOUT_PHOTO_REQUIRED}.
     */
    @Operation(summary = "[APP] Teacher checks out of a class session with a photo")
    @PostMapping("/teacher-checkout")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> teacherCheckOut(@RequestParam Integer scheduleId,
                                             @RequestParam Integer teacherId,
                                             @RequestParam(value = "file", required = false) MultipartFile file,
                                             @AuthenticationPrincipal User user) {
        teacherId = requireTeacher(user, teacherId);
        attendanceService.teacherCheckOut(scheduleId, teacherId, file);
        return ResponseEntity.ok(buildCheckinResponse(teacherId));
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
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> submitLeaveRequest(
            @RequestParam Integer classScheduleId,
            @RequestParam Integer studentId,
            @RequestParam Integer parentId,
            @RequestParam(required = false) String reasonType,
            @RequestParam(required = false) String customReason,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @AuthenticationPrincipal User user) {
        parentId = requireParent(user, parentId);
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
        } catch (ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException
                 | com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException ex) {
            // Lỗi nghiệp vụ có kiểu rõ ràng (không phải con của mình, buổi đã huỷ/đã kết thúc, không tìm thấy...) phải ra
            // 403/4xx qua GlobalExceptionHandler, không bị gom thành 500 (TC-B-14: khai sai con trả 500).
            throw ex;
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
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> getLeaveRequestsByParent(@RequestParam Integer parentId,
                                                      @AuthenticationPrincipal User user) {
        parentId = requireParent(user, parentId);
        var leaveRequests = attendanceService.getLeaveRequestsByParent(parentId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", leaveRequests
        ));
    }

    /**
     * [APP - Parent] Lịch sử điểm danh của 1 con trong khoảng ngày.
     *
     * <p>{@code studentId} KHÔNG được tin tưởng mù quáng: {@code requestingParentId}
     * resolve từ JWT ({@code @AuthenticationPrincipal}), rồi
     * {@code AttendanceService.getAttendanceForParent} tự xác nhận student đó thuộc
     * về đúng parent này trước khi trả dữ liệu — nếu không, đổi số trên URL là xem
     * được điểm danh con nhà khác. Cùng nguyên tắc {@code assertSelf} ở
     * ChatController.</p>
     *
     * <p>Mặc định 30 ngày gần nhất khi không truyền khoảng, cùng quy ước với
     * {@code StatisticsController} và {@code AttendanceReportController}.</p>
     */
    @Operation(summary = "[APP] Get a child's attendance history within a date range")
    @GetMapping("/for-parent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> getAttendanceForParent(
            @AuthenticationPrincipal User user,
            @RequestParam Integer studentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        Integer parentId = parentRepository.findByUserId(user.getId())
                .map(p -> p.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may view a child's attendance."));

        LocalDate to = toDate != null ? toDate : LocalDate.now();
        LocalDate from = fromDate != null ? fromDate : to.minusDays(30);

        List<AttendanceResponse> data = attendanceService.getAttendanceForParent(parentId, studentId, from, to);
        return ResponseEntity.ok(Map.of("success", true, "data", data));
    }

    /**
     * [APP - Teacher] Duyệt đơn nghỉ.
     */
    @Operation(summary = "[APP] Teacher approves a leave request")
    @PutMapping("/leave-requests/{id}/approve")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> approveLeaveRequest(@PathVariable Integer id,
                                                 @RequestParam Integer teacherId,
                                                 @AuthenticationPrincipal User user) {
        teacherId = requireTeacher(user, teacherId);
        var result = attendanceService.approveLeaveRequest(id, teacherId);
        return ResponseEntity.ok(Map.of("success", true, "data", result));
    }

    /**
     * [APP - Teacher] Từ chối đơn nghỉ.
     */
    /**
     * [APP - Teacher] Check-in kèm ảnh minh chứng (multipart).
     *
     * <p>Thay thế cho {@code /api/Kidsmoov/checkin} cũ. {@code checkInTime} dạng
     * ISO-8601 (vd {@code 2026-04-21T08:15:00}). Nếu null, BE lấy thời điểm hiện tại.</p>
     */
    @Operation(summary = "[APP] Teacher check-in with photo evidence")
    @PostMapping(value = "/teacher-checkin-with-photo",
            consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> teacherCheckInWithPhoto(
            @RequestParam Integer scheduleId,
            @RequestParam Integer teacherId,
            @RequestParam(value = "checkInTime", required = false) String checkInTime,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @AuthenticationPrincipal User user) {
        teacherId = requireTeacher(user, teacherId);
        try {
            java.time.LocalDateTime ts = null;
            if (checkInTime != null && !checkInTime.isBlank()) {
                try {
                    // WHY accept cả Instant (Z) và LocalDateTime plain — mobile có thể
                    //   gửi bất kỳ format ISO nào tuỳ lib.
                    if (checkInTime.endsWith("Z") || checkInTime.contains("+")) {
                        ts = java.time.LocalDateTime.ofInstant(
                                java.time.Instant.parse(checkInTime),
                                java.time.ZoneId.systemDefault());
                    } else {
                        ts = java.time.LocalDateTime.parse(checkInTime);
                    }
                } catch (Exception ignore) { /* fallback to now in service */ }
            }
            var result = attendanceService.teacherCheckInWithPhoto(scheduleId, teacherId, ts, file);
            return ResponseEntity.ok(buildCheckinResponse(teacherId));
        } catch (com.moovpark.moovparkbackend.exceptions.BusinessException
                 | com.moovpark.moovparkbackend.exceptions.ForbiddenException
                 | com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException ex) {
            // Lỗi nghiệp vụ / quyền ra 4xx qua GlobalExceptionHandler, không gói thành 500.
            throw ex;
        } catch (Exception ex) {
            log.error("teacherCheckInWithPhoto error: {}", ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Failed to check in: " + ex.getMessage()));
        }
    }

    private Map<String, Object> buildCheckinResponse(Integer teacherId) {
        // Lấy lại danh sách checkin của giáo viên
        var checkins = attendanceService.getCheckInsByTeacher(teacherId);

        // Lấy lại danh sách schedule tuần này để update UI
        var teacher = teacherRepository.findById(teacherId).orElse(null);
        List<?> schedules = List.of();
        if (teacher != null) {
            var today = java.time.LocalDate.now();
            var start = today.minusDays(today.getDayOfWeek().getValue() % 7);
            var end = start.plusDays(6);
            // WHY rootTenantId: sau V20260514, teacher thuoc root (Complex/Center).
            // Schedule scope theo root tenant nay de cover lich o tat ca zone con.
            schedules = scheduleService.getSchedulesByTeacherAndWeek(teacherId, teacher.getRootTenantId(), start, end);
        }

        return Map.of(
                "success", true,
                "checkins", checkins,
                "result", schedules
        );
    }

    /**
     * [APP - Teacher] Lịch sử check-in của giáo viên.
     */
    @Operation(summary = "[APP] Get check-in history of a teacher")
    @GetMapping("/check-ins")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> getCheckInsByTeacher(@RequestParam Integer teacherId,
                                                  @AuthenticationPrincipal User user) {
        teacherId = requireTeacher(user, teacherId);
        return ResponseEntity.ok(attendanceService.getCheckInsByTeacher(teacherId));
    }

    /**
     * [APP - Teacher] Batch lấy attendance theo list classScheduleIds.
     * <p>WHY POST: body list ID dài, tránh overflow URL khi nhiều schedule.</p>
     */
    @Operation(summary = "[APP] Get attendance for multiple class schedules")
    @PostMapping("/by-class-schedules")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> getAttendancesByScheduleIds(@RequestBody ScheduleIdsRequest request,
                                                         @AuthenticationPrincipal User user) {
        assertTeacherSchedules(user, request.classScheduleIds());
        var list = attendanceService.getByScheduleIds(request.classScheduleIds());
        return ResponseEntity.ok(Map.of("success", true, "data", list));
    }

    /**
     * [APP - Teacher] Batch lấy leave request theo list classScheduleIds.
     */
    @Operation(summary = "[APP] Get leave requests for multiple class schedules")
    @PostMapping("/leave-requests/by-class-schedules")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> getLeaveRequestsByScheduleIds(@RequestBody ScheduleIdsRequest request,
                                                           @AuthenticationPrincipal User user) {
        assertTeacherSchedules(user, request.classScheduleIds());
        var list = attendanceService.getLeaveRequestsByScheduleIds(request.classScheduleIds());
        return ResponseEntity.ok(Map.of("success", true, "data", list));
    }

    /** Inline DTO cho batch query theo list schedule IDs. */
    public record ScheduleIdsRequest(List<Integer> classScheduleIds) {}

    @Operation(summary = "[APP] Teacher rejects a leave request")
    @PutMapping("/leave-requests/{id}/reject")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<?> rejectLeaveRequest(@PathVariable Integer id,
                                                @RequestParam Integer teacherId,
                                                @RequestParam(required = false) String reason,
                                                @AuthenticationPrincipal User user) {
        teacherId = requireTeacher(user, teacherId);
        var result = attendanceService.rejectLeaveRequest(id, teacherId, reason);
        return ResponseEntity.ok(Map.of("success", true, "data", result));
    }

    private Integer requireTeacher(User user, Integer requestedId) {
        Integer selfId = teacherRepository.findByUserId(user.getId())
                .map(teacher -> teacher.getId())
                .orElseThrow(() -> new ForbiddenException("Only teachers may access teacher attendance."));
        if (requestedId != null && !selfId.equals(requestedId)) {
            throw new ForbiddenException("Teachers may only access their own attendance.");
        }
        return selfId;
    }

    private Integer requireParent(User user, Integer requestedId) {
        Integer selfId = parentRepository.findByUserId(user.getId())
                .map(parent -> parent.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may access leave requests."));
        if (requestedId != null && !selfId.equals(requestedId)) {
            throw new ForbiddenException("Parents may only access their own leave requests.");
        }
        return selfId;
    }

    private void assertTeacherSchedule(User user, Integer scheduleId) {
        Integer teacherId = requireTeacher(user, null);
        var schedule = classScheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Schedule not found."));
        if (!teacherId.equals(schedule.getTeacherId())) {
            throw new ForbiddenException("Teachers may only access their assigned sessions.");
        }
    }

    private void assertTeacherSchedules(User user, List<Integer> scheduleIds) {
        if (scheduleIds == null || scheduleIds.isEmpty()) return;
        Integer teacherId = requireTeacher(user, null);
        var schedules = classScheduleRepository.findAllById(scheduleIds);
        if (schedules.size() != scheduleIds.stream().distinct().count()
                || schedules.stream().anyMatch(schedule -> !teacherId.equals(schedule.getTeacherId()))) {
            throw new ForbiddenException("Teachers may only access their assigned sessions.");
        }
    }
}
