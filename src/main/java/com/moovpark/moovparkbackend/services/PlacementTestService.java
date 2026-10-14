package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.assessment.EntryValidator;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition;
import com.moovpark.moovparkbackend.assessment.FrameworkValidator;
import com.moovpark.moovparkbackend.dto.request.AdmissionRequests.PlacementResultRequest;
import com.moovpark.moovparkbackend.dto.request.AdmissionRequests.SchedulePlacementTestRequest;
import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.EntryRequest;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.PlacementTestDto;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.CourseSuggestion;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiPlacementBookingRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiPlacementBookingResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlacementTest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.PlacementTestStatus;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlacementTestRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Kiểm tra đầu vào (docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.1, Q9): đặt lịch từ lead, nhập kết quả tay (điểm / mức, hoặc điểm
 * theo một khung đánh giá để BE tính), chứng chỉ ngoài thay bài test, đề xuất khoá, kết quả có hạn dùng.
 *
 * <p>Đặt lịch đưa lead tới ĐÃ TƯ VẤN. Tham số mặc định theo code cho tới khi có chính sách học vụ theo trung tâm (H3).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlacementTestService {

    private final PlacementTestRepository testRepository;
    private final LeadRepository leadRepository;
    private final CourseRepository courseRepository;
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;
    private final TeacherRepository teacherRepository;
    private final AssessmentFrameworkService frameworkService;
    private final LeadFunnelService funnel;
    private final AdmissionAccess access;
    private final AdmissionNotifier notifier;
    private final LeadService leadService;
    private final AcademicPolicyService academicPolicies;
    private final AssessmentEngine engine = new AssessmentEngine();

    /** Kết quả dùng để xếp lớp được ngần này ngày kể từ lúc chấm. */
    @Value("${app.placement.valid-days:180}")
    private int validDays;

    /** Lead đã được caller kiểm quyền ghi (LeadService#writableLead). */
    @Transactional
    public PlacementTestDto schedule(Lead lead, SchedulePlacementTestRequest req, User user) {
        if (lead.getStage() == LeadStage.LOST) {
            throw new BusinessException("LEAD_LOST", "This lead is marked lost. Reopen it before scheduling a test.");
        }
        if (req.scheduledAt().isBefore(LocalDateTime.now().minusMinutes(5))) {
            throw new BusinessException("TEST_IN_PAST", "The test must be scheduled in the future.");
        }
        Integer rootId = rootOf(lead.getAssignedPartnerId());
        requireCourse(req.courseId(), rootId);
        if (req.frameworkId() != null) frameworkService.usableDefinition(rootId, req.frameworkId());
        if (req.examinerStaffId() != null && staffRepository.findByIdAndRootScopeWithUser(req.examinerStaffId(), rootId).isEmpty()) {
            throw new BusinessException("EXAMINER_NOT_FOUND", "The examiner is not a staff member of this school.");
        }
        if (req.examinerTeacherId() != null
                && !teacherRepository.findById(req.examinerTeacherId()).map(t -> rootId.equals(t.getRootTenantId())).orElse(false)) {
            throw new BusinessException("EXAMINER_NOT_FOUND", "The examiner is not a teacher of this school.");
        }
        PlacementTest test = testRepository.save(PlacementTest.builder()
                .rootTenantId(rootId).partnerId(lead.getAssignedPartnerId()).leadId(lead.getId())
                .courseId(req.courseId()).frameworkId(req.frameworkId()).scheduledAt(req.scheduledAt())
                .examinerStaffId(req.examinerStaffId()).examinerTeacherId(req.examinerTeacherId())
                .createdByUserId(user.getId()).build());
        funnel.advance(lead, LeadStage.CONSULTED, null, "A placement test was scheduled for " + req.scheduledAt() + ".");
        notifier.testBooked(lead, test);
        return toDto(test, lead);
    }

    /** AI đặt giờ phụ huynh đã chốt; nhân sự phân người chấm sau nên examiner để trống. */
    @Transactional
    public AiPlacementBookingResponse scheduleFromAi(AiPlacementBookingRequest req) {
        if (req.scheduledAt().isBefore(LocalDateTime.now().minusMinutes(5))) {
            throw new BusinessException("TEST_IN_PAST", "The test must be scheduled in the future.");
        }
        var leadResult = leadService.submitFromAi(new AiLeadRequest(req.partnerId(), req.chatId(), req.leadId(),
                req.parentName(), req.parentPhone(), req.parentEmail(), req.childAge(), null,
                req.interests() == null || req.interests().isBlank() ? "Placement test" : req.interests(),
                null, req.scheduledAt().toString(),
                req.summary() == null || req.summary().isBlank()
                        ? "The parent asked to schedule a placement test at " + req.scheduledAt() + "."
                        : req.summary().strip(), "HOT"));
        Lead lead = leadRepository.findById(leadResult.leadId()).orElseThrow();
        Integer rootId = rootOf(lead.getAssignedPartnerId());
        requireCourse(req.courseId(), rootId);
        PlacementTest test = testRepository.save(PlacementTest.builder()
                .rootTenantId(rootId).partnerId(lead.getAssignedPartnerId()).leadId(lead.getId())
                .courseId(req.courseId()).scheduledAt(req.scheduledAt()).build());
        funnel.advance(lead, LeadStage.CONSULTED, null,
                "A placement test was scheduled by AI chat for " + req.scheduledAt() + ".");
        notifier.testBooked(lead, test);
        Course course = req.courseId() == null ? null : courseRepository.findById(req.courseId()).orElse(null);
        return new AiPlacementBookingResponse(lead.getId(), leadResult.updated(), test.getId(), test.getScheduledAt(),
                test.getCourseId(), course == null ? null : course.getTitle());
    }

    @Transactional
    public PlacementTestDto reschedule(Integer testId, LocalDateTime when, User user) {
        PlacementTest test = loadForRecord(testId, user);
        requireScheduled(test);
        if (when.isBefore(LocalDateTime.now().minusMinutes(5))) {
            throw new BusinessException("TEST_IN_PAST", "The test must be scheduled in the future.");
        }
        test.setScheduledAt(when);
        test.setReminderSentAt(null); // giờ mới → nhắc lại theo giờ mới
        testRepository.save(test);
        leadRepository.findById(test.getLeadId()).ifPresent(lead -> notifier.testBooked(lead, test));
        return toDto(test, null);
    }

    /** Học viên không đến: ghi nhận và nhắc SALES gọi lại. */
    @Transactional
    public PlacementTestDto markNoShow(Integer testId, User user) {
        PlacementTest test = loadForRecord(testId, user);
        requireScheduled(test);
        test.setStatus(PlacementTestStatus.NO_SHOW);
        testRepository.save(test);
        leadRepository.findById(test.getLeadId()).ifPresent(lead -> {
            lead.setNextFollowUpAt(LocalDateTime.now());
            leadRepository.save(lead);
            funnel.note(lead, null, "The child did not come to the placement test on " + test.getScheduledAt()
                    + ". Call the parent to reschedule.");
        });
        return toDto(test, null);
    }

    @Transactional
    public PlacementTestDto cancel(Integer testId, User user) {
        PlacementTest test = loadForRecord(testId, user);
        requireScheduled(test);
        test.setStatus(PlacementTestStatus.CANCELLED);
        return toDto(testRepository.save(test), null);
    }

    /**
     * Nhập kết quả. Có khung: BE kiểm điểm theo khung rồi tính (client không gửi điểm tổng). Phải có ít nhất một dữ liệu kết quả.
     * Chấm lại một test đã chấm được (sửa kết quả), vì chấm nhầm là chuyện thường.
     */
    @Transactional
    public PlacementTestDto recordResult(Integer testId, PlacementResultRequest req, User user) {
        PlacementTest test = loadForRecord(testId, user);
        if (test.getStatus() == PlacementTestStatus.CANCELLED) {
            throw new BusinessException("TEST_CANCELLED", "This test was cancelled.");
        }
        boolean hasEntries = req.entries() != null && !req.entries().isEmpty();
        boolean hasLevel = req.level() != null && !req.level().isBlank();
        if (req.score() == null && !hasLevel && !hasEntries && req.certificate() == null) {
            throw new BusinessException("RESULT_EMPTY", "Enter a score, a level, scores by framework or an external certificate.");
        }
        if (hasEntries) {
            if (test.getFrameworkId() == null) {
                throw new BusinessException("NO_FRAMEWORK", "This test has no assessment framework, so scores by item cannot be entered.");
            }
            applyFramework(test, req.entries());
        } else {
            test.setResultEntries(null);
            test.setResultCalc(null);
        }
        requireCourse(req.recommendedCourseId(), test.getRootTenantId());
        test.setResultScore(req.score());
        test.setResultLevel(hasLevel ? req.level().strip() : null);
        test.setResultNotes(req.notes() == null || req.notes().isBlank() ? null : req.notes().strip());
        if (req.certificate() != null) {
            Map<String, String> cert = new LinkedHashMap<>();
            cert.put("name", req.certificate().name().strip());
            if (req.certificate().score() != null && !req.certificate().score().isBlank()) {
                cert.put("score", req.certificate().score().strip());
            }
            if (req.certificate().issuedOn() != null) cert.put("issuedOn", req.certificate().issuedOn().toString());
            test.setExternalCertificate(cert);
        } else {
            test.setExternalCertificate(null);
        }
        test.setRecommendedCourseId(req.recommendedCourseId());
        test.setStatus(PlacementTestStatus.COMPLETED);
        test.setCompletedAt(LocalDateTime.now());
        int effectiveValidDays = academicPolicies.intValue(test.getRootTenantId(), branchOf(test.getPartnerId(), test.getRootTenantId()),
                test.getCourseId(), "admissions", "placementValidDays", validDays);
        test.setValidUntil(req.validUntil() != null ? req.validUntil() : LocalDate.now().plusDays(effectiveValidDays));
        testRepository.save(test);
        leadRepository.findById(test.getLeadId()).ifPresent(lead -> funnel.note(lead, null,
                "Placement test result recorded" + (test.getResultLevel() != null ? ": " + test.getResultLevel() : "") + "."));
        return toDto(test, null);
    }

    @Transactional(readOnly = true)
    public List<PlacementTestDto> forLead(Lead lead) {
        return testRepository.findByLeadIdOrderByScheduledAtDescIdDesc(lead.getId()).stream().map(t -> toDto(t, lead)).toList();
    }

    /** Test sắp diễn ra trong cây tenant (chi nhánh chỉ node mình) cho màn lịch. */
    @Transactional(readOnly = true)
    public List<PlacementTestDto> upcoming(Integer rootId, Integer branchId) {
        return testRepository.findUpcoming(rootId, branchId, LocalDateTime.now().minusHours(2)).stream()
                .map(t -> toDto(t, null)).toList();
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private void applyFramework(PlacementTest test, List<EntryRequest> requested) {
        Map<String, Integer> nextSeq = new HashMap<>();
        List<AssessmentEngine.Entry> entries = new ArrayList<>();
        for (EntryRequest e : requested) {
            int seq = e.seq() != null ? e.seq() : nextSeq.merge(e.item() + "|" + e.component(), 1, Integer::sum);
            entries.add(new AssessmentEngine.Entry(e.item(), e.component(), seq, e.score(), e.level(), e.weight()));
        }
        FrameworkDefinition.Definition definition = frameworkService.usableDefinition(test.getRootTenantId(), test.getFrameworkId());
        List<FrameworkValidator.Issue> issues = EntryValidator.check(definition, entries);
        if (!issues.isEmpty()) {
            String sample = String.join("; ", issues.stream().limit(3).map(i -> i.path() + ": " + i.message()).toList());
            throw new BusinessException("ENTRIES_INVALID", "Some scores are not valid for this framework. " + sample);
        }
        try {
            test.setResultCalc(engine.compute(definition, AssessmentEngine.Input.of(entries)));
        } catch (RuntimeException ex) {
            throw new BusinessException("FRAMEWORK_INVALID", "The framework cannot be calculated: " + ex.getMessage());
        }
        test.setResultEntries(entries);
    }

    private PlacementTest loadForRecord(Integer testId, User user) {
        PlacementTest test = testRepository.findById(testId)
                .orElseThrow(() -> new ResourceNotFoundException("Placement test not found."));
        access.assertCanRecord(user, test.getRootTenantId(), test.getPartnerId(), test.getLeadId(), test.getExaminerTeacherId());
        return test;
    }

    private static void requireScheduled(PlacementTest test) {
        if (test.getStatus() != PlacementTestStatus.SCHEDULED) {
            throw new BusinessException("TEST_NOT_SCHEDULED", "Only a scheduled test can be changed this way.");
        }
    }

    private void requireCourse(Integer courseId, Integer rootId) {
        if (courseId == null) return;
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new BusinessException("COURSE_NOT_FOUND", "Course not found."));
        if (!rootId.equals(rootOf(course.getPartnerId()))) {
            throw new BusinessException("COURSE_NOT_FOUND", "Course not found.");
        }
    }

    private Integer rootOf(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(Partner::resolveTenantRootId).orElse(partnerId);
    }

    private static Integer branchOf(Integer partnerId, Integer rootId) {
        return partnerId != null && !partnerId.equals(rootId) ? partnerId : null;
    }

    private PlacementTestDto toDto(PlacementTest t, Lead leadHint) {
        Lead lead = leadHint != null ? leadHint : leadRepository.findById(t.getLeadId()).orElse(null);
        return new PlacementTestDto(t.getId(), t.getLeadId(), lead == null ? null : lead.getParentName(),
                lead == null ? null : lead.getChildName(), t.getCourseId(), titleOf(t.getCourseId()), t.getFrameworkId(),
                t.getScheduledAt(), t.getExaminerStaffId(), t.getExaminerTeacherId(), t.getStatus(), t.getResultScore(),
                t.getResultLevel(), t.getResultNotes(), t.getResultEntries(), t.getResultCalc(), t.getExternalCertificate(),
                t.getRecommendedCourseId(), titleOf(t.getRecommendedCourseId()), suggestions(t), t.getValidUntil(),
                t.getValidUntil() != null && t.getValidUntil().isBefore(LocalDate.now()), t.getCompletedAt());
    }

    private List<CourseSuggestion> suggestions(PlacementTest test) {
        String level = suggestedLevel(test);
        if (level == null) return List.of();
        Course target = test.getCourseId() == null ? null : courseRepository.findById(test.getCourseId()).orElse(null);
        String normalized = level.strip().toLowerCase(Locale.ROOT);
        return courseRepository.findByPartnerId(test.getRootTenantId()).stream()
                .filter(c -> target == null || c.getProgramId() == target.getProgramId())
                .filter(c -> c.getLevel() != null && c.getLevel().strip().toLowerCase(Locale.ROOT).equals(normalized))
                .sorted(Comparator.comparing((Course c) -> c.getLevelOrder() == null ? Integer.MAX_VALUE : c.getLevelOrder())
                        .thenComparing(Course::getTitle, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .limit(5)
                .map(c -> new CourseSuggestion(c.getId(), c.getTitle(), c.getLevel(), c.getLevelOrder()))
                .toList();
    }

    private static String suggestedLevel(PlacementTest test) {
        if (test.getResultLevel() != null && !test.getResultLevel().isBlank()) return test.getResultLevel();
        AssessmentEngine.Output calc = test.getResultCalc();
        if (calc == null) return null;
        String classified = calc.classifications().values().stream()
                .map(AssessmentEngine.ClassificationResult::level)
                .filter(v -> v != null && !v.isBlank()).findFirst().orElse(null);
        if (classified != null) return classified;
        return calc.items().values().stream().map(AssessmentEngine.ItemResult::level)
                .filter(v -> v != null && !v.isBlank()).findFirst().orElse(null);
    }

    private String titleOf(Integer courseId) {
        return courseId == null ? null : courseRepository.findById(courseId).map(Course::getTitle).orElse(null);
    }
}
