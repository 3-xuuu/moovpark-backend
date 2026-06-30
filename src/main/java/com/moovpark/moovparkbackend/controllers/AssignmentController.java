package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.*;
import com.moovpark.moovparkbackend.models.User;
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

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [WEB] Danh sách assignment của partner.
     */
    @Operation(summary = "[WEB] List assignments for a partner")
    @GetMapping("/api/assignments")
    public ResponseEntity<List<AssignmentSummary>> getAssignments(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(assignmentService.getAssignments(partnerId));
    }

    /**
     * [WEB] Chi tiết assignment (kèm submissions + attachments).
     */
    @Operation(summary = "[WEB] Get assignment details with submissions and attachments")
    @GetMapping("/api/assignments/{id}")
    public ResponseEntity<AssignmentDetail> getAssignment(@PathVariable Integer id) {
        return ResponseEntity.ok(assignmentService.getAssignment(id));
    }

    /**
     * [WEB] Xoá assignment (cascade cả submissions + attachments).
     */
    // [D] GET (web) cho GV+staff đọc. Xoá: GV (teacher-web) + staff, KHÔNG cho PARENT.
    //     Các endpoint /api/app/assignments/* (nộp/chấm bài) đã chặn TEACHER+PARENT ở MOBILE_APP_ROUTES.
    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "[WEB] Delete an assignment and all related submissions/attachments")
    @DeleteMapping("/api/assignments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssignment(@PathVariable Integer id) {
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
    public ResponseEntity<List<AssignmentSummary>> getAppAssignmentsByClassSchedules(
            @RequestParam List<Integer> classScheduleIds) {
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
    public ResponseEntity<?> submitAppAssignment(
            @RequestParam Integer assignmentId,
            @RequestParam Integer studentId,
            @RequestParam(required = false) Integer parentId,
            @RequestParam(required = false) String textAnswer,
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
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
    public ResponseEntity<List<SubmissionSummary>> getAppSubmissionsByAssignments(
            @RequestBody SubmissionsByAssignmentsRequest request) {
        return ResponseEntity.ok(assignmentService.getSubmissionsByAssignments(request.assignmentIds()));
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
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        try {
            Integer id = assignmentService.createAssignment(assignmentJson, files);
            return ResponseEntity.ok(Map.of("success", true, "assignmentId", id));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(400).body(Map.of("success", false, "message", ex.getMessage()));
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
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        try {
            assignmentService.updateAssignment(id, assignmentJson, files);
            return ResponseEntity.ok(Map.of("success", true, "message", "Assignment updated"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(400).body(Map.of("success", false, "message", ex.getMessage()));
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
    public ResponseEntity<List<AssignmentSummary>> getAppAssignmentsByTeacher(
            @RequestParam Integer teacherId) {
        return ResponseEntity.ok(assignmentService.getAssignmentsByTeacher(teacherId));
    }

    /**
     * [APP - Teacher] Lấy submission theo list ID — dùng cho màn hình chấm bài.
     * <p>WHY POST: body List có thể dài, tránh query-string overflow.</p>
     */
    @Operation(summary = "[APP] Get submissions by submissionIds")
    @PostMapping("/api/app/assignments/submissions/by-ids")
    public ResponseEntity<List<SubmissionSummary>> getAppSubmissionsByIds(
            @RequestBody SubmissionsByIdsRequest request) {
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
        try {
            SubmissionSummary updated = assignmentService.gradeSubmission(
                    id, request.grade(), request.feedback(), authUser != null ? authUser.getId() : null);
            return ResponseEntity.ok(Map.of("success", true, "submission", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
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
}
