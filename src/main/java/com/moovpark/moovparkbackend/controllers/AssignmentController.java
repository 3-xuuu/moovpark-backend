package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.services.AssignmentService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * AssignmentController — Unified controller cho assignment & submission (web + app).
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY không dùng class-level {@code @RequestMapping}: web đã dùng
 * {@code /api/assignments/*} và app cần {@code /api/app/assignments/*}.
 * Dùng method-level absolute path để 1 controller phục vụ cả 2 prefix.</p>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Assignments", description = "Assignment & submission — [APP] mobile, [WEB] web portal")
public class AssignmentController {

    private final AssignmentService assignmentService;
    private final com.moovpark.moovparkbackend.repositories.TeacherRepository teacherRepository;
    private final com.moovpark.moovparkbackend.repositories.ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.AssignmentRepository assignmentRepository;
    private final com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository submissionRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassScheduleRepository scheduleRepository;
    private final com.moovpark.moovparkbackend.repositories.StudentClassRepository studentClassRepository;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    private final com.moovpark.moovparkbackend.services.CallerContextService callerContextService;

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [WEB] Danh sách assignment của partner.
     */
    @Operation(summary = "[WEB] List assignments for a partner")
    @GetMapping("/api/assignments")
    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    public ResponseEntity<List<AssignmentSummary>> getAssignments(
            @RequestParam Integer partnerId, @AuthenticationPrincipal User user) {
        if (user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.TEACHER)) {
            return ResponseEntity.ok(assignmentService.getAssignmentsByTeacher(requireTeacher(user, null)));
        }
        assertPartnerInScope(user, partnerId);
        return ResponseEntity.ok(assignmentService.getAssignments(partnerId));
    }

    /**
     * [WEB] Chi tiết assignment (kèm submissions + attachments).
     */
    @Operation(summary = "[WEB] Get assignment details with submissions and attachments")
    @GetMapping("/api/assignments/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    public ResponseEntity<AssignmentDetail> getAssignment(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        assertAssignmentReadable(user, id);
        return ResponseEntity.ok(assignmentService.getAssignment(id));
    }

    /**
     * [WEB] Xoá assignment (cascade cả submissions + attachments).
     */
    // [D] GET (web) cho GV+staff đọc. Xoá: GV (teacher-web) + staff, KHÔNG cho PARENT.
    //     Các endpoint /api/app/assignments/* (nộp/chấm bài) đã chặn TEACHER+PARENT ở MOBILE_APP_ROUTES.
    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Delete an assignment and all related submissions/attachments")
    @DeleteMapping("/api/assignments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssignment(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        assertAssignmentReadable(user, id);
        assignmentService.deleteAssignment(id);
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Parent] Lấy assignment theo danh sách classScheduleIds.
     * <p>Flow mobile: Parent lấy schedule trong tuần → lọc assignment theo các
     * schedule đó. Thay thế endpoint .NET cũ
     * {@code /api/Kidsmoov/assignments/by-class-schedules}.</p>
     */
    @Operation(summary = "[APP] Get assignments by class schedule IDs (for Parent)")
    @GetMapping("/api/app/assignments/by-class-schedules")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<AssignmentSummary>> getAppAssignmentsByClassSchedules(
            @RequestParam List<Integer> classScheduleIds,
            @AuthenticationPrincipal User user) {
        assertParentSchedules(user, classScheduleIds);
        return ResponseEntity.ok(assignmentService.getAssignmentsByClassSchedules(classScheduleIds));
    }

    /**
     * [APP - Parent] Submit bài tập kèm file (multipart).
     * <p>Thay thế endpoint .NET cũ {@code /api/Kidsmoov/submit/assignment}.
     * Body multipart:</p>
     * <ul>
     *   <li>{@code assignmentId}, {@code studentId}, {@code parentId}, {@code textAnswer}: form field</li>
     *   <li>{@code files}: 0..n file attachments</li>
     * </ul>
     *
     * <p>WHY dùng form field thay vì JSON embedded: client Flutter gửi
     * {@code MultipartFile} chuẩn, không phải Dart-specific JSON-blob. Spring
     * {@code @RequestParam} parse form-encoded part tự nhiên hơn.</p>
     */
    @Operation(summary = "[APP] Submit assignment with optional files (multipart)")
    @PostMapping(value = "/api/app/assignments/submissions", consumes = "multipart/form-data")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> submitAppAssignment(
            @RequestParam Integer assignmentId,
            @RequestParam Integer studentId,
            @RequestParam(required = false) Integer parentId,
            @RequestParam(required = false) String textAnswer,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @AuthenticationPrincipal User user) {
        parentId = requireParentStudent(user, parentId, studentId);
        try {
            SubmissionSummary submission = assignmentService.submitAssignment(
                    assignmentId, studentId, parentId, textAnswer, files);
            // WHY trả full DTO trong "submission": FE hiển thị "đã nộp" ngay
            // (textAnswer, submittedAt, attachments) không cần GET lại.
            // Pattern khớp với /grade endpoint phía dưới.
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Submission created successfully",
                    "submission", submission
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (ResourceNotFoundException | ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Lỗi nghiệp vụ có mã HTTP riêng: để GlobalExceptionHandler trả 403/404/400 thay vì gói thành 500.
            throw ex;
        } catch (Exception ex) {
            log.error("Error submitting assignment: {}", ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Failed to submit assignment"));
        }
    }

    /**
     * [APP - Parent] Lấy submissions theo list assignmentIds.
     * <p>Thay thế endpoint .NET cũ {@code /api/Kidsmoov/submissions/by-assignments}.
     * WHY dùng POST: mobile gửi 1 list ID có thể dài (>10 IDs), dùng GET với
     * query string dễ vượt URL limit (2KB). POST body là an toàn hơn.</p>
     */
    @Operation(summary = "[APP] Get submissions by assignment IDs (for Parent)")
    @PostMapping("/api/app/assignments/submissions/by-assignments")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<SubmissionSummary>> getAppSubmissionsByAssignments(
            @RequestBody SubmissionsByAssignmentsRequest request,
            @AuthenticationPrincipal User user) {
        Integer parentId = requireParent(user);
        var filtered = assignmentService.getSubmissionsByAssignments(request.assignmentIds()).stream()
                .filter(row -> studentRepository.findById(row.studentId())
                        .map(student -> parentId.equals(student.getParentId())).orElse(false))
                .toList();
        return ResponseEntity.ok(filtered);
    }

    /**
     * [APP - Teacher] Tạo assignment mới + upload file attachments.
     *
     * <p>Multipart:</p>
     * <ul>
     *   <li><b>assignmentJson</b>: JSON body chứa classScheduleId, teacherId, title, description, assignedAt, dueAt.</li>
     *   <li><b>files</b>: 0..n file attachments.</li>
     * </ul>
     */
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "[APP] Teacher creates an assignment with optional files")
    @PostMapping(value = "/api/app/assignments",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createAppAssignment(
            @RequestParam("assignmentJson") String assignmentJson,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @AuthenticationPrincipal User user) {
        assertAssignmentJsonOwner(user, assignmentJson);
        try {
            Integer id = assignmentService.createAssignment(assignmentJson, files);
            return ResponseEntity.ok(Map.of("success", true, "assignmentId", id));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(400).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (ResourceNotFoundException | ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Lỗi nghiệp vụ có mã HTTP riêng: để GlobalExceptionHandler trả 403/404/400 thay vì gói thành 500.
            throw ex;
        } catch (Exception ex) {
            log.error("createAssignment error: {}", ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Failed to create"));
        }
    }

    /**
     * [APP - Teacher] Update assignment + manage attachments.
     *
     * <p>{@code assignmentJson} có thể chứa {@code removeAttachmentIds: [1,2,3]}
     * để xoá các attachment cũ. Files mới được thêm.</p>
     */
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "[APP] Teacher updates an assignment")
    @PutMapping(value = "/api/app/assignments/{id}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateAppAssignment(
            @PathVariable Integer id,
            @RequestParam("assignmentJson") String assignmentJson,
            @RequestParam(value = "files", required = false) List<MultipartFile> files,
            @AuthenticationPrincipal User user) {
        assertTeacherAssignment(user, id);
        try {
            assignmentService.updateAssignment(id, assignmentJson, files);
            return ResponseEntity.ok(Map.of("success", true, "message", "Assignment updated"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(400).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (ResourceNotFoundException | ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Lỗi nghiệp vụ có mã HTTP riêng: để GlobalExceptionHandler trả 403/404/400 thay vì gói thành 500.
            throw ex;
        } catch (Exception ex) {
            log.error("updateAssignment error: {}", ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Failed to update"));
        }
    }

    /**
     * [APP - Teacher] Danh sách assignment do 1 giáo viên tạo.
     * <p>Thay thế {@code /api/Kidsmoov/assignments/by-teacher}.</p>
     */
    @Operation(summary = "[APP] Get assignments created by a teacher")
    @GetMapping("/api/app/assignments/by-teacher")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<List<AssignmentSummary>> getAppAssignmentsByTeacher(
            @RequestParam Integer teacherId,
            @AuthenticationPrincipal User user) {
        teacherId = requireTeacher(user, teacherId);
        return ResponseEntity.ok(assignmentService.getAssignmentsByTeacher(teacherId));
    }

    /**
     * [APP - Teacher] Lấy submission theo list ID — dùng cho màn hình chấm bài.
     * <p>WHY POST: body List có thể dài, tránh query-string overflow.</p>
     */
    @Operation(summary = "[APP] Get submissions by submissionIds")
    @PostMapping("/api/app/assignments/submissions/by-ids")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<List<SubmissionSummary>> getAppSubmissionsByIds(
            @RequestBody SubmissionsByIdsRequest request,
            @AuthenticationPrincipal User user) {
        Integer teacherId = requireTeacher(user, null);
        // Nạp trước cả lô (2 câu) — findById trong vòng kiểm dưới đây trúng cache cấp 1 của request
        // thay vì 2 câu mỗi id. Luật kiểm quyền giữ nguyên.
        if (request.submissionIds() != null && !request.submissionIds().isEmpty()) {
            var subs = submissionRepository.findAllById(request.submissionIds());
            assignmentRepository.findAllById(subs.stream().map(s -> s.getAssignmentId()).distinct().toList());
        }
        boolean ownsAll = request.submissionIds() != null && request.submissionIds().stream().allMatch(id ->
                submissionRepository.findById(id)
                        .flatMap(submission -> assignmentRepository.findById(submission.getAssignmentId()))
                        .map(assignment -> teacherId.equals(assignment.getTeacherId())).orElse(false));
        if (!ownsAll) throw new ForbiddenException("Teachers may only view submissions for their assignments.");
        return ResponseEntity.ok(assignmentService.getSubmissionsByIds(request.submissionIds()));
    }

    /**
     * [APP - Teacher] Grade a submission.
     *
     * <p><b>WHY PATCH</b> (chứ không phải PUT): chỉ update 1 sub-resource
     * (grade + audit fields), không thay thế toàn bộ submission record.
     * RFC 5789 — partial update.</p>
     *
     * <p><b>WHY pass grade qua body, không query-string:</b> grade có thể chứa
     * ký tự đặc biệt (vd. "A+", "B-"); body JSON tránh phải URL-encode + log
     * grade trong access log của reverse proxy.</p>
     *
     * <p><b>WHY {@code @AuthenticationPrincipal} cho gradedBy:</b> server-side
     * audit là source of truth — không tin client gửi userId của chính nó
     * (anti-spoofing). JWT đã verify identity ở filter chain.</p>
     */
    // [D] Chấm điểm chỉ GV — siết TEACHER-only (MOBILE_APP_ROUTES vốn cho cả PARENT).
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "[APP] Teacher grades a single submission")
    @PatchMapping("/api/app/assignments/submissions/{id}/grade")
    public ResponseEntity<?> gradeSubmission(
            @PathVariable Integer id,
            @RequestBody GradeSubmissionRequest request,
            @AuthenticationPrincipal User authUser) {
        Integer teacherId = requireTeacher(authUser, null);
        var submission = submissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + id));
        var assignment = assignmentRepository.findById(submission.getAssignmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found."));
        if (!teacherId.equals(assignment.getTeacherId())) {
            throw new ForbiddenException("Teachers may only grade submissions for their assignments.");
        }
        try {
            SubmissionSummary updated = assignmentService.gradeSubmission(
                    id, request.grade(), request.feedback(), authUser != null ? authUser.getId() : null);
            return ResponseEntity.ok(Map.of("success", true, "submission", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (ResourceNotFoundException | ForbiddenException | com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Lỗi nghiệp vụ có mã HTTP riêng: để GlobalExceptionHandler trả 403/404/400 thay vì gói thành 500.
            throw ex;
        } catch (Exception ex) {
            log.error("gradeSubmission error: {}", ex.getMessage(), ex);
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Failed to grade"));
        }
    }

    /**
     * Inline DTO — keep co-located với endpoint vì request đơn giản, không reuse.
     */
    public record SubmissionsByAssignmentsRequest(List<Integer> assignmentIds) {}

    public record SubmissionsByIdsRequest(List<Integer> submissionIds) {}

    /**
     * Body cho PATCH /grade. {@code grade} bắt buộc; null/blank = un-grade
     * (clear grade + gradedAt/gradedBy) — hỗ trợ undo từ UI.
     */
    public record GradeSubmissionRequest(String grade, String feedback) {}

    private Integer requireTeacher(User user, Integer requestedId) {
        Integer selfId = teacherRepository.findByUserId(user.getId()).map(t -> t.getId())
                .orElseThrow(() -> new ForbiddenException("Only teachers may access teacher assignments."));
        if (requestedId != null && !selfId.equals(requestedId)) {
            throw new ForbiddenException("Teachers may only access their own assignments.");
        }
        return selfId;
    }

    private Integer requireParent(User user) {
        return parentRepository.findByUserId(user.getId()).map(p -> p.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may access parent assignments."));
    }

    private Integer requireParentStudent(User user, Integer requestedParentId, Integer studentId) {
        Integer parentId = requireParent(user);
        if (requestedParentId != null && !parentId.equals(requestedParentId)) {
            throw new ForbiddenException("Parent identity does not match the signed-in account.");
        }
        boolean ownsStudent = studentRepository.findById(studentId)
                .map(student -> parentId.equals(student.getParentId())).orElse(false);
        if (!ownsStudent) throw new ForbiddenException("Parents may only submit work for their own children.");
        return parentId;
    }

    private void assertParentSchedules(User user, List<Integer> scheduleIds) {
        Integer parentId = requireParent(user);
        var childIds = studentRepository.findByParentId(parentId).stream().map(student -> student.getId()).toList();
        var classIds = studentClassRepository.findActiveClassIdsByStudentIdIn(childIds);
        var schedules = scheduleRepository.findAllById(scheduleIds);
        if (schedules.size() != scheduleIds.stream().distinct().count()
                || schedules.stream().anyMatch(schedule -> !classIds.contains(schedule.getClassId()))) {
            throw new ForbiddenException("Parents may only view assignments for their children's classes.");
        }
    }

    private void assertTeacherAssignment(User user, Integer assignmentId) {
        Integer teacherId = requireTeacher(user, null);
        var assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found: " + assignmentId));
        if (!teacherId.equals(assignment.getTeacherId())) {
            throw new ForbiddenException("Teachers may only modify their own assignments.");
        }
    }

    private void assertAssignmentReadable(User user, Integer assignmentId) {
        var assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found: " + assignmentId));
        if (user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.TEACHER)) {
            if (!requireTeacher(user, null).equals(assignment.getTeacherId())) {
                throw new ForbiddenException("Teachers may only access their own assignments.");
            }
            return;
        }
        Integer partnerId = scheduleRepository.findById(assignment.getClassScheduleId())
                .map(schedule -> schedule.getPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
        assertPartnerInScope(user, partnerId);
    }

    private void assertPartnerInScope(User user, Integer partnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Assignment is outside your tenant scope.");
        }
    }

    private void assertAssignmentJsonOwner(User user, String assignmentJson) {
        try {
            var json = objectMapper.readTree(assignmentJson);
            Integer teacherId = requireTeacher(user, json.path("teacherId").asInt());
            var schedule = scheduleRepository.findById(json.path("classScheduleId").asInt())
                    .orElseThrow(() -> new ResourceNotFoundException("Schedule not found."));
            if (!teacherId.equals(schedule.getTeacherId())) {
                throw new ForbiddenException("Teachers may only create assignments for their assigned sessions.");
            }
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalArgumentException("Invalid assignmentJson.");
        }
    }
}
