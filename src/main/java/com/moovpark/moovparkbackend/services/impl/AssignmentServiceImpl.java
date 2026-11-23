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
import com.moovpark.moovparkbackend.services.PrivateFileService;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    private final PrivateFileService privateFiles;
    private final ClassRepository classRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassScheduleRepository classScheduleRepository;
    private final PartnerRepository partnerRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentSummary> getAssignments(Integer partnerId) {
        return toAssignmentSummaries(assignmentRepository.findWithDetailsByPartnerId(partnerId));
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
        List<SubmissionSummary> submissions = toSubmissionSummaries(
                submissionRepository.findWithDetailsByAssignmentId(id));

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
        List<AssignmentSubmission> submissions = submissionRepository.findByAssignmentId(id);
        submissions.forEach(s -> cleanupAttachments(AttachableType.SUBMISSION, s.getId()));
        // WHY: FK assignment_submissions.assignment_id không cascade — xóa bài tập khi còn bài nộp sẽ vỡ FK → 500.
        submissionRepository.deleteAll(submissions);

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

    /**
     * Map danh sách bài tập, giữ thứ tự. Số bài nộp / nộp trễ, sĩ số lớp và đính kèm tra theo lô:
     * 3 câu cho cả danh sách thay vì 3 câu MỖI bài tập (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.2).
     */
    private List<AssignmentSummary> toAssignmentSummaries(List<Assignment> assignments) {
        if (assignments.isEmpty()) return List.of();
        List<Integer> ids = assignments.stream().map(Assignment::getId).distinct().toList();

        Map<Integer, int[]> submissionCounts = new HashMap<>(); // id → {tổng, trễ}
        for (Object[] row : submissionRepository.countGroupedByAssignmentIdIn(ids)) {
            submissionCounts.put((Integer) row[0],
                    new int[]{((Number) row[1]).intValue(), row[2] == null ? 0 : ((Number) row[2]).intValue()});
        }

        // WHY count theo classId của ClassSchedule (KHÔNG theo classScheduleId):
        // students enroll vào CLASS (1 cấp trên schedule). 1 class có nhiều
        // schedule sessions, tất cả schedule đó đều chia sẻ cùng roster.
        List<Integer> classIds = assignments.stream()
                .map(Assignment::getClassSchedule)
                .filter(cs -> cs != null && cs.getClassEntity() != null)
                .map(cs -> cs.getClassEntity().getId())
                .distinct().toList();
        Map<Integer, Integer> activeByClass = new HashMap<>();
        if (!classIds.isEmpty()) {
            for (Object[] row : studentClassRepository.countActiveGroupedByClassIdIn(classIds)) {
                activeByClass.put((Integer) row[0], ((Number) row[1]).intValue());
            }
        }

        Map<Integer, List<Attachment>> attachmentsById = attachmentRepository
                .findByAttachableTypeAndAttachableIdIn(AttachableType.ASSIGNMENT, ids).stream()
                .sorted(Comparator.comparing(Attachment::getId))
                .collect(Collectors.groupingBy(Attachment::getAttachableId));

        return assignments.stream().map(a -> {
            int[] counts = submissionCounts.getOrDefault(a.getId(), new int[]{0, 0});
            ClassSchedule cs = a.getClassSchedule();
            int totalStudents = cs != null && cs.getClassEntity() != null
                    ? activeByClass.getOrDefault(cs.getClassEntity().getId(), 0) : 0;
            List<AssignmentAttachmentInfo> attachments = attachmentsById.getOrDefault(a.getId(), List.of()).stream()
                    .map(this::toAssignmentAttachmentInfo)
                    .toList();
            return toAssignmentSummary(a, counts[0], counts[1], totalStudents, attachments);
        }).toList();
    }

    private AssignmentSummary toAssignmentSummary(Assignment a, int subCount, int lateCount, int totalStudents,
                                                  List<AssignmentAttachmentInfo> attachments) {
        ClassSchedule cs = a.getClassSchedule();
        String className = cs != null && cs.getClassEntity() != null
                ? cs.getClassEntity().getClassName() : null;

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

    /** Map danh sách bài nộp, giữ thứ tự; đính kèm 1 câu cho cả danh sách thay vì 1 câu mỗi bài nộp. */
    private List<SubmissionSummary> toSubmissionSummaries(List<AssignmentSubmission> submissions) {
        if (submissions.isEmpty()) return List.of();
        Map<Integer, List<Attachment>> attachmentsById = attachmentRepository
                .findByAttachableTypeAndAttachableIdIn(AttachableType.SUBMISSION,
                        submissions.stream().map(AssignmentSubmission::getId).distinct().toList()).stream()
                .sorted(Comparator.comparing(Attachment::getId))
                .collect(Collectors.groupingBy(Attachment::getAttachableId));
        return submissions.stream()
                .map(s -> toSubmissionSummary(s, attachmentsById.getOrDefault(s.getId(), List.of())))
                .toList();
    }

    private SubmissionSummary toSubmissionSummary(AssignmentSubmission s) {
        return toSubmissionSummaries(List.of(s)).get(0);
    }

    private SubmissionSummary toSubmissionSummary(AssignmentSubmission s, List<Attachment> attachments) {
        List<SubmissionAttachmentInfo> subAttachments = attachments.stream()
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

        return toAssignmentSummaries(assignmentRepository.findWithDetailsByClassScheduleIdIn(classScheduleIds));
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

                String fileUrl = privateFiles.save(file, "submissions",
                        rootOfClass(schedule.getClassId()), 14);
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

        return toSubmissionSummaries(submissionRepository.findWithDetailsByAssignmentIdIn(assignmentIds));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentSummary> getAssignmentsByTeacher(Integer teacherId) {
        return toAssignmentSummaries(assignmentRepository.findWithDetailsByTeacherId(teacherId));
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
        return toSubmissionSummaries(submissionRepository.findWithDetailsByIdIn(submissionIds));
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

    /** Root tenant behind a class, used to scope authenticated private-file downloads. */
    private Integer rootOfClass(Integer classId) {
        if (classId == null) return null;
        return classRepository.findById(classId)
                .flatMap(c -> partnerRepository.findById(c.getPartnerId()))
                .map(com.moovpark.moovparkbackend.models.Partner::resolveTenantRootId)
                .orElse(null);
    }

    private Integer rootOfAssignment(Integer assignmentId) {
        // WHY đi qua classScheduleId (cột) thay vì a.getClassSchedule(): quan hệ đó read-only và
        // KHÔNG được nạp cho entity vừa save trong cùng transaction (createAssignment), nên trả
        // null -> private_files.root_tenant_id NULL -> 500 khi giáo viên đính kèm file.
        return assignmentRepository.findById(assignmentId)
                .map(Assignment::getClassScheduleId)
                .flatMap(classScheduleRepository::findById)
                .map(ClassSchedule::getClassId)
                .map(this::rootOfClass)
                .orElse(null);
    }

    private void saveAttachments(Integer assignmentId, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) return;
        for (MultipartFile f : files) {
            if (f == null || f.isEmpty()) continue;
            String url = privateFiles.save(f, "assignments", rootOfAssignment(assignmentId), 14);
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
