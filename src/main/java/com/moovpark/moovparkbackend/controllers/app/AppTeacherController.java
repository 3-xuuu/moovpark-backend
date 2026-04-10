package com.moovpark.moovparkbackend.controllers.app;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.*;
import com.moovpark.moovparkbackend.models.TeacherRequest;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.TeacherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * AppTeacherController — Mobile app endpoints for Teacher profile & applications.
 * WHY tách từ KidsmoovController: Single Responsibility — mỗi controller 1 domain.
 */
@RestController
@RequestMapping("/api/app/teachers")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "App - Teachers", description = "Teacher profile, applications & invitations (mobile app)")
public class AppTeacherController {

    private final TeacherService teacherService;
    private final UserRepository userRepository;

    // ──────────────────── Profile ────────────────────

    @Operation(summary = "Get teacher profile by username")
    @GetMapping("/by-username/{username}")
    public ResponseEntity<?> getTeacherByUsername(@PathVariable String username) {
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
    @PutMapping("/{id}")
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

    // ──────────────────── Applications & Invitations ────────────────────

    @Operation(summary = "Teacher applies to join a partner")
    @PostMapping("/apply")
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
    @GetMapping("/applications")
    public ResponseEntity<?> getApplications(@RequestParam Integer teacherId) {
        if (teacherId == null || teacherId <= 0) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid TeacherId."));
        }
        var apps = teacherService.getInvitations(teacherId);
        return ResponseEntity.ok(Map.of("success", true, "data", apps));
    }

    @Operation(summary = "Get invitations sent to teacher")
    @GetMapping("/invitations")
    public ResponseEntity<?> getInvitations(@RequestParam Integer teacherId) {
        if (teacherId == null || teacherId <= 0) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid TeacherId."));
        }
        var invitations = teacherService.getInvitations(teacherId);
        return ResponseEntity.ok(Map.of("success", true, "data", invitations));
    }

    @Operation(summary = "Teacher accepts a request")
    @PostMapping("/invitations/accept")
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
    @PostMapping("/invitations/reject")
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

    // ── Inline DTO (sẽ migrate sang KidsmoovRequests nếu cần) ──
    record UpdateTeacherRequest(
            String degree, boolean isActive, String fullName,
            java.time.LocalDate dateOfBirth, String gender,
            String phoneNumber, String address
    ) {}
}
