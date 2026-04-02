package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.*;
import com.moovpark.moovparkbackend.models.TeacherRequest;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/kidsmoov")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Kidsmoov", description = "Teacher & Parent mobile app endpoints")
public class KidsmoovController {

    private final PartnerService partnerService;
    private final TeacherService teacherService;
    private final ScheduleService scheduleService;
    private final AttendanceService attendanceService;
    private final RegistrationService registrationService;
    private final UserRepository userRepository;

    // ──────────────────── Partners ────────────────────

    @Operation(summary = "Get active non-trial partners")
    @GetMapping("/partners")
    public ResponseEntity<?> getActivePartners() {
        var partners = partnerService.findActiveNonTrialPartners();
        var result = partners.stream().map(p -> Map.<String, Object>of(
                "id", p.getId(),
                "name", p.getName() != null ? p.getName() : "",
                "address", p.getAddress() != null ? p.getAddress() : "",
                "phone", p.getPhone() != null ? p.getPhone() : "",
                "email", p.getEmail() != null ? p.getEmail() : "",
                "avatarUrl", p.getAvatarUrl() != null ? p.getAvatarUrl() : "",
                "introduction", p.getIntroduction() != null ? p.getIntroduction() : ""
        )).toList();
        return ResponseEntity.ok(result);
    }

    // ──────────────────── Teacher ────────────────────

    @Operation(summary = "Get teacher profile by username")
    @GetMapping("/teacher/{username}")
    public ResponseEntity<?> getTeacherByUsername(@PathVariable String username) {
        // WHY: Chuyển đổi username -> Integer userId để đồng bộ với DDD service layer.
        return userRepository.findByUsername(username)
                .flatMap(user -> teacherService.findWithCertificatesByUserId(user.getId()))
                .map(teacher -> {
                    var certs = teacher.getCertificates() != null
                            ? teacher.getCertificates().stream().map(c -> Map.<String, Object>of(
                                    "id", c.getId(),
                                    "title", c.getTitle() != null ? c.getTitle() : "",
                                    "fileUrl", c.getFileUrl() != null ? c.getFileUrl() : "",
                                    "expiryDate", c.getExpiryDate() != null ? c.getExpiryDate() : ""
                              )).toList()
                            : List.of();

                    Map<String, Object> dto = Map.ofEntries(
                            Map.entry("id", teacher.getId()),
                            Map.entry("userId", teacher.getUserId()),
                            Map.entry("fullName", teacher.getFullName() != null ? teacher.getFullName() : ""),
                            Map.entry("partnerId", teacher.getPartnerId() != null ? teacher.getPartnerId() : 0),
                            Map.entry("degree",   teacher.getDegree() != null ? teacher.getDegree() : ""),
                            Map.entry("isActive", teacher.isActive()),
                            Map.entry("gender",   teacher.getGender() != null ? teacher.getGender() : ""),
                            Map.entry("phoneNumber", teacher.getPhoneNumber() != null ? teacher.getPhoneNumber() : ""),
                            Map.entry("address",  teacher.getAddress() != null ? teacher.getAddress() : ""),
                            Map.entry("avatar",   teacher.getAvatar() != null ? teacher.getAvatar() : ""),
                            Map.entry("email",    teacher.getEmail() != null ? teacher.getEmail() : ""),
                            Map.entry("dateOfBirth", teacher.getDateOfBirth() != null ? teacher.getDateOfBirth() : ""),
                            Map.entry("certificates", certs)
                    );
                    return ResponseEntity.ok(dto);
                })
                .orElse(ResponseEntity.status(404).body(
                        Map.of("success", false, "error", "Teacher not found")));
    }

    @Operation(summary = "Update teacher basic information")
    @PutMapping("/teacher/{id}")
    public ResponseEntity<?> updateTeacher(@PathVariable Integer id,
                                           @RequestBody UpdateTeacherRequest request) {
        try {
            var teacher = teacherService.updateBasicInfo(
                    id, request.degree(), request.isActive(),
                    request.fullName(), request.dateOfBirth(),
                    request.gender(), request.phoneNumber(), request.address());

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Teacher updated successfully",
                    "teacher", Map.of(
                            "id", teacher.getId(),
                            "fullName", teacher.getFullName(),
                            "degree", teacher.getDegree() != null ? teacher.getDegree() : "",
                            "isActive", teacher.isActive()
                    )
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "error", ex.getMessage()));
        }
    }

    // ──────────────────── Teacher Applications / Requests ────────────────────

    @Operation(summary = "Teacher applies to join a partner")
    @PostMapping("/teacher/apply")
    public ResponseEntity<?> teacherApply(@Valid @RequestBody TeacherApplyRequest request) {
        try {
            TeacherRequest result = teacherService.applyToPartner(
                    request.teacherId(), request.partnerId());
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Application submitted successfully.",
                    "applicationId", result.getId()
            ));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Get teacher's partner applications")
    @GetMapping("/teacher/applications")
    public ResponseEntity<?> getApplications(@RequestParam Integer teacherId) {
        if (teacherId == null || teacherId <= 0) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid TeacherId."));
        }
        var apps = teacherService.getInvitations(teacherId);
        return ResponseEntity.ok(Map.of("success", true, "data", apps));
    }

    @Operation(summary = "Get invitations sent to teacher")
    @GetMapping("/teacher/invitations")
    public ResponseEntity<?> getInvitations(@RequestParam Integer teacherId) {
        if (teacherId == null || teacherId <= 0) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid TeacherId."));
        }
        var invitations = teacherService.getInvitations(teacherId);
        return ResponseEntity.ok(Map.of("success", true, "data", invitations));
    }

    @Operation(summary = "Teacher accepts a request")
    @PostMapping("/teacher/invitations/accept")
    public ResponseEntity<?> acceptInvitation(@Valid @RequestBody TeacherRequestAction request) {
        try {
            teacherService.acceptInvitation(request.id(), request.teacherId(), request.partnerId());
            return ResponseEntity.ok(Map.of("success", true, "message", "Request accepted successfully."));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Teacher rejects a request")
    @PostMapping("/teacher/invitations/reject")
    public ResponseEntity<?> rejectInvitation(@Valid @RequestBody TeacherRequestAction request) {
        try {
            teacherService.rejectInvitation(request.id(), request.teacherId(), request.partnerId());
            return ResponseEntity.ok(Map.of("success", true, "message", "Request rejected successfully."));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── Schedules ────────────────────

    @Operation(summary = "Get schedules for teacher in current week")
    @GetMapping("/schedules")
    public ResponseEntity<?> getSchedules(@RequestParam Integer teacherId,
                                          @RequestParam Integer partnerId) {
        LocalDate today = LocalDate.now();
        LocalDate startOfWeek = today.minusDays(today.getDayOfWeek().getValue() % 7);
        LocalDate endOfWeek = startOfWeek.plusDays(6);

        var schedules = scheduleService.getSchedulesByTeacherAndWeek(teacherId, partnerId, startOfWeek, endOfWeek);
        return ResponseEntity.ok(schedules);
    }

    @Operation(summary = "Get classes for teacher-partner in current week")
    @GetMapping("/classes")
    public ResponseEntity<?> getClasses(@RequestParam Integer teacherId,
                                        @RequestParam Integer partnerId) {
        LocalDate today = LocalDate.now();
        LocalDate startOfWeek = today.minusDays(today.getDayOfWeek().getValue() % 7);
        LocalDate endOfWeek = startOfWeek.plusDays(6);

        var classes = scheduleService.getClassesForTeacher(teacherId, partnerId, startOfWeek, endOfWeek);
        return ResponseEntity.ok(classes);
    }

    @Operation(summary = "Get students in specified classes")
    @GetMapping("/students")
    public ResponseEntity<?> getStudents(@RequestParam List<Integer> classIds,
                                         @RequestParam Integer partnerId) {
        var students = scheduleService.getStudentsByClassIds(classIds, partnerId);
        return ResponseEntity.ok(students);
    }

    // ──────────────────── Attendance ────────────────────

    @Operation(summary = "Teacher submits attendance for a student")
    @PostMapping("/attendance")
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
    @GetMapping("/attendance/{scheduleId}")
    public ResponseEntity<?> getAttendance(@PathVariable Integer scheduleId) {
        var attendanceList = attendanceService.getBySchedule(scheduleId);
        return ResponseEntity.ok(attendanceList);
    }

    @Operation(summary = "Teacher checks in for a class session")
    @PostMapping("/teacher/checkin")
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
    @PostMapping("/leave-request")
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
    @PutMapping("/leave-request/{id}/approve")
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
    @PutMapping("/leave-request/{id}/reject")
    public ResponseEntity<?> rejectLeaveRequest(@PathVariable Integer id,
                                                 @RequestParam Integer teacherId) {
        try {
            var result = attendanceService.rejectLeaveRequest(id, teacherId);
            return ResponseEntity.ok(Map.of("success", true, "data", result));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── Registrations ────────────────────

    @Operation(summary = "Parent registers student for a class")
    @PostMapping("/registrations")
    public ResponseEntity<?> registerClass(@Valid @RequestBody ClassRegistrationRequest request) {
        try {
            var registration = registrationService.registerClass(
                    request.studentId(), request.classId(), request.parentId());
            return ResponseEntity.ok(Map.of("success", true, "data", registration));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    record UpdateTeacherRequest(
            String degree, boolean isActive, String fullName,
            java.time.LocalDate dateOfBirth, String gender,
            String phoneNumber, String address
    ) {}
}
