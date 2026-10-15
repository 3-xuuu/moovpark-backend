package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.RenewalOfferRequests.OfferRequest;
import com.moovpark.moovparkbackend.dto.request.RenewalPlanRequests.OutcomeRequest;
import com.moovpark.moovparkbackend.dto.response.RenewalOfferResponses.CreateResult;
import com.moovpark.moovparkbackend.dto.response.RenewalOfferResponses.OfferDto;
import com.moovpark.moovparkbackend.dto.response.RenewalOfferResponses.OfferFailure;
import com.moovpark.moovparkbackend.dto.response.RenewalPlanResponses.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.RenewalOutcome;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import com.moovpark.moovparkbackend.models.enums.RenewalOutcomeType;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOutcomeRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Lập kế hoạch tái tục cho một lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6): gợi ý lớp tiếp cho từng học viên, đề nghị tự động,
 * và bảng theo dõi (đề nghị + khảo sát cuối khoá + kết quả nhân viên ghi) để biết ai đã học tiếp, ai đang cân nhắc, ai cần gọi lại.
 *
 * <p>Gợi ý tất định, không gọi AI: học viên hoàn thành → khoá tiếp theo của lộ trình ({@code Course.nextCourseIds}, không có thì
 * khoá có {@code levelOrder} kế tiếp trong cùng chương trình); chưa hoàn thành → học lại cùng khoá. Khi khung đánh giá của phiếu
 * kỳ cuối có mức xếp loại đặt cờ {@code promote}, cờ đó quyết định lên level hay học lại thay cho kết quả hoàn thành (học viên đủ
 * chuyên cần nhưng xếp loại chưa đủ điều kiện lên level được gợi ý học lại). Chỉ lấy lớp chưa đóng, còn
 * chỗ (kể cả chỗ đang giữ), khai giảng sau khi lớp hiện tại sắp kết thúc, học viên chưa học và chưa có đề nghị còn sống.</p>
 */
@Service
@RequiredArgsConstructor
public class RenewalPlanningService {

    static final int MAX_CANDIDATES = 3;
    /** Lớp tiếp được khai giảng sớm hơn ngày kết thúc lớp hiện tại tối đa ngần này ngày vẫn coi là nối tiếp. */
    static final int START_GRACE_DAYS = 7;

    private final ClassRepository classRepository;
    private final CourseRepository courseRepository;
    private final PartnerRepository partnerRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final RenewalOutcomeRepository outcomeRepository;
    private final RenewalOfferService offerService;
    private final SeatWaitlistService seatWaitlistService;
    private final ClassEndService classEndService;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public List<StudentSuggestion> suggestions(Integer classId, Integer rootId, Integer branchId) {
        ClassEntity from = classInScope(classId, rootId, branchId);
        Course fromCourse = from.getCourseId() == null ? null : courseRepository.findById(from.getCourseId()).orElse(null);
        List<StudentSuggestion> out = new ArrayList<>();
        Map<Integer, Boolean> promotions = classEndService.promotions(classId);
        for (StudentClass sc : studentClassRepository.findByClassId(classId)) {
            if (sc.getStatus() != EnrollmentStatus.ACTIVE) continue;
            Student student = studentRepository.findById(sc.getStudentId()).orElse(null);
            Boolean promote = promotions.get(sc.getStudentId());
            out.add(new StudentSuggestion(sc.getStudentId(), student == null ? null : student.getFullName(),
                    sc.getCompletionResult(), promote, candidatesFor(from, fromCourse, sc, promote, rootId)));
        }
        out.sort(Comparator.comparing(StudentSuggestion::studentName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return out;
    }

    /** Đề nghị tự động: mỗi học viên lấy lớp gợi ý đầu tiên đề nghị được; thử lần lượt tới khi một lớp nhận (lớp đầy thì sang lớp sau). */
    @Transactional
    public CreateResult autoOffer(Integer classId, String note, Integer rootId, Integer branchId, Integer actorUserId) {
        List<OfferDto> created = new ArrayList<>();
        List<OfferFailure> failures = new ArrayList<>();
        for (StudentSuggestion suggestion : suggestions(classId, rootId, branchId)) {
            if (suggestion.candidates().isEmpty()) {
                failures.add(new OfferFailure(suggestion.studentId(), null, "No open class to suggest."));
                continue;
            }
            OfferFailure last = null;
            boolean done = false;
            for (ClassCandidate candidate : suggestion.candidates()) {
                CreateResult one = offerService.create(List.of(new OfferRequest(suggestion.studentId(), classId,
                        candidate.classId(), note)), rootId, branchId, actorUserId);
                if (!one.created().isEmpty()) {
                    created.addAll(one.created());
                    done = true;
                    break;
                }
                last = one.failures().isEmpty() ? null : one.failures().get(0);
            }
            if (!done && last != null) failures.add(last);
        }
        return new CreateResult(created, failures);
    }

    @Transactional(readOnly = true)
    public List<BoardRow> board(Integer classId, Integer rootId, Integer branchId) {
        classInScope(classId, rootId, branchId);
        Map<Integer, RenewalOutcome> outcomes = new HashMap<>();
        outcomeRepository.findByFromClassId(classId).forEach(o -> outcomes.put(o.getStudentId(), o));
        Map<Integer, SurveySummary> surveys = surveysOf(classId);
        List<BoardRow> rows = new ArrayList<>();
        for (StudentClass sc : studentClassRepository.findByClassId(classId)) {
            if (sc.getStatus() != EnrollmentStatus.ACTIVE) continue;
            Student student = studentRepository.findById(sc.getStudentId()).orElse(null);
            RenewalOffer offer = offerService.latestFor(sc.getStudentId(), classId);
            OfferSummary offerSummary = offer == null ? null : new OfferSummary(offer.getId(), offer.getStatus(), offer.getToClassId(),
                    classRepository.findById(offer.getToClassId()).map(ClassEntity::getClassName).orElse(null), offer.getPriorityHoldUntil());
            RenewalOutcome outcome = outcomes.get(sc.getStudentId());
            SurveySummary survey = surveys.get(sc.getStudentId());
            String state = stateOf(offer, outcome);
            rows.add(new BoardRow(sc.getStudentId(), student == null ? null : student.getFullName(), sc.getCompletionResult(),
                    offerSummary, survey, outcome == null ? null : outcome.getOutcome(),
                    outcome == null ? null : outcome.getReason(), outcome == null ? null : outcome.getAssigneeUserId(),
                    state, needsCallback(survey, state)));
        }
        rows.sort(Comparator.comparing(BoardRow::studentName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return rows;
    }

    @Transactional
    public BoardRow setOutcome(OutcomeRequest request, Integer rootId, Integer branchId, Integer actorUserId) {
        classInScope(request.fromClassId(), rootId, branchId);
        StudentClass enrollment = studentClassRepository.findByStudentIdAndClassId(request.studentId(), request.fromClassId())
                .orElseThrow(() -> new ResourceNotFoundException("Student is not enrolled in this class."));
        RenewalOutcome outcome = outcomeRepository.findByStudentIdAndFromClassId(request.studentId(), request.fromClassId())
                .orElseGet(() -> RenewalOutcome.builder().rootTenantId(rootId).studentId(request.studentId())
                        .fromClassId(request.fromClassId()).build());
        outcome.setOutcome(request.outcome());
        outcome.setReason(request.reason());
        outcome.setAssigneeUserId(request.assigneeUserId());
        outcome.setUpdatedByUserId(actorUserId);
        outcome.setUpdatedAt(LocalDateTime.now());
        outcomeRepository.save(outcome);
        return board(request.fromClassId(), rootId, branchId).stream()
                .filter(r -> r.studentId().equals(enrollment.getStudentId())).findFirst().orElseThrow();
    }

    // ───────────────────────── nội bộ ─────────────────────────

    /** Đề nghị đã nhận thắng ghi tay; ghi tay thắng đề nghị đang chờ; đề nghị đang chờ thắng "chưa có gì". */
    static String stateOf(RenewalOffer offer, RenewalOutcome outcome) {
        if (offer != null && offer.getStatus() == RenewalOfferStatus.ACCEPTED) return "CONTINUING";
        if (outcome != null) return outcome.getOutcome().name();
        if (offer != null && offer.isLive(LocalDateTime.now())) return "OFFERED";
        return "NONE";
    }

    /** Khảo sát YES / MAYBE đã trả lời mà chưa chốt: còn "chưa có gì" hoặc "đang cân nhắc" thì nhân viên còn phải gọi. */
    static boolean needsCallback(SurveySummary survey, String state) {
        if (survey == null || !"ANSWERED".equals(survey.status())) return false;
        boolean willing = "YES".equals(survey.continueIntent()) || "MAYBE".equals(survey.continueIntent());
        return willing && ("NONE".equals(state) || "CONSIDERING".equals(state));
    }

    private List<ClassCandidate> candidatesFor(ClassEntity from, Course fromCourse, StudentClass enrollment, Boolean promote,
                                               Integer rootId) {
        if (fromCourse == null) return List.of();
        boolean notCompleted = enrollment.getCompletionResult() == CompletionResult.NOT_COMPLETED;
        boolean notPromoted = !notCompleted && Boolean.FALSE.equals(promote);
        boolean retake = notCompleted || notPromoted;
        List<Integer> courseIds = retake ? List.of(fromCourse.getId()) : nextCourseIds(fromCourse, rootId);
        if (courseIds.isEmpty()) return List.of();
        Map<Integer, Course> courses = new HashMap<>();
        courseRepository.findAllById(courseIds).forEach(c -> courses.put(c.getId(), c));
        LocalDate earliestStart = from.getEndDate() == null ? null : from.getEndDate().minusDays(START_GRACE_DAYS);
        LocalDateTime now = LocalDateTime.now();
        List<ClassCandidate> out = new ArrayList<>();
        for (ClassEntity c : classRepository.findOpenByCourseIdsInTenant(rootId, courseIds)) {
            if (c.getId().equals(from.getId())) continue;
            if (earliestStart != null && c.getStartDate() != null && c.getStartDate().isBefore(earliestStart)) continue;
            Long free = null;
            if (c.getCapacity() != null && c.getCapacity() > 0) {
                free = c.getCapacity() - seatWaitlistService.seatsTaken(c.getId());
                if (free <= 0) continue;
            }
            StudentClass already = studentClassRepository.findByStudentIdAndClassId(enrollment.getStudentId(), c.getId()).orElse(null);
            if (already != null && already.getStatus() == EnrollmentStatus.ACTIVE) continue;
            Course course = courses.get(c.getCourseId());
            out.add(new ClassCandidate(c.getId(), c.getClassName(), course == null ? null : course.getTitle(), c.getStartDate(), free,
                    notPromoted ? "RETAKE_NOT_PROMOTED" : retake ? "RETAKE" : "NEXT_COURSE"));
            if (out.size() >= MAX_CANDIDATES) break;
        }
        return out;
    }

    private List<Integer> nextCourseIds(Course course, Integer rootId) {
        if (course.getNextCourseIds() != null && !course.getNextCourseIds().isEmpty()) return course.getNextCourseIds();
        if (course.getLevelOrder() == null || course.getProgramId() == 0) return List.of();
        return courseRepository.findByProgramId(course.getProgramId()).stream()
                .filter(c -> c.getLevelOrder() != null && c.getLevelOrder() == course.getLevelOrder() + 1)
                .map(Course::getId).toList();
    }

    private Map<Integer, SurveySummary> surveysOf(Integer classId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(
                "SELECT student_id, status, continue_intent FROM course_end_surveys WHERE class_id = :classId")
                .setParameter("classId", classId).getResultList();
        Map<Integer, SurveySummary> out = new HashMap<>();
        for (Object[] r : rows) {
            out.put(((Number) r[0]).intValue(), new SurveySummary((String) r[1], (String) r[2]));
        }
        return out;
    }

    private ClassEntity classInScope(Integer classId, Integer rootId, Integer branchId) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!rootId.equals(root) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ResourceNotFoundException("Class not found: " + classId);
        }
        return clazz;
    }
}
