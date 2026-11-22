package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.dto.request.ClassEndRequests.CompleteRequest;
import com.moovpark.moovparkbackend.dto.response.ClassEndResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEndReview;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.EnrollmentEvent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.repositories.ClassEndReviewRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.EnrollmentEventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Kết thúc khoá (docs/VONG_DOI_HOC_VIEN_PLAN.md L4, §4.5): job mở đợt rà soát khi lớp theo khoá qua ngày kết thúc; học vụ
 * xem chuyên cần từng học viên, đối chiếu ngưỡng {@code completion.minAttendancePct} của academic policy rồi chốt
 * {@link CompletionResult}.
 *
 * <p>Chuyên cần = buổi có mặt / (buổi đã diễn ra − buổi nghỉ có phép). Buổi bị trung tâm huỷ không tính. Kết quả chốt không
 * đổi trạng thái ghi danh (xem {@link StudentClass#getCompletionResult()}).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClassEndService {

    /** Ngưỡng chuyên cần khi trung tâm chưa công bố policy (khớp ví dụ trong plan §3.6). */
    static final int DEFAULT_MIN_ATTENDANCE_PCT = 80;
    /** Job chỉ mở đợt rà soát cho lớp kết thúc trong ngần này ngày gần đây, tránh phát sinh hàng loạt cho lớp quá cũ. */
    static final int OPEN_LOOKBACK_DAYS = 60;

    private final ClassRepository classRepository;
    private final PartnerRepository partnerRepository;
    private final StudentClassRepository studentClassRepository;
    private final StudentRepository studentRepository;
    private final ClassEndReviewRepository reviewRepository;
    private final EnrollmentEventRepository eventRepository;
    private final AcademicPolicyService academicPolicies;
    private final EnrollmentTerms enrollmentTerms;
    private final TenantClock clock;
    private final EntityManager entityManager;
    private final RenewalCarryService renewalCarryService;
    private final SessionLedgerService sessionLedgerService;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final com.moovpark.moovparkbackend.repositories.ParentRepository parentRepository;
    private final EnrollmentService enrollmentService;
    private final OutputGuaranteeService guaranteeService;

    /** Mở đợt rà soát cho lớp theo khoá đã qua ngày kết thúc. Idempotent. @return số đợt mới mở */
    @Transactional
    public int openDueReviews(LocalDate today) {
        int opened = 0;
        for (ClassEntity clazz : classRepository.findEndedCohortWithoutReview(today.minusDays(OPEN_LOOKBACK_DAYS), today)) {
            Integer root = rootOf(clazz);
            if (root == null || !isEnded(clazz, root)) continue;
            reviewRepository.save(ClassEndReview.builder().rootTenantId(root).classId(clazz.getId()).build());
            notifyStaff(root, clazz);
            opened++;
        }
        return opened;
    }

    /** Báo học vụ (và chủ trường) có lớp cần rà soát; lỗi gửi không được làm hỏng việc mở đợt. */
    private void notifyStaff(Integer rootId, ClassEntity clazz) {
        try {
            notificationService.notifyStaffRole(rootId, com.moovpark.moovparkbackend.models.enums.StaffRole.ACADEMIC,
                    StaffNotice.CLASS_END_REVIEW, clazz.getClassName() == null ? "" : clazz.getClassName(), "/admin/classes");
        } catch (Exception ex) {
            log.warn("Class end notification failed (class {}): {}", clazz.getId(), ex.getMessage());
        }
    }

    /** Đóng lớp đã chốt kết quả quá {@code completion.autoCloseDays} ngày (0 / không đặt = không tự đóng). @return số lớp đã đóng */
    @Transactional
    public int autoCloseCompleted(LocalDateTime now) {
        int closed = 0;
        for (ClassEndReview review : reviewRepository.findAll()) {
            if (!ClassEndReview.COMPLETED.equals(review.getStatus()) || review.getCompletedAt() == null) continue;
            ClassEntity clazz = classRepository.findById(review.getClassId()).orElse(null);
            if (clazz == null || clazz.isClosed() || clazz.isCancellationPending()) continue;
            int days = academicPolicies.intValue(review.getRootTenantId(), branchOf(clazz, review.getRootTenantId()),
                    clazz.getCourseId(), "completion", "autoCloseDays", 0);
            if (days > 0 && !review.getCompletedAt().plusDays(days).isAfter(now)) {
                clazz.close();
                classRepository.save(clazz);
                closed++;
            }
        }
        return closed;
    }

    /**
     * Lớp theo khoá đã qua ngày kết thúc mà CHƯA đóng: đợt rà soát đang mở (chờ chốt kết quả) hoặc đã chốt (còn việc cấp chứng
     * chỉ / đề nghị lớp tiếp). Đóng lớp thì rời danh sách.
     */
    @Transactional(readOnly = true)
    public List<PendingEnd> pending(Integer rootId, Integer branchId) {
        List<PendingEnd> out = new ArrayList<>();
        for (String status : List.of(ClassEndReview.OPEN, ClassEndReview.COMPLETED)) {
            for (ClassEndReview review : reviewRepository.findByRootTenantIdAndStatusOrderByOpenedAtAsc(rootId, status)) {
                ClassEntity clazz = classRepository.findById(review.getClassId()).orElse(null);
                if (clazz == null || clazz.isClosed() || clazz.isCancellationPending() || (branchId != null && !branchId.equals(clazz.getPartnerId()))) continue;
                long active = studentClassRepository.findByClassId(clazz.getId()).stream()
                        .filter(sc -> sc.getStatus() == EnrollmentStatus.ACTIVE).count();
                out.add(new PendingEnd(clazz.getId(), clazz.getClassName(), clazz.getEndDate(), review.getStatus(),
                        review.getOpenedAt(), (int) active));
            }
        }
        return out;
    }

    @Transactional(readOnly = true)
    public EndReview review(Integer classId, Integer rootId, Integer branchId) {
        ClassEntity clazz = classInScope(classId, rootId, branchId);
        return buildReview(clazz, rootId);
    }

    @Transactional
    public CompleteResult complete(Integer classId, CompleteRequest request, Integer rootId, Integer branchId, Integer actorUserId) {
        ClassEntity clazz = classInScope(classId, rootId, branchId);
        entityManager.refresh(clazz,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        classInScope(classId,rootId,branchId);
        if (clazz.getClassMode() != ClassMode.COHORT) {
            throw new BusinessException("CLASS_NOT_COHORT", "Only cohort classes have an end-of-course review.");
        }
        if (!isEnded(clazz, rootId)) {
            throw new BusinessException("CLASS_NOT_ENDED", "The class has not reached its end date yet.");
        }
        Map<Integer, CompletionResult> overrides = request == null || request.overrides() == null ? Map.of() : request.overrides();
        EndReview view = buildReview(clazz, rootId);
        // TC-B-06: a past session with no attendance row at all was silently counted as a
        // held session, lowering every student's attendance. Surface it before closing.
        List<Integer> missingSessionIds = sessionsWithoutAttendance(classId, clock.today(rootId));
        List<String> warnings = missingSessionIds.isEmpty() ? List.of() : List.of("UNATTENDED_SESSIONS");
        Set<Integer> known = new HashSet<>();
        view.students().forEach(row -> known.add(row.studentId()));
        for (Integer studentId : overrides.keySet()) {
            if (!known.contains(studentId)) {
                throw new BusinessException("STUDENT_NOT_IN_CLASS", "Student " + studentId + " is not an active student of this class.");
            }
        }

        // FORFEIT: buổi còn lại của khoá đã kết thúc mất hết khi chốt kết quả (KEEP giữ nguyên, CARRY_TO_NEXT chờ đề nghị tái tục).
        int completed = 0, notCompleted = 0, overridden = 0;
        for (StudentEndRow row : view.students()) {
            CompletionResult override = overrides.get(row.studentId());
            CompletionResult result = override != null ? override : row.suggested();
            boolean manual = override != null && override != row.suggested();
            StudentClass sc = studentClassRepository.findByStudentIdAndClassId(row.studentId(), classId).orElseThrow();
            CompletionResult previous = sc.getCompletionResult();
            sc.setCompletionResult(result);
            sc.setCompletedAt(LocalDateTime.now());
            sc.setCompletionDetail(detail(row, row.minAttendancePct(), manual, request == null ? null : request.note()));
            studentClassRepository.save(sc);
            if (previous != result) {
                eventRepository.save(EnrollmentEvent.builder().studentId(sc.getStudentId()).classId(classId)
                        .eventType(result == CompletionResult.COMPLETED ? EnrollmentEvent.COMPLETED : EnrollmentEvent.NOT_COMPLETED)
                        .fromStatus(sc.getStatus()).toStatus(sc.getStatus())
                        .reason(manual ? (request == null ? null : request.note()) : null)
                        .actorUserId(actorUserId).registrationRequestId(sc.getRegistrationRequestId()).build());
            }
            if (previous != result) notifyParent(sc, clazz, rootId, result);
            // Lớp đã xong vẫn là ghi danh ACTIVE; kết quả cuối khoá quyết định học viên là "đã học xong" hay "đã nghỉ".
            enrollmentService.refreshStudentStatus(sc.getStudentId());
            // Cam kết đầu ra (nếu khoá bật): học viên hoàn thành được theo dõi kết quả đầu ra; bị chốt lại thành chưa hoàn thành thì bỏ.
            if (result == CompletionResult.COMPLETED) guaranteeService.track(clazz, rootId, row);
            else guaranteeService.discardTracking(sc.getStudentId(), classId);
            if (RenewalCarryService.FORFEIT.equals(renewalCarryService.leftoverRule(clazz, sc.getStudentId()))) {
                sessionLedgerService.forfeitRemaining(sc.getStudentId(), classId, "End of course: leftover sessions forfeited",
                        actorUserId, null);
            }
            if (result == CompletionResult.COMPLETED) completed++; else notCompleted++;
            if (manual) overridden++;
        }

        ClassEndReview review = reviewRepository.findByClassId(classId)
                .orElseGet(() -> ClassEndReview.builder().rootTenantId(rootId).classId(classId).build());
        review.setStatus(ClassEndReview.COMPLETED);
        review.setCompletedAt(LocalDateTime.now());
        review.setCompletedByUserId(actorUserId);
        ObjectNode summary = JsonNodeFactory.instance.objectNode();
        summary.put("completed", completed).put("notCompleted", notCompleted).put("overridden", overridden)
                .put("minAttendancePct", view.minAttendancePct());
        review.setSummary(summary);
        reviewRepository.save(review);
        return new CompleteResult(classId, completed, notCompleted, overridden, missingSessionIds, warnings);
    }

    // ───────────────────────── nội bộ ─────────────────────────

    /** Báo phụ huynh có tài khoản khi kết quả đổi; lỗi gửi không được làm hỏng việc chốt. */
    private void notifyParent(StudentClass sc, ClassEntity clazz, Integer rootId, CompletionResult result) {
        try {
            Student student = studentRepository.findById(sc.getStudentId()).orElse(null);
            if (student == null || student.getParentId() == null) return;
            var parent = parentRepository.findById(student.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;
            String lang = tenantLanguageService.uiLangFor(rootId);
            var key = result == CompletionResult.COMPLETED
                    ? com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.COURSE_COMPLETED_BODY
                    : com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.COURSE_NOT_COMPLETED_BODY;
            notificationService.notifyParentUser(rootId, parent.getUserId(),
                    com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang,
                            com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.COURSE_RESULT_TITLE),
                    com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang, key,
                            clazz.getClassName() == null ? "" : clazz.getClassName()),
                    null);
        } catch (Exception ex) {
            log.warn("Course result notification failed (student {}, class {}): {}", sc.getStudentId(), clazz.getId(), ex.getMessage());
        }
    }

    private EndReview buildReview(ClassEntity clazz, Integer rootId) {
        int minPct = academicPolicies.intValue(rootId, branchOf(clazz, rootId), clazz.getCourseId(),
                "completion", "minAttendancePct", DEFAULT_MIN_ATTENDANCE_PCT);
        boolean requireReport = academicPolicies.boolValue(rootId, branchOf(clazz, rootId), clazz.getCourseId(),
                "completion", "requireFinalReport", false);
        List<String> requiredCodes = academicPolicies.stringList(rootId, branchOf(clazz, rootId), clazz.getCourseId(),
                "completion", "requiredClassificationCodes");
        int held = heldSessions(clazz.getId(), clock.today(rootId));
        Map<Integer, int[]> stats = attendanceStats(clazz.getId());
        Map<Integer, FinalReport> finalReports = finalReports(clazz.getId());
        List<StudentEndRow> rows = new ArrayList<>();
        for (StudentClass sc : studentClassRepository.findByClassId(clazz.getId())) {
            if (sc.getStatus() != EnrollmentStatus.ACTIVE) continue;
            EnrollmentTerms.View terms = enrollmentTerms.of(sc.getStudentId(), clazz.getId(), rootId,
                    branchOf(clazz, rootId), clazz.getCourseId());
            int studentMinPct = terms.intValue("completion", "minAttendancePct", DEFAULT_MIN_ATTENDANCE_PCT);
            boolean studentRequireReport = terms.boolValue("completion", "requireFinalReport", false);
            List<String> studentRequiredCodes = terms.stringList("completion", "requiredClassificationCodes");
            Student student = studentRepository.findById(sc.getStudentId()).orElse(null);
            int[] s = stats.getOrDefault(sc.getStudentId(), new int[]{0, 0});
            int attended = s[0], excused = s[1];
            int due = held - excused;
            Double pct = due > 0 ? Math.round(attended * 1000.0 / due) / 10.0 : null;
            boolean meets = pct == null || pct >= studentMinPct;
            FinalReport report = finalReports.get(sc.getStudentId());
            boolean meetsAssessment = meetsAssessment(report, studentRequireReport, studentRequiredCodes);
            CompletionResult suggested = meets && meetsAssessment ? CompletionResult.COMPLETED : CompletionResult.NOT_COMPLETED;
            boolean overridden = sc.getCompletionResult() != null && sc.getCompletionDetail() != null
                    && sc.getCompletionDetail().path("overridden").asBoolean(false);
            rows.add(new StudentEndRow(sc.getStudentId(), student == null ? null : student.getFullName(), attended, excused,
                    held, pct, meets, suggested, sc.getCompletionResult(), sc.getCompletedAt(), overridden,
                    report == null ? null : report.status(),
                    report == null || report.levels().isEmpty() ? null : report.levels().get(0), meetsAssessment,
                    report != null && "APPROVED".equals(report.status()) ? report.promote() : null,
                    studentMinPct, studentRequireReport, studentRequiredCodes));
        }
        rows.sort(Comparator.comparing(StudentEndRow::studentName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        ClassEndReview r = reviewRepository.findByClassId(clazz.getId()).orElse(null);
        List<Integer> missing = sessionsWithoutAttendance(clazz.getId(), clock.today(rootId));
        return new EndReview(clazz.getId(), clazz.getClassName(), clazz.getEndDate(), isEnded(clazz, rootId), clazz.isClosed(),
                r == null ? null : r.getStatus(), r == null ? null : r.getOpenedAt(), r == null ? null : r.getCompletedAt(),
                minPct, held, rows, checklist(clazz, r, rows), requireReport, requiredCodes,
                missing, missing.isEmpty() ? List.of() : List.of("UNATTENDED_SESSIONS"));
    }

    /**
     * Phiếu kỳ ở kỳ cuối của lớp: trạng thái + các mức xếp loại engine đã tính (rỗng khi phiếu không theo khung). {@code promote}:
     * xem {@link #promoteOf}; null khi khung không dùng cờ lên level.
     */
    record FinalReport(String status, List<String> levels, Boolean promote) {}

    /**
     * Đề xuất lên level theo xếp loại của phiếu kỳ cuối ĐÃ DUYỆT, mỗi học viên một giá trị: true = lên khoá tiếp, false = học lại.
     * Học viên không có phiếu duyệt hoặc khung không dùng cờ {@code promote} không có mặt trong kết quả.
     */
    @Transactional(readOnly = true)
    public Map<Integer, Boolean> promotions(Integer classId) {
        Map<Integer, Boolean> out = new HashMap<>();
        finalReports(classId).forEach((studentId, report) -> {
            if ("APPROVED".equals(report.status()) && report.promote() != null) out.put(studentId, report.promote());
        });
        return out;
    }

    /**
     * Yêu cầu theo phiếu kỳ cuối của policy: {@code requireFinalReport} hoặc có {@code requiredClassificationCodes} thì học viên
     * phải có phiếu ĐÃ DUYỆT; có danh sách mã thì thêm một mức xếp loại phải nằm trong danh sách (không phân biệt hoa thường).
     */
    static boolean meetsAssessment(FinalReport report, boolean requireReport, List<String> requiredCodes) {
        if (!requireReport && requiredCodes.isEmpty()) return true;
        if (report == null || !"APPROVED".equals(report.status())) return false;
        if (requiredCodes.isEmpty()) return true;
        return report.levels().stream().anyMatch(level -> requiredCodes.stream().anyMatch(code -> code.equalsIgnoreCase(level)));
    }

    /** student_id → phiếu của kỳ kết thúc muộn nhất mà học viên có phiếu trong lớp này (bỏ phiếu đã xoá). */
    private Map<Integer, FinalReport> finalReports(Integer classId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT DISTINCT ON (pr.student_id) pr.student_id, pr.status, pr.framework_results, af.definition
                FROM period_reports pr JOIN academic_periods ap ON ap.id = pr.period_id
                LEFT JOIN assessment_frameworks af ON af.id = pr.framework_id
                WHERE pr.class_id = :classId AND pr.deleted_at IS NULL
                ORDER BY pr.student_id, ap.end_date DESC, pr.id DESC
                """).setParameter("classId", classId).getResultList();
        Map<Integer, FinalReport> out = new HashMap<>();
        for (Object[] r : rows) {
            out.put(((Number) r[0]).intValue(),
                    new FinalReport((String) r[1], levelsOf((String) r[2]), promoteOf((String) r[2], (String) r[3])));
        }
        return out;
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper JSON = new com.fasterxml.jackson.databind.ObjectMapper();

    /**
     * Đề xuất lên level: chỉ có nghĩa khi khung có ít nhất một mức xếp loại đặt {@code promote: true}. Khi đó true nếu học viên đạt
     * một mức có cờ này, false nếu không. Khung không dùng cờ (hoặc phiếu không theo khung) → null để người gọi quay về xét hoàn
     * thành / chưa hoàn thành.
     */
    static Boolean promoteOf(String frameworkResults, String frameworkDefinition) {
        if (frameworkResults == null || frameworkResults.isBlank() || frameworkDefinition == null || frameworkDefinition.isBlank()) {
            return null;
        }
        try {
            boolean usesPromote = false;
            for (var set : JSON.readTree(frameworkDefinition).path("classifications")) {
                for (var rule : set.path("rules")) usesPromote |= rule.path("promote").asBoolean(false);
            }
            if (!usesPromote) return null;
            for (var node : JSON.readTree(frameworkResults).path("classifications")) {
                if (node.path("promote").asBoolean(false)) return true;
            }
            return false;
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            return null;
        }
    }

    /** Mức xếp loại trong {@code framework_results.classifications}; JSON hỏng hoặc thiếu → rỗng. */
    static List<String> levelsOf(String frameworkResults) {
        if (frameworkResults == null || frameworkResults.isBlank()) return List.of();
        try {
            List<String> levels = new ArrayList<>();
            JSON.readTree(frameworkResults).path("classifications").elements().forEachRemaining(node -> {
                String level = node.path("level").asText(null);
                if (level != null && !level.isBlank()) levels.add(level);
            });
            return levels;
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            return List.of();
        }
    }

    /**
     * Checklist cuối khoá suy từ dữ liệu thật, không phải ô tích tay: rà soát chuyên cần đã chốt → đã cấp chứng chỉ → đã đề nghị
     * lớp tiếp → đã có buổi họp phụ huynh sau ngày kết thúc → mọi học viên đã có phiếu kỳ cuối được duyệt.
     */
    private List<ChecklistItem> checklist(ClassEntity clazz, ClassEndReview review, List<StudentEndRow> rows) {
        Integer classId = clazz.getId();
        boolean confirmed = review != null && ClassEndReview.COMPLETED.equals(review.getStatus());
        boolean finalReports = !rows.isEmpty() && rows.stream().allMatch(row -> "APPROVED".equals(row.finalReportStatus()));
        boolean certificates = count("SELECT COUNT(*) FROM certificate_students WHERE class_id = :classId AND template_id IS NOT NULL", classId) > 0;
        boolean offers = count("SELECT COUNT(*) FROM renewal_offers WHERE from_class_id = :classId", classId) > 0;
        boolean meeting = clazz.getEndDate() != null && count(
                "SELECT COUNT(*) FROM class_meetings WHERE class_id = :classId AND meeting_at >= '" + clazz.getEndDate() + "'", classId) > 0;
        return List.of(new ChecklistItem("RESULTS_CONFIRMED", confirmed), new ChecklistItem("CERTIFICATES_ISSUED", certificates),
                new ChecklistItem("RENEWAL_OFFERED", offers), new ChecklistItem("PARENT_MEETING", meeting),
                new ChecklistItem("FINAL_REPORTS", finalReports));
    }

    private long count(String sql, Integer classId) {
        try {
            return ((Number) entityManager.createNativeQuery(sql).setParameter("classId", classId).getSingleResult()).longValue();
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    private com.fasterxml.jackson.databind.JsonNode detail(StudentEndRow row, int minPct, boolean manual, String note) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("attended", row.attended()).put("excused", row.excused()).put("held", row.held())
                .put("minAttendancePct", minPct).put("overridden", manual);
        if (row.attendancePct() != null) node.put("attendancePct", row.attendancePct());
        node.put("suggested", row.suggested().name());
        node.put("meetsAssessment", row.meetsAssessment());
        node.put("requireFinalReport", row.requireFinalReport());
        var codes = node.putArray("requiredClassificationCodes");
        row.requiredClassificationCodes().forEach(codes::add);
        if (row.finalReportStatus() != null) node.put("finalReportStatus", row.finalReportStatus());
        if (row.classificationLevel() != null) node.put("classificationLevel", row.classificationLevel());
        if (note != null && !note.isBlank()) node.put("note", note);
        return node;
    }

    /** Past, non-cancelled sessions of this class that have no attendance row for anyone. */
    @SuppressWarnings("unchecked")
    private List<Integer> sessionsWithoutAttendance(Integer classId, LocalDate today) {
        List<Number> rows = entityManager.createNativeQuery("""
                SELECT s.id FROM class_schedules s
                WHERE s.class_id = :classId
                  AND COALESCE(s.status, 'SCHEDULED') <> 'CANCELLED'
                  AND s.date <= :today
                  AND NOT EXISTS (SELECT 1 FROM attendances a WHERE a.class_schedule_id = s.id)
                ORDER BY s.date, s.id
                """).setParameter("classId", classId).setParameter("today", today).getResultList();
        return rows.stream().map(n -> n.intValue()).toList();
    }

    private int heldSessions(Integer classId, LocalDate today) {
        Number n = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM class_schedules WHERE class_id = :classId AND COALESCE(status, 'SCHEDULED') <> 'CANCELLED' AND date <= :today")
                .setParameter("classId", classId).setParameter("today", today).getSingleResult();
        return n.intValue();
    }

    /** student_id → [có mặt (kể cả đi muộn), nghỉ có phép] trên các buổi của chính lớp, bỏ buổi đã huỷ. */
    private Map<Integer, int[]> attendanceStats(Integer classId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT a.student_id,
                       COUNT(*) FILTER (WHERE a.status IN ('PRESENT', 'LATE')),
                       COUNT(*) FILTER (WHERE a.status IN ('LEAVE_APPROVED', 'LEAVE_REQUESTED'))
                FROM attendances a JOIN class_schedules s ON s.id = a.class_schedule_id
                WHERE s.class_id = :classId AND COALESCE(s.status, 'SCHEDULED') <> 'CANCELLED'
                GROUP BY a.student_id
                """).setParameter("classId", classId).getResultList();
        Map<Integer, int[]> out = new HashMap<>();
        for (Object[] r : rows) out.put(((Number) r[0]).intValue(), new int[]{((Number) r[1]).intValue(), ((Number) r[2]).intValue()});
        return out;
    }

    private boolean isEnded(ClassEntity clazz, Integer rootId) {
        return clazz.getEndDate() != null && clazz.getEndDate().isBefore(clock.today(rootId));
    }

    private Integer rootOf(ClassEntity clazz) {
        return partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
    }

    private static Integer branchOf(ClassEntity clazz, Integer rootId) {
        return rootId.equals(clazz.getPartnerId()) ? null : clazz.getPartnerId();
    }

    private ClassEntity classInScope(Integer classId, Integer rootId, Integer branchId) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        Integer root = rootOf(clazz);
        if (!rootId.equals(root) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ResourceNotFoundException("Class not found: " + classId);
        }
        if(clazz.isCancellationPending()) throw new BusinessException("CLASS_CANCELLATION_PENDING", "Finish cancellation before end-of-course processing.");
        return clazz;
    }
}
