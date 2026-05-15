package com.moovpark.moovparkbackend.controllers;

import java.util.HashMap;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.*;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TeacherRequest;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.ParentService;
import com.moovpark.moovparkbackend.services.TeacherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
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
    private final ParentService parentService;

    // ──────────────────── Profile ────────────────────

    @Operation(summary = "Get teacher profile by username")
    @GetMapping("/by-username/{username}")
    public ResponseEntity<?> getTeacherByUsername(@PathVariable String username) {
        return userRepository.findByUsername(username)
                .flatMap(user -> teacherService.findWithCertificatesByUserId(user.getId()))
                .map(teacher -> ResponseEntity.ok(toTeacherDto(teacher)))
                .orElse(ResponseEntity.status(404).body(
                        Map.of("success", false, "error", "Teacher not found")));
    }

    /**
     * [APP - Parent] Lấy danh sách giáo viên đang dạy các con của Parent trong khoảng ngày.
     *
     * <p>WHY endpoint nằm ở AppTeacherController (audience-based URL
     * {@code /api/app/teachers/*}): mobile gọi theo góc nhìn "teachers của tôi",
     * tức resource chính là Teacher — Parent chỉ là filter criteria. Đặt ở đây
     * giữ nhất quán với /api/app/teachers/by-username, /api/app/teachers/applications.</p>
     *
     * <p>Thay thế endpoint .NET cũ {@code /api/Kidsmoov/teachers/for-parent}
     * mà mobile đang gọi sai.</p>
     */
    @Operation(summary = "[APP] Get distinct teachers teaching a parent's children in a date range")
    @GetMapping("/for-parent")
    public ResponseEntity<?> getTeachersForParent(
            @RequestParam Integer parentId,
            @RequestParam Integer partnerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        try {
            var result = teacherService.findTeachersForParent(parentId, partnerId, fromDate, toDate)
                    .stream()
                    .map(t -> {
                        Map<String, Object> tm = new HashMap<>();
                        tm.put("id", t.getId() != null ? t.getId() : 0);
                        tm.put("userId", t.getUserId() != null ? t.getUserId() : 0);
                        tm.put("fullName", t.getFullName() != null ? t.getFullName() : "");
                        tm.put("partnerId", t.getRootTenantId() != null ? t.getRootTenantId() : 0);
                        tm.put("degree", t.getDegree() != null ? t.getDegree() : "");
                        tm.put("isActive", t.isActive());
                        tm.put("gender", t.getGender() != null ? t.getGender() : "");
                        tm.put("phoneNumber", t.getPhoneNumber() != null ? t.getPhoneNumber() : "");
                        tm.put("email", t.getEmail() != null ? t.getEmail() : "");
                        tm.put("avatar", t.getAvatar() != null ? t.getAvatar() : "");
                        tm.put("address", t.getAddress() != null ? t.getAddress() : "");
                        return tm;
                    })
                    .toList();

            return ResponseEntity.ok(result);
        } catch (Exception ex) {
            log.error("getTeachersForParent error - parentId: {}, partnerId: {}, from: {}, to: {}. Error: {}",
                    parentId, partnerId, fromDate, toDate, ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "error", "Internal Server Error: " + ex.getMessage()));
        }
    }

    /**
     * [APP - Teacher] Update profile + avatar + certificates trong 1 multipart call.
     *
     * <p>Multipart parts:</p>
     * <ul>
     *   <li><b>teacherJson</b> (String): JSON of teacher basic fields + certificates array.
     *       Cert có {@code id=0} = cert mới, id &gt; 0 = giữ lại (update metadata).</li>
     *   <li><b>file_avatar</b> (file, optional): avatar mới.</li>
     *   <li><b>file_cert_new_0</b>, <b>file_cert_new_1</b>, ... (files, optional): files tương ứng
     *       với các cert có {@code id=0} trong teacherJson theo thứ tự.</li>
     * </ul>
     *
     * <p>WHY dùng {@link MultipartHttpServletRequest} để lấy field theo prefix:
     * mobile gửi dạng {@code file_cert_new_{index}} cho mỗi cert mới. Spring không
     * có cách bind động list file theo prefix trực tiếp qua {@code @RequestPart}.</p>
     */
    @Operation(summary = "[APP] Update teacher profile with avatar and certificates (multipart)")
    @PutMapping(value = "/{id}/with-certificates",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateTeacherWithCertificates(
            @PathVariable Integer id,
            @RequestParam("teacherJson") String teacherJson,
            @RequestParam(value = "file_avatar", required = false) MultipartFile avatar,
            org.springframework.web.multipart.MultipartHttpServletRequest request) {
        try {
            // WHY iterate prefix "file_cert_new_": mobile index 0,1,2,... gửi theo thứ tự
            //   cert mới trong teacherJson. Duy trì thứ tự = thu thập theo sorted key.
            List<MultipartFile> certFiles = request.getFileMap().entrySet().stream()
                    .filter(e -> e.getKey().startsWith("file_cert_new_"))
                    .sorted(java.util.Map.Entry.comparingByKey())
                    .map(java.util.Map.Entry::getValue)
                    .toList();

            var updated = teacherService.updateWithCertificates(id, teacherJson, avatar, certFiles);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Teacher updated successfully",
                    "teacher", toTeacherDto(updated)
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(400).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
            log.error("updateTeacherWithCertificates error: {}", ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Failed to update teacher"));
        }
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
                    "teacher", toTeacherDto(teacher)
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
        var apps = teacherService.getApplications(teacherId).stream()
                .map(this::toRequestDto)
                .toList();
        return ResponseEntity.ok(Map.of("success", true, "data", apps));
    }

    @Operation(summary = "Get invitations sent to teacher")
    @GetMapping("/invitations")
    public ResponseEntity<?> getInvitations(@RequestParam Integer teacherId) {
        if (teacherId == null || teacherId <= 0) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid TeacherId."));
        }
        var invitations = teacherService.getInvitations(teacherId).stream()
                .map(this::toRequestDto)
                .toList();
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

    /**
     * [APP - Teacher] Lấy Parent của list studentIds (cùng partner).
     * <p>WHY POST: list ID có thể dài → body JSON an toàn hơn query-string.</p>
     */
    @Operation(summary = "[APP] Get parents of students (for Teacher)")
    @PostMapping("/parents-of-students")
    public ResponseEntity<?> getParentsOfStudents(@RequestBody ParentsOfStudentsRequest request) {
        var list = parentService.findParentsByStudentIds(request.studentIds(), request.partnerId());
        return ResponseEntity.ok(list);
    }

    private Map<String, Object> toTeacherDto(com.moovpark.moovparkbackend.models.Teacher teacher) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", teacher.getId());
        dto.put("userId", teacher.getUserId());
        dto.put("fullName", teacher.getFullName() != null ? teacher.getFullName() : "");
        // WHY giu key "partnerId" cho mobile app (BREAKING-CHANGE-MOBILE neu doi)?
        //   -> Mobile contract da deploy. Sau V20260514, value chinh la rootTenantId
        //      (id Complex/Center cha) — mobile chi can biet "tenant" cua teacher,
        //      khong phan biet root vs leaf. Doi tu khoa o BE-side mobile release sau.
        dto.put("partnerId", teacher.getRootTenantId());
        dto.put("degree",   teacher.getDegree() != null ? teacher.getDegree() : "");
        dto.put("isActive", teacher.isActive());
        dto.put("gender",   teacher.getGender() != null ? teacher.getGender() : "");
        dto.put("phoneNumber", teacher.getPhoneNumber() != null ? teacher.getPhoneNumber() : "");
        dto.put("address",  teacher.getAddress() != null ? teacher.getAddress() : "");
        dto.put("avatar",   teacher.getAvatar() != null ? teacher.getAvatar() : "");
        dto.put("email",    teacher.getEmail() != null ? teacher.getEmail() : "");
        dto.put("dateOfBirth", teacher.getDateOfBirth() != null ? teacher.getDateOfBirth().toString() : "");

        List<Map<String, Object>> certsList = teacher.getCertificates() != null
                ? teacher.getCertificates().stream().map(c -> {
            Map<String, Object> cm = new HashMap<>();
            cm.put("id", c.getId());
            cm.put("title", c.getTitle() != null ? c.getTitle() : "");
            cm.put("fileUrl", c.getFileUrl() != null ? c.getFileUrl() : "");
            cm.put("expiryDate", c.getExpiryDate() != null ? c.getExpiryDate().toString() : "");
            return cm;
        }).toList()
                : List.of();

        dto.put("certificates", certsList);
        return dto;
    }

    private Map<String, Object> toRequestDto(TeacherRequest req) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", req.getId());
        m.put("teacherId", req.getTeacherId());
        m.put("partnerId", req.getPartnerId());
        m.put("requestType", req.getRequestType().name());
        m.put("status", req.getStatus());
        m.put("message", req.getMessage() != null ? req.getMessage() : "");
        m.put("appliedAt", req.getSentAt() != null ? req.getSentAt().toString() : "");
        m.put("reviewAt", req.getRespondedAt() != null ? req.getRespondedAt().toString() : "");

        if (req.getPartner() != null) {
            Partner p = req.getPartner();
            m.put("partnerName", p.getName() != null ? p.getName() : "");
            m.put("partnerAvatar", p.getAvatarUrl() != null ? p.getAvatarUrl() : "");
            m.put("address", p.getAddress() != null ? p.getAddress() : "");

            // WHY: Nếu là Zone của COMPLEX hoặc con của CENTER -> centerName là tên cha.
            if (p.getParent() != null) {
                m.put("centerName", p.getParent().getName());
            } else {
                m.put("centerName", p.getName());
            }
        } else {
            m.put("partnerName", "Unknown Partner");
            m.put("partnerAvatar", "");
            m.put("centerName", "Unknown Center");
            m.put("location", "");
        }

        return m;
    }

    public record ParentsOfStudentsRequest(List<Integer> studentIds, Integer partnerId) {}

    // ── Inline DTO (sẽ migrate sang KidsmoovRequests nếu cần) ──
    record UpdateTeacherRequest(
            String degree, boolean isActive, String fullName,
            java.time.LocalDate dateOfBirth, String gender,
            String phoneNumber, String address
    ) {}
}
