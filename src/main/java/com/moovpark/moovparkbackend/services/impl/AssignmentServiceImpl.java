package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AssignmentRepository;
import com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.AssignmentService;
import com.moovpark.moovparkbackend.services.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AssignmentServiceImpl implements AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final AttachmentRepository attachmentRepository;
    private final StudentClassRepository studentClassRepository;
    private final FileService fileService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentSummary> getAssignments(Integer partnerId) {
        return assignmentRepository.findWithDetailsByPartnerId(partnerId).stream()
                .map(this::toAssignmentSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentDetail getAssignment(Integer id) {
        Assignment assignment = assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found for ID: " + id));

        // Polymorphic attachments for assignment
        List<AssignmentAttachmentInfo> assignmentAttachments = attachmentRepository
                .findByAttachableTypeAndAttachableId(AttachableType.ASSIGNMENT, id).stream()
                .map(this::toAssignmentAttachmentInfo)
                .toList();

        // Submissions with their attachments
        List<SubmissionSummary> submissions = submissionRepository
                .findWithDetailsByAssignmentId(id).stream()
                .map(this::toSubmissionSummary).toList();

        ClassSchedule cs = assignment.getClassSchedule();
        String className = cs != null && cs.getClassEntity() != null
                ? cs.getClassEntity().getClassName() : null;

        // WHY tinh missingStudents o day, khong derive sau:
        //   Roster va submissions song chung 1 transaction read-only → snapshot
        //   nhat quan (khong race voi 1 submission insert giua 2 query).
        //   Day cung la cho duy nhat co full ClassEntity reference.
        List<MissingStudentInfo> missingStudents = computeMissingStudents(cs, submissions);

        return new AssignmentDetail(
                assignment.getId(), assignment.getTitle(), assignment.getDescription(),
                assignment.getClassScheduleId(), assignment.getTeacherId(),
                assignment.getTeacher() != null ? assignment.getTeacher().getFullName() : null,
                className,
                assignment.getAssignedAt(), assignment.getDueAt(),
                assignmentAttachments, submissions,
                missingStudents,
                assignment.getCreatedAt(), assignment.getUpdatedAt()
        );
    }

    /**
     * Tinh roster - submissions = HS chua nop.
     *
     * <p><b>WHY filter isWithdrawn = false:</b> HS da nghi lop khong nen xuat
     * hien trong "chua nop" — neu de teacher chase, gay confusion. Khop voi
     * logic {@code countActiveByClassId} dung cho totalStudents.</p>
     *
     * <p><b>WHY dung Set&lt;Integer&gt; cho submittedIds:</b> contains() O(1)
     * thay vi O(n) khi loop roster. Voi lop 30 HS thi khac biet nho, nhung
     * pattern dung Set la chuan cho "subtract by membership".</p>
     */
    private List<MissingStudentInfo> computeMissingStudents(
            ClassSchedule cs, List<SubmissionSummary> submissions) {
        if (cs == null || cs.getClassEntity() == null) {
            return Collections.emptyList();
        }
        Integer classId = cs.getClassEntity().getId();
        Set<Integer> submittedIds = submissions.stream()
                .map(SubmissionSummary::studentId)
                .collect(Collectors.toSet());
        return studentClassRepository.findByClassIdWithStudent(classId).stream()
                .filter(sc -> !sc.isWithdrawn())
                .filter(sc -> sc.getStudent() != null)
                .filter(sc -> !submittedIds.contains(sc.getStudent().getId()))
                .map(sc -> new MissingStudentInfo(
                        sc.getStudent().getId(),
                        sc.getStudent().getFullName()))
                .toList();
    }

    @Override
    @Transactional
    public void deleteAssignment(Integer id) {
        Assignment assignment = assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found for ID: " + id));

        // WHY: Clean up all polymorphic attachments + physical files for assignment and its submissions
        cleanupAttachments(AttachableType.ASSIGNMENT, id);
        submissionRepository.findByAssignmentId(id).forEach(s ->
                cleanupAttachments(AttachableType.SUBMISSION, s.getId()));

        assignmentRepository.delete(assignment);
    }

    private void cleanupAttachments(AttachableType type, Integer entityId) {
        attachmentRepository.findByAttachableTypeAndAttachableId(type, entityId)
                .forEach(a -> fileService.deleteFile(a.getFileUrl()));
        attachmentRepository.deleteByAttachableTypeAndAttachableId(type, entityId);
    }

    private AssignmentAttachmentInfo toAssignmentAttachmentInfo(Attachment a) {
        return new AssignmentAttachmentInfo(a.getId(), a.getAttachableId(), a.getFileUrl(), a.getFileType(), a.getDescription());
    }

    private SubmissionAttachmentInfo toSubmissionAttachmentInfo(Attachment a) {
        return new SubmissionAttachmentInfo(a.getId(), a.getAttachableId(), a.getFileUrl(), a.getFileType(), a.getDescription());
    }

    private AssignmentSummary toAssignmentSummary(Assignment a) {
        // WHY load list rồi count(filter) thay vì 2 query riêng:
        // findByAssignmentId đã trả về toàn bộ submissions cho assignment này;
        // tính cả subCount và lateCount trên cùng collection => 0 query thêm
        // so với version cũ chỉ count tổng. Nếu chuyển sang COUNT() native thì
        // cần 2 query (tổng + late) — đắt hơn cho assignment có 0–30 submissions.
        var submissions = submissionRepository.findByAssignmentId(a.getId());
        int subCount = submissions.size();
        int lateCount = (int) submissions.stream().filter(AssignmentSubmission::isLate).count();
        ClassSchedule cs = a.getClassSchedule();
        String className = cs != null && cs.getClassEntity() != null
                ? cs.getClassEntity().getClassName() : null;

        // WHY count theo classId của ClassSchedule (KHÔNG theo classScheduleId):
        // students enroll vào CLASS (1 cấp trên schedule). 1 class có nhiều
        // schedule sessions, tất cả schedule đó đều chia sẻ cùng roster.
        int totalStudents = 0;
        if (cs != null && cs.getClassEntity() != null) {
            totalStudents = studentClassRepository.countActiveByClassId(cs.getClassEntity().getId());
        }

        List<AssignmentAttachmentInfo> attachments = attachmentRepository
                .findByAttachableTypeAndAttachableId(AttachableType.ASSIGNMENT, a.getId()).stream()
                .map(this::toAssignmentAttachmentInfo)
                .toList();

        return new AssignmentSummary(
                a.getId(), a.getTitle(), a.getDescription(),
                a.getClassScheduleId(), a.getTeacherId(),
                a.getTeacher() != null ? a.getTeacher().getFullName() : null,
                className,
                a.getAssignedAt(), a.getDueAt(),
                subCount, lateCount, totalStudents, deriveAssignmentStatus(a),
                attachments, a.getCreatedAt()
        );
    }

    /**
     * Derive trạng thái assignment từ {@code assignedAt} + {@code dueAt}.
     *
     * <p><b>Rules:</b>
     * <ul>
     *   <li>{@code assignedAt > now}  → {@code draft} (scheduled, chưa public).</li>
     *   <li>{@code dueAt != null && dueAt < now} → {@code done} (đã hết hạn).</li>
     *   <li>else → {@code active}.</li>
     * </ul>
     *
     * <p><b>WHY chuỗi viết thường:</b> match FE TypeScript union
     * {@code 'active' | 'done' | 'draft'} — tránh client phải normalize case.</p>
     */
    private static String deriveAssignmentStatus(Assignment a) {
        LocalDateTime now = LocalDateTime.now();
        if (a.getAssignedAt() != null && a.getAssignedAt().isAfter(now)) return "draft";
        if (a.getDueAt() != null && a.getDueAt().isBefore(now)) return "done";
        return "active";
    }

    private SubmissionSummary toSubmissionSummary(AssignmentSubmission s) {
        List<SubmissionAttachmentInfo> subAttachments = attachmentRepository
                .findByAttachableTypeAndAttachableId(AttachableType.SUBMISSION, s.getId()).stream()
                .map(this::toSubmissionAttachmentInfo)
                .toList();

        // Status derived tu grade: persist chi grade + isLate, status chi la view.
        String status = s.getGrade() != null && !s.getGrade().isBlank() ? "graded" : "pending";

        return new SubmissionSummary(
                s.getId(),
                s.getAssignmentId(),
                s.getStudentId(),
                s.getStudent() != null ? s.getStudent().getFullName() : null,
                s.getParent() != null ? s.getParent().getFullName() : null,
                s.getTextAnswer(),
                s.getSubmittedAt(),
                s.getGrade(),
                s.getFeedback(),
                s.isLate(),
                s.getGradedAt(),
                status,
                subAttachments
        );
    }

    // ══════════════════════════════════════════════════════════════
    //                       [APP] Mobile Parent
    // ══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentSummary> getAssignmentsByClassSchedules(List<Integer> classScheduleIds) {
        // WHY guard empty: JPA IN () với list rỗng có thể gây syntax error
        //      trên 1 số driver (SQL Server). Return sớm để an toàn.
        if (classScheduleIds == null || classScheduleIds.isEmpty()) {
            return Collections.emptyList();
        }

        return assignmentRepository.findWithDetailsByClassScheduleIdIn(classScheduleIds).stream()
                .map(this::toAssignmentSummary).toList();
    }

    @Override
    @Transactional
    public SubmissionSummary submitAssignment(Integer assignmentId, Integer studentId, Integer parentId,
                                              String textAnswer, List<MultipartFile> files) {
        // WHY validate assignment exists: tránh tạo submission mồ côi (dangling FK
        //      integrity thường được DB enforce nhưng message sẽ khó hiểu cho FE).
        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found: " + assignmentId));
        ClassSchedule schedule = assignment.getClassSchedule();
        if (schedule == null) {
            throw new ResourceNotFoundException("Assignment schedule not found.");
        }
        var enrollment = studentClassRepository.findByStudentIdAndClassId(studentId, schedule.getClassId());
        if (enrollment.isEmpty() || enrollment.get().isWithdrawn()) {
            throw new ForbiddenException("Student is not actively enrolled in this assignment's class.");
        }

        LocalDateTime now = LocalDateTime.now();
        // Persist late flag tai luc submit — so sanh voi assignment.dueAt.
        // Read-time derive can JOIN moi tinh duoc -> N+1 voi list submissions.
        boolean isLate = assignment.getDueAt() != null && now.isAfter(assignment.getDueAt());

        AssignmentSubmission submission = AssignmentSubmission.builder()
                .assignmentId(assignmentId)
                .studentId(studentId)
                .parentId(parentId)
                .textAnswer(textAnswer)
                .submittedAt(now)
                .isLate(isLate)
                .build();

        AssignmentSubmission saved = submissionRepository.save(submission);

        // WHY lưu file SAU khi persist submission: cần submissionId làm
        //      attachableId. Nếu rollback vì file system fail, Hibernate sẽ
        //      @Transactional revert record submission đồng thời.
        if (files != null && !files.isEmpty()) {
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) continue;

                String fileUrl = fileService.saveFile(file, "submissions");
                Attachment attachment = Attachment.builder()
                        .attachableType(AttachableType.SUBMISSION)
                        .attachableId(saved.getId())
                        .fileUrl(fileUrl)
                        .fileType(file.getContentType())
                        .description(file.getOriginalFilename())
                        .build();
                attachmentRepository.save(attachment);
            }
        }

        // Re-hydrate quan hệ (student/parent) để DTO shape khớp với list endpoint.
        // WHY KHÔNG dùng `saved` trực tiếp: builder không nạp Student/Parent
        // associations, mapper sẽ thấy null. Query lại với fetch-join là cách
        // an toàn nhất, vẫn 1 round-trip duy nhất (đã có sẵn finder).
        AssignmentSubmission fresh = submissionRepository
                .findWithDetailsByIdIn(List.of(saved.getId()))
                .stream().findFirst().orElse(saved);
        return toSubmissionSummary(fresh);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionSummary> getSubmissionsByAssignments(List<Integer> assignmentIds) {
        if (assignmentIds == null || assignmentIds.isEmpty()) {
            return Collections.emptyList();
        }

        return submissionRepository.findWithDetailsByAssignmentIdIn(assignmentIds).stream()
                .map(this::toSubmissionSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentSummary> getAssignmentsByTeacher(Integer teacherId) {
        return assignmentRepository.findWithDetailsByTeacherId(teacherId).stream()
                .map(this::toAssignmentSummary).toList();
    }

    @Override
    @Transactional
    public SubmissionSummary gradeSubmission(Integer submissionId, String grade, String feedback, Integer teacherUserId) {
        AssignmentSubmission s = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found: " + submissionId));

        // Normalise: empty/whitespace grade -> null (un-grade flow).
        // WHY: FE gui "" khi clear, BE persist null cho phep status derive
        // chinh xac (grade IS NULL -> "pending").
        String normalized = (grade == null || grade.isBlank()) ? null : grade.trim();
        s.setGrade(normalized);
        // Nhan xet: blank -> null. Doc lap voi grade (GV co the chi nhan xet).
        s.setFeedback((feedback == null || feedback.isBlank()) ? null : feedback.trim());

        if (normalized != null) {
            // Cham moi/cham lai: stamp time + actor.
            s.setGradedAt(LocalDateTime.now());
            s.setGradedBy(teacherUserId);
        } else {
            // Un-grade: clear audit fields de status derive ve "pending" sach.
            s.setGradedAt(null);
            s.setGradedBy(null);
        }

        submissionRepository.save(s);
        // Re-fetch with relationships hydrated (student, parent, attachments)
        // so the returned DTO matches list-endpoint shape.
        AssignmentSubmission fresh = submissionRepository.findWithDetailsByIdIn(List.of(submissionId))
                .stream().findFirst().orElse(s);
        return toSubmissionSummary(fresh);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionSummary> getSubmissionsByIds(List<Integer> submissionIds) {
        if (submissionIds == null || submissionIds.isEmpty()) {
            return Collections.emptyList();
        }
        return submissionRepository.findWithDetailsByIdIn(submissionIds).stream()
                .map(this::toSubmissionSummary).toList();
    }

    @Override
    @Transactional
    public Integer createAssignment(String assignmentJson, List<MultipartFile> files) {
        JsonNode root = parseJson(assignmentJson);

        Assignment a = Assignment.builder()
                .classScheduleId(root.path("classScheduleId").asInt())
                .teacherId(root.path("teacherId").asInt())
                .title(root.path("title").asText())
                .description(root.path("description").asText(null))
                .assignedAt(parseDateTime(root, "assignedAt", LocalDateTime.now()))
                .dueAt(parseDateTime(root, "dueAt", null))
                .build();

        Assignment saved = assignmentRepository.save(a);
        saveAttachments(saved.getId(), files);
        return saved.getId();
    }

    @Override
    @Transactional
    public void updateAssignment(Integer id, String assignmentJson, List<MultipartFile> files) {
        Assignment a = assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found: " + id));

        JsonNode root = parseJson(assignmentJson);

        if (root.hasNonNull("title"))       a.setTitle(root.get("title").asText());
        if (root.hasNonNull("description")) a.setDescription(root.get("description").asText());
        if (root.hasNonNull("assignedAt"))  a.setAssignedAt(parseDateTime(root, "assignedAt", a.getAssignedAt()));
        if (root.has("dueAt"))              a.setDueAt(parseDateTime(root, "dueAt", null));

        // Remove attachments theo list ID (anti-tamper: chỉ xoá attachment thuộc assignment này).
        JsonNode removeIds = root.get("removeAttachmentIds");
        if (removeIds != null && removeIds.isArray()) {
            for (JsonNode idNode : removeIds) {
                int attId = idNode.asInt();
                attachmentRepository.findById(attId).ifPresent(att -> {
                    if (att.getAttachableType() == AttachableType.ASSIGNMENT
                            && att.getAttachableId() == id) {
                        try { fileService.deleteFile(att.getFileUrl()); } catch (Exception ignore) {}
                        attachmentRepository.delete(att);
                    }
                });
            }
        }

        saveAttachments(id, files);
        assignmentRepository.save(a);
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private JsonNode parseJson(String json) {
        try { return objectMapper.readTree(json); }
        catch (Exception e) { throw new IllegalArgumentException("Invalid assignmentJson: " + e.getMessage()); }
    }

    private LocalDateTime parseDateTime(JsonNode root, String field, LocalDateTime fallback) {
        if (!root.hasNonNull(field)) return fallback;
        try {
            String s = root.get(field).asText();
            // WHY xử lý 2 format: mobile gửi ISO-8601 có 'Z' hoặc offset — parse qua Instant rồi convert.
            if (s.endsWith("Z") || s.contains("+") || s.matches(".*\\d-\\d{2}:\\d{2}$")) {
                return LocalDateTime.ofInstant(java.time.Instant.parse(s), java.time.ZoneId.systemDefault());
            }
            return LocalDateTime.parse(s);
        } catch (Exception e) {
            return fallback;
        }
    }

    private void saveAttachments(Integer assignmentId, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) return;
        for (MultipartFile f : files) {
            if (f == null || f.isEmpty()) continue;
            String url = fileService.saveFile(f, "assignments");
            attachmentRepository.save(Attachment.builder()
                    .attachableType(AttachableType.ASSIGNMENT)
                    .attachableId(assignmentId)
                    .fileUrl(url)
                    .fileType(f.getContentType())
                    .description(f.getOriginalFilename())
                    .build());
        }
    }
}
