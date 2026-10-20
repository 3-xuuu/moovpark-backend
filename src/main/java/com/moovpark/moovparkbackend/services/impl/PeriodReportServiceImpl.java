package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.assessment.EntryValidator;
import com.moovpark.moovparkbackend.assessment.FrameworkDefinition;
import com.moovpark.moovparkbackend.assessment.FrameworkValidator;
import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
import com.moovpark.moovparkbackend.assessment.SignatureInk;
import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.CreatePeriodReportRequest;
import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.EntryRequest;
import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.UpdatePeriodReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PeriodStatus;
import com.moovpark.moovparkbackend.models.enums.ReleaseMode;
import com.moovpark.moovparkbackend.models.enums.ReportStatus;
import com.moovpark.moovparkbackend.models.enums.RevisionAction;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.AssessmentAutoValueService;
import com.moovpark.moovparkbackend.services.AssessmentFrameworkService;
import com.moovpark.moovparkbackend.services.CustomFieldService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.services.ReportLayoutData;
import com.moovpark.moovparkbackend.services.ReportLayoutService;
import com.moovpark.moovparkbackend.services.PeriodReportService;
import com.moovpark.moovparkbackend.services.ReportInsightsService;
import com.moovpark.moovparkbackend.services.StudentScopeGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PeriodReportServiceImpl implements PeriodReportService {

    private final PeriodReportRepository reportRepository;
    private final ReportRevisionRepository revisionRepository;
    private final AcademicPeriodRepository periodRepository;
    private final ClassPeriodRepository classPeriodRepository;
    private final ClassRepository classRepository;
    private final CourseRepository courseRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final StudentClassRepository studentClassRepository;
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final ReportTemplateRepository reportTemplateRepository;
    private final AcademicProgramRepository programRepository;
    private final StudentScopeGuard studentScopeGuard;
    private final AssessmentFrameworkService frameworkService;
    private final AssessmentAutoValueService autoValueService;
    private final ReportAcknowledgementRepository acknowledgementRepository;
    private final CustomFieldService customFieldService;
    private final ReportInsightsService insightsService;
    private final AttendanceRepository attendanceRepository;
    private final ClassPeriodGraderRepository graderRepository;
    private final NotificationService notificationService;
    private final ReportLayoutService reportLayoutService;
    private final ObjectMapper objectMapper;
    private final AssessmentEngine engine = new AssessmentEngine();

    // ═════════════════════════ Soạn ═════════════════════════

    @Override
    @Transactional
    public PeriodReportDetail create(CreatePeriodReportRequest request, ReportActor actor) {
        AcademicPeriod period = gradingPeriod(request.periodId(), actor);
        ClassEntity clazz = classInScope(request.classId(), actor);
        assertClassInPeriod(clazz.getId(), period.getId());
        studentScopeGuard.assertInScope(request.studentId(), actor.rootTenantId(), actor.branchId());
        // Q12: học viên đã rút giữa kỳ vẫn có phiếu (ghi "đã nghỉ"), nên chỉ cần từng có ghi danh lớp này.
        if (studentClassRepository.findByStudentIdAndClassId(request.studentId(), clazz.getId()).isEmpty()) {
            throw new ForbiddenException("Student is not enrolled in the report class.");
        }
        Integer teacherId = resolveTeacher(request.teacherId(), clazz, actor, period.getId());
        assertTemplateInTenant(request.reportTemplateId(), actor.rootTenantId());
        if (reportRepository.findLiveByStudentClassPeriod(request.studentId(), clazz.getId(), period.getId()).isPresent()) {
            throw new IllegalStateException("This student already has a report card for this class and period.");
        }

        PeriodReport report = PeriodReport.builder()
                .rootTenantId(actor.rootTenantId())
                .periodId(period.getId())
                .classId(clazz.getId())
                .studentId(request.studentId())
                .teacherId(teacherId)
                .reportTemplateId(request.reportTemplateId())
                .level(request.level())
                .comment(request.comment())
                .results(request.results() != null ? request.results() : new ArrayList<>())
                .aiStrengths(request.aiStrengths() != null ? request.aiStrengths() : new ArrayList<>())
                .aiImprovements(request.aiImprovements() != null ? request.aiImprovements() : new ArrayList<>())
                .aiNextSteps(request.aiNextSteps() != null ? request.aiNextSteps() : new ArrayList<>())
                .status(ReportStatus.DRAFT)
                .build();
        applyAiDraftAudit(report, request.aiDraftComment(), request.comment());
        attachFramework(report, period);
        GradingScope scope = scopeOf(clazz, period.getId(), report.getFrameworkId(), actor);
        if (!scope.general()) assertOnlySubjectContent(report, request);
        if (request.entries() != null) replaceEntries(report, request.entries(), scope, actor);
        applySubjectComments(report, request.subjectComments(), scope, actor);
        calculate(report, period);
        return detailOf(reportRepository.save(report), actor);
    }

    @Override
    @Transactional
    public PeriodReportDetail update(Integer id, UpdatePeriodReportRequest request, ReportActor actor) {
        PeriodReport report = loadForWrite(id, actor);
        AcademicPeriod period = gradingPeriodOf(report);
        assertEditable(report);
        GradingScope scope = scopeOf(report, actor);
        if (!scope.general()) assertOnlySubjectContent(report, request);
        if (request.reportTemplateId() != null) {
            // L4: mẫu phải thuộc trung tâm — kiểm cả lúc sửa, không chỉ lúc tạo.
            assertTemplateInTenant(request.reportTemplateId(), actor.rootTenantId());
            report.setReportTemplateId(request.reportTemplateId());
        }
        if (request.level() != null) report.setLevel(request.level());
        if (request.comment() != null) report.setComment(request.comment());
        if (request.results() != null) report.setResults(request.results());
        if (request.aiStrengths() != null) report.setAiStrengths(request.aiStrengths());
        if (request.aiImprovements() != null) report.setAiImprovements(request.aiImprovements());
        if (request.aiNextSteps() != null) report.setAiNextSteps(request.aiNextSteps());
        if (request.aiDraftComment() != null) applyAiDraftAudit(report, request.aiDraftComment(), report.getComment());
        if (request.entries() != null) replaceEntries(report, request.entries(), scope, actor);
        applySubjectComments(report, request.subjectComments(), scope, actor);
        if (request.customFields() != null) {
            report.setCustomFields(customFieldService.normalize(report.getRootTenantId(), request.customFields()));
        }
        // Tính lại mỗi lần lưu: chuyên cần (mục AUTO) có thể đã đổi từ lần lưu trước.
        calculate(report, period);
        return detailOf(reportRepository.save(report), actor);
    }

    @Override
    @Transactional
    public void delete(Integer id, ReportActor actor) {
        PeriodReport report = loadForWrite(id, actor);
        if (!scopeOf(report, actor).general()) {
            throw new ForbiddenException("Subject teachers cannot delete a report card.");
        }
        assertNotLocked(periodOf(report));
        // Luật 2: phiếu đã từng duyệt là một phần học bạ đã phát hành — không xoá, kể cả khi đang đính chính.
        if (report.hasBeenPublished()) {
            throw new IllegalStateException("A report card that has been approved cannot be deleted.");
        }
        report.setDeletedAt(LocalDateTime.now());
        reportRepository.save(report);
    }

    // ═════════════════════════ Vòng đời ═════════════════════════

    @Override
    @Transactional
    public PeriodReportDetail submit(Integer id, ReportActor actor, SignatureInk ink) {
        PeriodReport report = loadForWrite(id, actor);
        AcademicPeriod period = gradingPeriodOf(report);
        assertEditable(report);
        if (!scopeOf(report, actor).general()) {
            throw new ForbiddenException("Only the homeroom teacher can submit the report card.");
        }
        customFieldService.populateAutomatic(report, period);
        customFieldService.assertRequiredFilled(report.getRootTenantId(), report.getCustomFields());
        if (report.getFrameworkId() != null) {
            calculate(report, period);
            assertFrameworkComplete(report);
        } else {
            boolean hasContent = (report.getComment() != null && !report.getComment().isBlank())
                    || (report.getResults() != null && !report.getResults().isEmpty());
            if (!hasContent) {
                throw new BusinessException("Add a comment or rate at least one criterion before submitting.");
            }
        }
        report.setStatus(ReportStatus.SUBMITTED);
        report.setApprovalStep(0);
        report.setSubmittedAt(LocalDateTime.now());
        report.setReturnedReason(null);
        // Nộp là hành vi ký bằng tài khoản đang xác thực. Nộp lại tạo chuỗi ký mới;
        // revision đã phát hành trước đó vẫn giữ chuỗi cũ của nó.
        report.setSignatureChain(new ArrayList<>(List.of(signature(actor, "SUBMIT", 0, ink))));
        record(report, RevisionAction.SUBMIT, 0, null, actor);
        // Kỳ không có bước duyệt: nộp là duyệt luôn.
        if (period.getApprovalSteps() == 0) {
            finalizeApproval(report, period, actor);
        }
        return detailOf(reportRepository.save(report), actor);
    }

    @Override
    @Transactional
    public PeriodReportDetail approve(Integer id, ReportActor actor, SignatureInk ink) {
        PeriodReport report = loadForReview(id, actor);
        AcademicPeriod period = gradingPeriodOf(report);
        assertSubmitted(report);
        int step = report.getApprovalStep() + 1;
        assertCanApproveStep(step, actor);

        report.setApprovalStep(step);
        List<ReportSignature> signatures = new ArrayList<>(report.getSignatureChain() == null ? List.of() : report.getSignatureChain());
        signatures.add(signature(actor, "APPROVE", step, ink));
        report.setSignatureChain(signatures);
        if (step < period.getApprovalSteps()) {
            record(report, RevisionAction.APPROVE_STEP, step, null, actor);
        } else {
            finalizeApproval(report, period, actor);
        }
        return detailOf(reportRepository.save(report));
    }

    @Override
    @Transactional
    public PeriodReportDetail returnReport(Integer id, String reason, ReportActor actor) {
        PeriodReport report = loadForReview(id, actor);
        gradingPeriodOf(report);
        assertSubmitted(report);
        // Người trả lại phải có quyền duyệt bước hiện tại — không để bước dưới trả phiếu đang ở bước trên.
        assertCanApproveStep(report.getApprovalStep() + 1, actor);
        report.setStatus(ReportStatus.RETURNED);
        report.setReturnedReason(reason.trim());
        record(report, RevisionAction.RETURN, report.getApprovalStep(), reason.trim(), actor);
        report.setApprovalStep(0);
        report.setSignatureChain(new ArrayList<>());
        PeriodReport saved = reportRepository.save(report);
        notifyReturned(saved);
        return detailOf(saved);
    }

    @Override
    @Transactional
    public PeriodReportDetail reopen(Integer id, String reason, ReportActor actor) {
        PeriodReport report = loadForReview(id, actor);
        gradingPeriodOf(report);
        if (report.getStatus() != ReportStatus.APPROVED) {
            throw new IllegalStateException("Only an approved report card can be reopened for correction.");
        }
        if (!actor.owner() && !actor.academic()) {
            throw new ForbiddenException("You cannot reopen report cards.");
        }
        // Bản đã phát hành giữ nguyên (published_revision_no không đổi): phụ huynh vẫn thấy bản cũ cho tới khi
        // phiếu được sửa, nộp và duyệt lại.
        report.setStatus(ReportStatus.RETURNED);
        report.setReturnedReason(reason.trim());
        report.setApprovalStep(0);
        record(report, RevisionAction.REOPEN, 0, reason.trim(), actor);
        report.setSignatureChain(new ArrayList<>());
        return detailOf(reportRepository.save(report));
    }

    // ═════════════════════════ Đọc ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public PeriodReportDetail get(Integer id, ReportActor actor) {
        return detailOf(loadForRead(id, actor), actor);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PeriodReportSummary> listByPeriod(Integer periodId, Integer classId, ReportActor actor) {
        findPeriod(periodId, actor.rootTenantId());
        List<PeriodReport> reports = reportRepository.findLiveByPeriod(periodId, classId);
        return summariesOf(reports.stream().filter(r -> visibleTo(r, actor)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PeriodReportSummary> listByTeacher(ReportActor actor) {
        if (!actor.isTeacher()) throw new ForbiddenException("Only teachers have a personal report list.");
        Map<Integer, PeriodReport> mine = new LinkedHashMap<>();
        reportRepository.findLiveByTeacher(actor.teacherId(), actor.rootTenantId()).forEach(r -> mine.put(r.getId(), r));
        // Giáo viên môn thấy cả phiếu của các lớp được giao (phiếu đứng tên giáo viên chủ nhiệm).
        Set<String> seen = new HashSet<>();
        for (ClassPeriodGrader g : graderRepository.findByTeacherId(actor.teacherId())) {
            if (!seen.add(g.getClassId() + "|" + g.getPeriodId())) continue;
            reportRepository.findLiveByPeriod(g.getPeriodId(), g.getClassId()).stream()
                    .filter(r -> actor.rootTenantId().equals(r.getRootTenantId()))
                    .forEach(r -> mine.putIfAbsent(r.getId(), r));
        }
        return summariesOf(new ArrayList<>(mine.values()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<GradingScopeInfo> gradingScopes(ReportActor actor) {
        if (!actor.isTeacher()) throw new ForbiddenException("Only teachers have grading scopes.");
        Integer me = actor.teacherId();
        Map<String, GradingScopeInfo> out = new LinkedHashMap<>();
        Map<Integer, AcademicPeriod> grading = new HashMap<>();
        Function<Integer, AcademicPeriod> gradingPeriod = pid -> grading.computeIfAbsent(pid,
                k -> periodRepository.findByIdAndRootTenantId(k, actor.rootTenantId())
                        .filter(p -> p.getStatus() == PeriodStatus.GRADING).orElse(null));
        for (ClassEntity c : classRepository.findByTeacherId(me)) {
            for (ClassPeriod cp : classPeriodRepository.findByClassId(c.getId())) {
                AcademicPeriod p = gradingPeriod.apply(cp.getPeriodId());
                if (p == null) continue;
                out.put(c.getId() + "|" + p.getId(), new GradingScopeInfo(p.getId(), p.getNameI18n(), c.getId(), c.getClassName(), "MAIN", null));
            }
        }
        Map<String, List<String>> subjects = new LinkedHashMap<>();
        for (ClassPeriodGrader g : graderRepository.findByTeacherId(me)) {
            if (gradingPeriod.apply(g.getPeriodId()) == null) continue;
            subjects.computeIfAbsent(g.getClassId() + "|" + g.getPeriodId(), k -> new ArrayList<>()).add(g.getItemCode());
        }
        for (Map.Entry<String, List<String>> e : subjects.entrySet()) {
            if (out.containsKey(e.getKey())) continue;
            String[] ids = e.getKey().split("\\|");
            AcademicPeriod p = grading.get(Integer.valueOf(ids[1]));
            ClassEntity c = classRepository.findById(Integer.valueOf(ids[0])).orElse(null);
            if (c == null) continue;
            out.put(e.getKey(), new GradingScopeInfo(p.getId(), p.getNameI18n(), c.getId(), c.getClassName(), "SUBJECT",
                    e.getValue().stream().sorted().toList()));
        }
        return new ArrayList<>(out.values());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RevisionResponse> revisions(Integer id, ReportActor actor) {
        PeriodReport report = loadForRead(id, actor);
        return revisionRepository.findByReportIdOrderByRevisionNoDesc(report.getId()).stream()
                .map(rev -> new RevisionResponse(rev.getRevisionNo(), rev.getAction(), rev.getApprovalStep(),
                        rev.getReason(), rev.getActorUserId(), rev.getCreatedAt(),
                        rev.getContent().getComment(), rev.getContent().getResults(), rev.getContent().getFrameworkResults(),
                        rev.getSignatureChain(), rev.getContentHash(), rev.getVerificationCode()))
                .toList();
    }

    // ═════════════════════════ Hàng loạt ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public ReportGrid grid(Integer periodId, Integer classId, ReportActor actor) {
        AcademicPeriod period = findPeriod(periodId, actor.rootTenantId());
        ClassEntity clazz = classInScope(classId, actor);
        ClassPeriod classPeriod = classPeriodRepository.findByClassIdAndPeriodId(classId, periodId)
                .orElseThrow(() -> new BusinessException("This class does not belong to the period."));
        if (classPeriod.getFrameworkId() == null) {
            throw new BusinessException("NO_FRAMEWORK", "This class has no assessment framework for the period.");
        }
        var framework = frameworkService.get(actor.rootTenantId(), classPeriod.getFrameworkId());

        GradingScope scope = scopeOf(clazz, periodId, classPeriod.getFrameworkId(), actor);
        FrameworkDefinition.Definition definition = frameworkService.usableDefinition(actor.rootTenantId(), classPeriod.getFrameworkId());
        Map<Integer, PeriodReport> reportByStudent = new HashMap<>();
        Set<Integer> hiddenStudents = new HashSet<>();   // đã có phiếu nhưng người gọi không thấy: không tạo trùng được
        for (PeriodReport r : reportRepository.findLiveByPeriod(periodId, classId)) {
            if (visibleTo(r, actor)) reportByStudent.put(r.getStudentId(), r);
            else hiddenStudents.add(r.getStudentId());
        }
        boolean mayGrade = scope.itemCodes() == null || !scope.itemCodes().isEmpty();
        List<StudentClass> enrollments = studentClassRepository.findByClassId(classId);
        Map<Integer, Student> students = byId(studentRepository.findAllById(
                enrollments.stream().map(StudentClass::getStudentId).collect(Collectors.toSet())), Student::getId);
        boolean periodOpen = period.getStatus() == PeriodStatus.GRADING;

        List<GridRow> rows = new ArrayList<>();
        for (StudentClass sc : enrollments) {
            PeriodReport r = reportByStudent.get(sc.getStudentId());
            if (sc.isWithdrawn() && r == null) continue;
            Student s = students.get(sc.getStudentId());
            boolean editable = periodOpen && mayGrade
                    && (r == null ? !hiddenStudents.contains(sc.getStudentId()) : r.getStatus().isEditable());
            rows.add(new GridRow(sc.getStudentId(), s == null ? null : s.getFullName(), sc.getStatus().name(),
                    r == null ? null : r.getId(), r == null ? null : r.getStatus(),
                    r == null ? null : r.getComment(),
                    r == null || r.getFrameworkEntries() == null ? List.of() : r.getFrameworkEntries(),
                    r == null ? null : r.getFrameworkResults(),
                    r == null ? null : r.getReturnedReason(), editable,
                    r == null || r.getSubjectComments() == null ? Map.of() : r.getSubjectComments(),
                    r == null ? List.of() : partsOf(r, definition)));
        }
        rows.sort(Comparator.comparing(GridRow::studentName, Comparator.nullsLast(String::compareToIgnoreCase)));
        return new ReportGrid(periodId, classId, clazz.getClassName(), period.getStatus().name(),
                framework.id(), framework.name(), framework.definition(), rows,
                scope.subject() ? "SUBJECT" : "MAIN", editableCodes(scope), gradersOf(classId, periodId));
    }

    @Override
    @Transactional
    public DraftsResult createDrafts(Integer periodId, Integer classId, ReportActor actor) {
        AcademicPeriod period = gradingPeriod(periodId, actor);
        ClassEntity clazz = classInScope(classId, actor);
        assertClassInPeriod(classId, periodId);
        Integer teacherId = resolveTeacher(null, clazz, actor, period.getId());
        int created = 0, existing = 0;
        for (StudentClass enrollment : studentClassRepository.findByClassId(classId)) {
            if (enrollment.isWithdrawn()) continue;
            if (reportRepository.findLiveByStudentClassPeriod(enrollment.getStudentId(), classId, periodId).isPresent()) {
                existing++;
                continue;
            }
            PeriodReport draft = PeriodReport.builder()
                    .rootTenantId(actor.rootTenantId())
                    .periodId(period.getId())
                    .classId(classId)
                    .studentId(enrollment.getStudentId())
                    .teacherId(teacherId)
                    .build();
            attachFramework(draft, period);
            calculate(draft, period);
            reportRepository.save(draft);
            created++;
        }
        return new DraftsResult(created, existing);
    }

    @Override
    @Transactional
    public ReleaseResult releasePeriod(Integer periodId, ReportActor actor) {
        AcademicPeriod period = findPeriod(periodId, actor.rootTenantId());
        if (!actor.owner() && !actor.academic()) {
            throw new ForbiddenException("You cannot release report cards.");
        }
        if (period.getReleaseMode() != ReleaseMode.MANUAL_BULK) {
            throw new BusinessException("This period releases report cards automatically.");
        }
        LocalDateTime now = LocalDateTime.now();
        int released = 0;
        for (PeriodReport report : reportRepository.findApprovedUnreleasedByPeriod(periodId)) {
            if (!visibleTo(report, actor)) continue;
            report.setReleasedAt(now);
            record(report, RevisionAction.RELEASE, report.getApprovalStep(), null, actor);
            reportRepository.save(report);
            released++;
        }
        return new ReleaseResult(released);
    }

    @Override
    @Transactional(readOnly = true)
    public PreviousReport previousPublished(Integer studentId, Integer classId, Integer periodId, ReportActor actor) {
        AcademicPeriod period = findPeriod(periodId, actor.rootTenantId());
        classInScope(classId, actor);
        studentScopeGuard.assertInScope(studentId, actor.rootTenantId(), actor.branchId());
        // Dựng một phiếu tạm chỉ để mang (học viên, lớp, kỳ) vào bộ chọn "kỳ trước"; không lưu.
        PeriodReport probe = PeriodReport.builder().rootTenantId(actor.rootTenantId()).periodId(periodId)
                .classId(classId).studentId(studentId).build();
        return findPrevious(probe, period)
                .map(prev -> new PreviousReport(prev.content().getComment(),
                        scoresOf(prev.content().getReportTemplateId(), prev.report().getRootTenantId(),
                                prev.content().getResults())))
                .orElse(null);
    }

    // ═════════════════════════ Phụ huynh ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<ReleasedPeriodReport> releasedForStudents(List<Integer> studentIds, Integer rootTenantId, Integer parentId) {
        if (studentIds == null || studentIds.isEmpty()) return List.of();
        List<PeriodReport> reports = reportRepository.findReleasedForStudents(studentIds, rootTenantId, LocalDateTime.now());
        return releasedViews(reports, parentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ReleasedPeriodReport releasedById(Integer id, Integer parentId) {
        return releasedViews(List.of(releasedReport(id)), parentId).get(0);
    }

    @Override
    @Transactional
    public ReleasedPeriodReport acknowledge(Integer id, Integer parentId) {
        PeriodReport report = releasedReport(id);
        if (!acknowledgementRepository.existsByReportIdAndRevisionNoAndParentId(id, report.getPublishedRevisionNo(), parentId)) {
            acknowledgementRepository.save(ReportAcknowledgement.builder()
                    .reportId(id).revisionNo(report.getPublishedRevisionNo()).parentId(parentId).build());
        }
        return releasedViews(List.of(report), parentId).get(0);
    }

    /** 404 chứ không 403: phiếu chưa phát hành coi như chưa tồn tại với phụ huynh. */
    private PeriodReport releasedReport(Integer id) {
        return reportRepository.findLiveById(id)
                .filter(r -> r.isReleasedAt(LocalDateTime.now()))
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProgressClass> progress(Integer periodId, ReportActor actor) {
        findPeriod(periodId, actor.rootTenantId());
        if (actor.isTeacher()) throw new ForbiddenException("Teachers cannot see the progress of whole periods.");
        List<ClassPeriod> classPeriods = classPeriodRepository.findByPeriodId(periodId);
        Map<Integer, ClassEntity> classes = byId(classRepository.findAllById(
                classPeriods.stream().map(ClassPeriod::getClassId).toList()), ClassEntity::getId);
        List<PeriodReport> reports = reportRepository.findLiveByPeriod(periodId, null).stream()
                .filter(r -> visibleTo(r, actor)).toList();
        Set<String> acked = acknowledgementRepository.findByReportIdIn(reports.stream().map(PeriodReport::getId).toList()).stream()
                .map(a -> a.getReportId() + "|" + a.getRevisionNo()).collect(Collectors.toSet());
        LocalDateTime now = LocalDateTime.now();

        List<ProgressClass> out = new ArrayList<>();
        for (ClassPeriod cp : classPeriods) {
            ClassEntity clazz = classes.get(cp.getClassId());
            if (clazz == null || (actor.branchId() != null && !actor.branchId().equals(clazz.getPartnerId()))) continue;
            List<PeriodReport> mine = reports.stream().filter(r -> r.getClassId().equals(cp.getClassId())).toList();
            int students = studentClassRepository.countActiveByClassId(cp.getClassId());
            out.add(new ProgressClass(cp.getClassId(), clazz.getClassName(), cp.getFrameworkId(), students,
                    Math.max(0, students - mine.size()),
                    (int) mine.stream().filter(r -> r.getStatus() == ReportStatus.DRAFT).count(),
                    (int) mine.stream().filter(r -> r.getStatus() == ReportStatus.SUBMITTED).count(),
                    (int) mine.stream().filter(r -> r.getStatus() == ReportStatus.RETURNED).count(),
                    (int) mine.stream().filter(r -> r.getStatus() == ReportStatus.APPROVED).count(),
                    (int) mine.stream().filter(r -> r.isReleasedAt(now)).count(),
                    (int) mine.stream().filter(PeriodReport::isNotReleased).count(),
                    (int) mine.stream().filter(r -> r.getPublishedRevisionNo() != null
                            && acked.contains(r.getId() + "|" + r.getPublishedRevisionNo())).count()));
        }
        out.sort(Comparator.comparing(ProgressClass::className, Comparator.nullsLast(String::compareToIgnoreCase)));
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public Integer studentIdOf(Integer id) {
        return reportRepository.findLiveById(id)
                .map(PeriodReport::getStudentId)
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public Integer classIdOf(Integer id) {
        return reportRepository.findById(id).filter(r -> r.getDeletedAt() == null).map(PeriodReport::getClassId)
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
    }

    // ═════════════════════════ PDF ═════════════════════════

    @Override
    @Transactional(readOnly = true)
    public ReportDetail pdfView(Integer id, ReportActor actor, String lang) {
        PeriodReport r = loadForRead(id, actor);
        return legacyDetail(r, liveContent(r), r.getStatus().name(), lang);
    }

    @Override
    @Transactional(readOnly = true)
    public ReportDetail pdfViewReleased(Integer id, String lang) {
        PeriodReport r = reportRepository.findLiveById(id)
                .filter(rep -> rep.isReleasedAt(LocalDateTime.now()))
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
        ReportRevision snapshot = revisionRepository.findByReportIdAndRevisionNo(r.getId(), r.getPublishedRevisionNo())
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
        return legacyDetail(r, snapshot.getContent(), ReportStatus.APPROVED.name(), lang);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiCriterion> aiCriteria(Integer studentId, Integer classId, Integer periodId, ReportActor actor) {
        PeriodReport r = reportRepository.findLiveByStudentClassPeriod(studentId, classId, periodId).orElse(null);
        if (r == null || !r.getRootTenantId().equals(actor.rootTenantId()) || r.getFrameworkId() == null || r.getFrameworkResults() == null) {
            return List.of();
        }
        FrameworkDefinition.Definition definition = frameworkService.usableDefinition(r.getRootTenantId(), r.getFrameworkId());
        AssessmentEngine.Output out = r.getFrameworkResults();
        List<AiCriterion> rows = new ArrayList<>();
        for (FrameworkDefinition.Item top : definition.items()) {
            String section = pick(top.name(), null) == null ? top.code() : pick(top.name(), null);
            aiCriteriaOf(definition, top.children().isEmpty() ? List.of(top) : top.children(), out, section, rows);
        }
        for (FrameworkDefinition.Classification set : definition.classifications()) {
            AssessmentEngine.ClassificationResult result = out.classifications().get(set.code());
            if (result == null) continue;
            String label = pick(result.label(), null);
            rows.add(new AiCriterion("Classification", pick(set.label(), null) == null ? set.code() : pick(set.label(), null),
                    "TEXT", label == null ? result.level() : label, null));
        }
        return rows;
    }

    private void aiCriteriaOf(FrameworkDefinition.Definition definition, List<FrameworkDefinition.Item> items, AssessmentEngine.Output out,
                              String section, List<AiCriterion> rows) {
        for (FrameworkDefinition.Item item : items) {
            if (item.type() == FrameworkDefinition.ItemType.COMMENT) continue;
            AssessmentEngine.ItemResult result = out.items().get(item.code());
            if (result != null && result.status() == AssessmentEngine.Status.COMPLETE) {
                FrameworkDefinition.Scale scale = item.scale() == null ? null : definition.scale(item.scale()).orElse(null);
                FrameworkDefinition.Level level = scale == null || result.level() == null ? null : scale.level(result.level()).orElse(null);
                String levelText = level == null ? result.level()
                        : (pick(level.label(), null) != null ? pick(level.label(), null) : level.code());
                boolean levelOnly = item.inputMode() == FrameworkDefinition.InputMode.LEVEL || item.inputMode() == FrameworkDefinition.InputMode.CHECK;
                String label = pick(item.name(), null) == null ? item.code() : pick(item.name(), null);
                if (result.score() != null && !levelOnly) {
                    Integer max = scale == null || scale.max() == null ? null : scale.max().setScale(0, java.math.RoundingMode.HALF_UP).intValue();
                    rows.add(new AiCriterion(section, label, "SCALE", result.score().stripTrailingZeros().toPlainString(), max));
                } else if (levelText != null) {
                    rows.add(new AiCriterion(section, label, "TEXT", levelText, null));
                }
            }
            if (!item.children().isEmpty()) aiCriteriaOf(definition, item.children(), out, section, rows);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReportLayoutData layoutView(Integer id, ReportActor actor, String lang) {
        PeriodReport r = loadForRead(id, actor);
        return layoutData(r, liveContent(r), lang, r.getSignatureChain(), null, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public ReportLayoutData layoutViewReleased(Integer id, String lang) {
        PeriodReport r = reportRepository.findLiveById(id)
                .filter(rep -> rep.isReleasedAt(LocalDateTime.now()))
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
        return publishedLayoutData(r, lang);
    }

    @Override
    @Transactional(readOnly = true)
    public ReportLayoutData layoutViewPublished(Integer id, ReportActor actor, String lang) {
        return publishedLayoutData(loadForRead(id, actor), lang);
    }

    private ReportLayoutData publishedLayoutData(PeriodReport r, String lang) {
        if (r.getPublishedRevisionNo() == null) {
            throw new ResourceNotFoundException("Published report card not found: " + r.getId());
        }
        ReportRevision snapshot = revisionRepository.findByReportIdAndRevisionNo(r.getId(), r.getPublishedRevisionNo())
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + r.getId()));
        return layoutData(r, snapshot.getContent(), lang, snapshot.getSignatureChain(),
                snapshot.getRevisionNo(), snapshot.getContentHash(), snapshot.getVerificationCode());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LayoutDocument> publishedLayout(Integer id) {
        PeriodReport r = reportRepository.findLiveById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
        if (r.getPublishedRevisionNo() == null) return Optional.empty();
        ReportRevision snapshot = revisionRepository.findByReportIdAndRevisionNo(r.getId(), r.getPublishedRevisionNo())
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
        return snapshot.getLayoutSnapshot() == null || snapshot.getLayoutSnapshot().isBlank()
                ? Optional.empty() : Optional.of(reportLayoutService.readSnapshot(snapshot.getLayoutSnapshot()));
    }

    /**
     * Dữ liệu phiếu cho renderer layout. Nhãn giữ bản đồ đa ngôn ngữ (để in song ngữ); giá trị định dạng theo {@code lang} (ngôn ngữ
     * chính). Phiếu theo mẫu cũ (không khung) đưa các dòng kết quả cũ vào bảng điểm.
     */
    private ReportLayoutData layoutData(PeriodReport r, ReportRevision.Content c, String lang,
                                        List<ReportSignature> signatures, Integer revisionNo,
                                        String contentHash, String verificationCode) {
        AcademicPeriod period = periodOf(r);
        ClassEntity clazz = classRepository.findById(r.getClassId()).orElse(null);
        Student student = studentRepository.findById(r.getStudentId()).orElse(null);
        Teacher teacher = r.getTeacherId() == null ? null : teacherRepository.findById(r.getTeacherId()).orElse(null);
        Integer programId = programOfClass(r.getClassId());
        String programName = programId == null ? null : programRepository.findById(programId).map(AcademicProgram::getName).orElse(null);
        String center = partnerRepository.findById(r.getRootTenantId()).map(Partner::getName).orElse(null);

        List<ReportLayoutData.Row> items = new ArrayList<>();
        List<ReportLayoutData.Row> classifications = new ArrayList<>();
        // Thang xếp mức có mặt trong phiếu, theo thứ tự xuất hiện → bảng chú giải mức (mã, màu, khoảng điểm) in đầu bảng điểm.
        Map<String, FrameworkDefinition.Scale> usedScales = new java.util.LinkedHashMap<>();
        ReportInsightsService.Batch batch = insightsService.batch();
        ReportInsightsService.Insights insights = insightsService.insights(r, c,
                c.getFrameworkId() == null ? null : comparisonFor(r, period, c.getFrameworkId(), batch), batch);
        if (c.getFrameworkId() != null && c.getFrameworkResults() != null) {
            FrameworkDefinition.Definition definition = frameworkService.usableDefinition(r.getRootTenantId(), c.getFrameworkId());
            layoutItems(definition, definition.items(), c.getFrameworkResults(), lang, 0, items, insights.classAverage(),
                    subjectNotes(r, c), usedScales);
            for (FrameworkDefinition.Classification set : definition.classifications()) {
                AssessmentEngine.ClassificationResult result = c.getFrameworkResults().classifications().get(set.code());
                if (result == null) continue;
                String label = pick(result.label(), lang);
                classifications.add(new ReportLayoutData.Row(0, set.label() == null ? Map.of("en", set.code()) : set.label(),
                        label == null ? result.level() : label));
            }
        } else if (c.getResults() != null) {
            for (Report.ReportDetailInfo info : c.getResults()) {
                items.add(new ReportLayoutData.Row(0, Map.of("en", info.getLabel() == null ? "" : info.getLabel()),
                        info.getValue() == null ? "—" : info.getValue()));
            }
        }
        List<ReportLayoutData.Row> custom = new ArrayList<>();
        for (CustomFieldDef def : customFieldService.definitionsWithValues(r.getRootTenantId(), c.getCustomFields())) {
            custom.add(new ReportLayoutData.Row(0, def.getLabel(), customFieldService.displayValue(def, c.getCustomFields().get(def.getCode()), lang)));
        }
        return new ReportLayoutData(center, student == null ? null : student.getFullName(), clazz == null ? null : clazz.getClassName(),
                programName, teacher == null ? null : teacher.getFullName(), period.getNameI18n(), c.getLevel(), c.getComment(),
                items, classifications, custom, c.getAiStrengths(), c.getAiImprovements(), c.getAiNextSteps(),
                r.getReleasedAt() == null ? null : r.getReleasedAt().toLocalDate(),
                insights.radar().stream().map(a -> new ReportLayoutData.Axis(a.label(), a.value(), a.previous(), a.classAverage())).toList(),
                insights.progress().stream().map(p -> new ReportLayoutData.ProgressPoint(p.period(), p.value())).toList(),
                c.getAttendance() != null
                        ? new ReportLayoutData.Attendance(c.getAttendance().getPresent(), c.getAttendance().getAbsent(),
                                c.getAttendance().getExcused())
                        : attendanceOf(r, period),
                insights.classSize(), insights.rank(), insights.previousKind(),
                signatures, revisionNo, contentHash, verificationCode,
                student == null ? null : student.getDateOfBirth(), legendOf(usedScales.values(), lang));
    }

    /** Bảng chú giải: mỗi thang xếp mức đã dùng một bảng; thang số thuần (không có mức) không cần chú giải. */
    private static List<ReportLayoutData.Legend> legendOf(java.util.Collection<FrameworkDefinition.Scale> scales, String lang) {
        List<ReportLayoutData.Legend> legend = new ArrayList<>();
        for (FrameworkDefinition.Scale scale : scales) {
            if (scale.levels().isEmpty()) continue;
            List<ReportLayoutData.LegendLevel> levels = scale.levels().stream()
                    .map(l -> new ReportLayoutData.LegendLevel(l.code(),
                            l.label() != null && !l.label().isEmpty() ? l.label() : l.shortLabel() == null ? Map.of() : l.shortLabel(),
                            safeColor(l.color()), rangeText(l.rangeMin(), l.rangeMax())))
                    .toList();
            legend.add(new ReportLayoutData.Legend(scale.name() == null ? Map.of() : scale.name(), levels));
        }
        return legend;
    }

    private static String rangeText(java.math.BigDecimal min, java.math.BigDecimal max) {
        if (min == null && max == null) return null;
        String low = min == null ? "" : min.stripTrailingZeros().toPlainString();
        String high = max == null ? "" : max.stripTrailingZeros().toPlainString();
        return low + " → " + high;
    }

    /** Màu mức do người dùng nhập vào khung; chỉ nhận {@code #rrggbb} vì màu được chèn thẳng vào CSS của PDF. */
    private static String safeColor(String color) {
        return color != null && color.matches("#[0-9a-fA-F]{6}") ? color : null;
    }

    /** Số buổi có mặt / vắng / có phép của học viên trong lớp, trong ngày bắt đầu → kết thúc của kỳ; null khi chưa có buổi nào. */
    private ReportLayoutData.Attendance attendanceOf(PeriodReport r, AcademicPeriod period) {
        long present = 0, absent = 0, excused = 0;
        for (var row : attendanceRepository.aggregateByStudentAndClassInRange(r.getStudentId(), r.getClassId(),
                period.getStartDate(), period.getEndDate())) {
            switch (row.getStatus()) {
                case PRESENT, LATE -> present += row.getTotal();
                case ABSENT -> absent += row.getTotal();
                case LEAVE_APPROVED, LEAVE_REQUESTED -> excused += row.getTotal();
            }
        }
        return present + absent + excused == 0 ? null : new ReportLayoutData.Attendance((int) present, (int) absent, (int) excused);
    }

    /**
     * Mốc so sánh của radar: kết quả khung của bản đã phát hành kỳ trước (chỉ khi cùng dòng khung với phiếu đang xem); chưa có kỳ
     * trước thì lấy kiểm tra đầu vào đã chấm theo khung cùng dòng; không có gì thì null.
     */
    private ReportInsightsService.Comparison comparisonFor(PeriodReport current, AcademicPeriod period, Integer frameworkId,
                                                           ReportInsightsService.Batch batch) {
        return findPrevious(current, period)
                .filter(prev -> prev.content().getFrameworkResults() != null
                        && insightsService.sameLineage(current.getRootTenantId(), frameworkId, prev.content().getFrameworkId(), batch))
                .map(prev -> new ReportInsightsService.Comparison(prev.content().getFrameworkResults(), "PERIOD"))
                .orElseGet(() -> insightsService.placementBaseline(current, frameworkId, batch));
    }

    private void layoutItems(FrameworkDefinition.Definition definition, List<FrameworkDefinition.Item> items, AssessmentEngine.Output out,
                             String lang, int depth, List<ReportLayoutData.Row> rows, Map<String, java.math.BigDecimal> averages,
                             Map<String, String[]> notes, Map<String, FrameworkDefinition.Scale> usedScales) {
        for (FrameworkDefinition.Item item : items) {
            if (item.type() == FrameworkDefinition.ItemType.COMMENT) continue;
            AssessmentEngine.ItemResult result = out.items().get(item.code());
            FrameworkDefinition.Scale scale = item.scale() == null ? null : definition.scale(item.scale()).orElse(null);
            FrameworkDefinition.Level level = scale == null || result == null || result.level() == null ? null
                    : scale.level(result.level()).orElse(null);
            if (scale != null && !scale.levels().isEmpty()) usedScales.putIfAbsent(scale.code(), scale);
            boolean complete = result != null && result.status() == AssessmentEngine.Status.COMPLETE;
            rows.add(new ReportLayoutData.Row(depth, item.name() == null || item.name().isEmpty() ? Map.of("en", item.code()) : item.name(),
                    valueText(definition, item, result, lang), averageText(averages, item.code(), lang),
                    complete && level != null ? safeColor(level.color()) : null, false));
            String[] note = depth == 0 ? notes.get(item.code()) : null;
            if (note != null) rows.add(new ReportLayoutData.Row(1, Map.of("en", note[0]), note[1], null, null, true));
            layoutItems(definition, item.children(), out, lang, depth + 1, rows, averages, notes, usedScales);
        }
    }

    /**
     * Môn (mục cấp 1) → [giáo viên môn hoặc rỗng, nhận xét môn] của bản chụp đang in; chỉ môn có giáo viên được gán hoặc có nhận xét.
     * Bảng điểm in thêm một dòng thụt dưới môn đó (renderer cũ lẫn renderer theo layout dùng chung dạng dòng này).
     */
    private Map<String, String[]> subjectNotes(PeriodReport r, ReportRevision.Content c) {
        Map<String, String> comments = c.getSubjectComments() == null ? Map.of() : c.getSubjectComments();
        Map<String, String[]> out = new HashMap<>();
        for (GraderInfo g : gradersOf(r.getClassId(), r.getPeriodId())) {
            out.put(g.itemCode(), new String[] {g.teacherName() == null ? "" : g.teacherName(), comments.getOrDefault(g.itemCode(), "")});
        }
        comments.forEach((code, text) -> out.merge(code, new String[] {"", text}, (old, fresh) -> old));
        out.values().removeIf(v -> v[0].isBlank() && v[1].isBlank());
        return out;
    }

    private static String averageText(Map<String, java.math.BigDecimal> averages, String code, String lang) {
        if (averages == null || averages.get(code) == null) return null;
        java.text.NumberFormat format = java.text.NumberFormat.getNumberInstance(
                java.util.Locale.forLanguageTag(lang == null || lang.isBlank() ? "en" : lang));
        format.setMaximumFractionDigits(2);
        return format.format(averages.get(code));
    }

    /**
     * Phiếu kỳ → {@link ReportDetail} của renderer PDF cũ: kỳ đóng vai "term", không có ngày buổi học. Renderer được thay
     * bằng bộ dựng theo layout ở H3; tới lúc đó dùng lại để học bạ in được ngay.
     */
    private ReportDetail legacyDetail(PeriodReport r, ReportRevision.Content c, String status, String lang) {
        AcademicPeriod period = periodOf(r);
        ClassEntity clazz = classRepository.findById(r.getClassId()).orElse(null);
        Student student = studentRepository.findById(r.getStudentId()).orElse(null);
        Teacher teacher = r.getTeacherId() == null ? null : teacherRepository.findById(r.getTeacherId()).orElse(null);
        Integer programId = programOfClass(r.getClassId());
        String programName = programId == null ? null
                : programRepository.findById(programId).map(AcademicProgram::getName).orElse(null);
        return new ReportDetail(r.getId(), r.getClassId(), clazz == null ? null : clazz.getClassName(),
                programId, programName, r.getStudentId(), student == null ? null : student.getFullName(),
                r.getTeacherId(), teacher == null ? null : teacher.getFullName(),
                c.getReportTemplateId(), c.getLevel(), "TERM", pick(period.getNameI18n(), lang),
                c.getComment(), null, rowsOf(r, c, lang), null, r.getCreatedAt(), r.getUpdatedAt(), status,
                c.isAiDraftUsed(), c.getAiDraftEditRatio(), r.getApprovedAt(), r.getApprovedByUserId(),
                c.getAiStrengths(), c.getAiImprovements(), c.getAiNextSteps(),
                scoresOf(c.getReportTemplateId(), r.getRootTenantId(), c.getResults()),
                previousScores(r, period));
    }

    /**
     * Các dòng "tiêu chí — giá trị" cho renderer PDF cũ. Phiếu theo khung: mỗi mục là một dòng (thụt theo tầng) với điểm + mức do
     * engine tính, kèm xếp loại; renderer theo layout khối ở H3 sẽ thay cách này. Phiếu theo mẫu cũ: giữ nguyên kết quả cũ.
     */
    private List<Report.ReportDetailInfo> rowsOf(PeriodReport r, ReportRevision.Content c, String lang) {
        List<Report.ReportDetailInfo> rows = new ArrayList<>(baseRowsOf(r, c, lang));
        // Trường tuỳ biến (V67) in sau các tiêu chí, theo thứ tự trung tâm định nghĩa.
        for (String[] extra : customFieldService.rows(r.getRootTenantId(), c.getCustomFields(), lang)) rows.add(row(extra[0], extra[1]));
        return rows;
    }

    private List<Report.ReportDetailInfo> baseRowsOf(PeriodReport r, ReportRevision.Content c, String lang) {
        if (c.getFrameworkId() == null || c.getFrameworkResults() == null) return c.getResults();
        FrameworkDefinition.Definition definition = frameworkService.usableDefinition(r.getRootTenantId(), c.getFrameworkId());
        List<Report.ReportDetailInfo> rows = new ArrayList<>();
        frameworkRows(definition, definition.items(), c.getFrameworkResults(), lang, 0, rows, subjectNotes(r, c));
        for (FrameworkDefinition.Classification set : definition.classifications()) {
            AssessmentEngine.ClassificationResult result = c.getFrameworkResults().classifications().get(set.code());
            if (result == null) continue;
            String label = pick(result.label(), lang);
            rows.add(row(pick(set.label(), lang) == null ? set.code() : pick(set.label(), lang), label == null ? result.level() : label));
        }
        return rows;
    }

    private void frameworkRows(FrameworkDefinition.Definition definition, List<FrameworkDefinition.Item> items,
                               AssessmentEngine.Output out, String lang, int depth, List<Report.ReportDetailInfo> rows,
                               Map<String, String[]> notes) {
        for (FrameworkDefinition.Item item : items) {
            if (item.type() == FrameworkDefinition.ItemType.COMMENT) continue;
            AssessmentEngine.ItemResult result = out.items().get(item.code());
            String name = pick(item.name(), lang) == null ? item.code() : pick(item.name(), lang);
            rows.add(row("  ".repeat(depth) + name, valueText(definition, item, result, lang)));
            String[] note = depth == 0 ? notes.get(item.code()) : null;
            if (note != null) rows.add(row("    " + note[0], note[1]));
            frameworkRows(definition, item.children(), out, lang, depth + 1, rows, notes);
        }
    }

    private static String valueText(FrameworkDefinition.Definition definition, FrameworkDefinition.Item item,
                                    AssessmentEngine.ItemResult result, String lang) {
        if (result == null || result.status() != AssessmentEngine.Status.COMPLETE) return "—";
        FrameworkDefinition.Scale scale = item.scale() == null ? null : definition.scale(item.scale()).orElse(null);
        FrameworkDefinition.Level level = scale == null || result.level() == null ? null : scale.level(result.level()).orElse(null);
        String levelText = level == null ? result.level()
                : (pick(level.shortLabel(), lang) != null ? pick(level.shortLabel(), lang)
                : pick(level.label(), lang) != null ? pick(level.label(), lang) : level.code());
        boolean levelOnly = item.inputMode() == FrameworkDefinition.InputMode.LEVEL || item.inputMode() == FrameworkDefinition.InputMode.CHECK;
        String scoreText = result.score() == null || levelOnly ? null : result.score().stripTrailingZeros().toPlainString();
        if (scoreText != null && levelText != null) return scoreText + " · " + levelText;
        return scoreText != null ? scoreText : levelText != null ? levelText : "—";
    }

    private static Report.ReportDetailInfo row(String label, String value) {
        Report.ReportDetailInfo info = new Report.ReportDetailInfo();
        info.setLabel(label);
        info.setValue(value);
        return info;
    }

    /** Nhãn theo ngôn ngữ; thiếu thì lấy nhãn tiếng Anh rồi nhãn đầu tiên. */
    private static String pick(Map<String, String> labels, String lang) {
        if (labels == null || labels.isEmpty()) return null;
        if (lang != null && labels.get(lang) != null) return labels.get(lang);
        if (labels.get("en") != null) return labels.get("en");
        return labels.values().iterator().next();
    }

    // ═════════════════════════ Chuyển trạng thái ═════════════════════════

    /** Duyệt bước cuối: ghi revision APPROVE, đặt nó làm bản đã phát hành, tính ngày công bố. */
    private void finalizeApproval(PeriodReport report, AcademicPeriod period, ReportActor actor) {
        LocalDateTime now = LocalDateTime.now();
        report.setStatus(ReportStatus.APPROVED);
        report.setApprovalStep(period.getApprovalSteps());
        report.setApprovedAt(now);
        report.setApprovedByUserId(actor.userId());
        report.setReturnedReason(null);
        ReportRevision revision = record(report, RevisionAction.APPROVE, period.getApprovalSteps(), null, actor);
        report.setPublishedRevisionNo(revision.getRevisionNo());
        // Đã từng công bố thì giữ ngày cũ: bản mới thay bản cũ ngay, phụ huynh không bị "mất phiếu" giữa chừng.
        if (report.getReleasedAt() == null) {
            report.setReleasedAt(switch (period.getReleaseMode()) {
                case ON_APPROVE -> now;
                case SCHEDULED_DATE -> period.getReleaseAt() == null || !period.getReleaseAt().isAfter(now)
                        ? now : period.getReleaseAt();
                case MANUAL_BULK -> null;
            });
        }
    }

    /** Ghi một revision với nội dung đầy đủ hiện tại của phiếu và tăng bộ đếm. */
    private ReportRevision record(PeriodReport report, RevisionAction action, Integer step, String reason,
                                  ReportActor actor) {
        int revisionNo = report.getCurrentRevision() + 1;
        report.setCurrentRevision(revisionNo);
        if (report.getId() == null) reportRepository.saveAndFlush(report);
        ReportRevision.Content content = liveContent(report);
        if (action == RevisionAction.APPROVE) {
            // A7-01: chuyên cần chụp vào nội dung đã duyệt (và vào mã băm). Đọc lại từ điểm danh lúc xem thì sửa điểm
            // danh sau khi ký làm học bạ đã phát hành tự đổi số mà trang xác minh vẫn báo hợp lệ.
            var attendance = attendanceOf(report, periodOf(report));
            if (attendance != null) {
                content.setAttendance(new ReportRevision.AttendanceSnapshot(
                        attendance.present(), attendance.absent(), attendance.excused()));
            }
        }
        List<ReportSignature> signatures = List.copyOf(report.getSignatureChain() == null ? List.of() : report.getSignatureChain());
        String layoutSnapshot = action == RevisionAction.APPROVE
                ? reportLayoutService.activeSnapshot(report.getRootTenantId(), report.getClassId())
                        .orElseGet(() -> reportLayoutService.defaultLayout().toString())
                : null;
        String verificationCode = action == RevisionAction.APPROVE ? UUID.randomUUID().toString() : null;
        ReportRevision revision = ReportRevision.builder()
                .reportId(report.getId())
                .revisionNo(revisionNo)
                .action(action)
                .approvalStep(step)
                .content(content)
                .reason(reason)
                .actorUserId(actor.userId())
                .signatureChain(signatures)
                .layoutSnapshot(layoutSnapshot)
                .verificationCode(verificationCode)
                .build();
        revision.setContentHash(revisionHash(revision));
        return revisionRepository.save(revision);
    }

    /** Chữ ký dựa trên phiên đăng nhập; client không được gửi tên hay vai trò người ký. */
    private ReportSignature signature(ReportActor actor, String action, int step, SignatureInk ink) {
        String name = actor.userId() == null ? null : userRepository.findById(actor.userId()).map(User::getFullName).orElse(null);
        if ((name == null || name.isBlank()) && actor.teacherId() != null) {
            name = teacherRepository.findById(actor.teacherId()).map(Teacher::getFullName).orElse(null);
        }
        if (name == null || name.isBlank()) name = "System user";
        String role = actor.isTeacher() ? "TEACHER" : actor.owner() ? "OWNER" : actor.academic() ? "ACADEMIC" : "STAFF";
        // Nét ký tay (nếu có) được máy chủ dựng thành ảnh; sai dữ liệu → INVALID_SIGNATURE, không ký.
        return new ReportSignature(actor.userId(), name, role, action, step, LocalDateTime.now(), ink == null ? null : ink.toPngDataUri());
    }

    private String revisionHash(ReportRevision revision) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reportId", revision.getReportId());
        payload.put("revisionNo", revision.getRevisionNo());
        payload.put("action", revision.getAction());
        payload.put("approvalStep", revision.getApprovalStep());
        payload.put("content", revision.getContent());
        payload.put("signatures", revision.getSignatureChain());
        payload.put("layout", revision.getLayoutSnapshot());
        payload.put("verificationCode", revision.getVerificationCode());
        try {
            byte[] serialized = objectMapper.writeValueAsBytes(payload);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(serialized));
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Cannot fingerprint the report card revision.", ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReportVerification verify(String verificationCode) {
        if (verificationCode == null || verificationCode.isBlank() || verificationCode.length() > 36) {
            return ReportVerification.invalid();
        }
        ReportRevision revision = revisionRepository.findByVerificationCode(verificationCode.trim()).orElse(null);
        if (revision == null || revision.getAction() != RevisionAction.APPROVE || revision.getContentHash() == null) {
            return ReportVerification.invalid();
        }
        byte[] stored = revision.getContentHash().getBytes(StandardCharsets.US_ASCII);
        byte[] calculated = revisionHash(revision).getBytes(StandardCharsets.US_ASCII);
        if (!MessageDigest.isEqual(stored, calculated)) return ReportVerification.invalid();

        PeriodReport report = reportRepository.findLiveById(revision.getReportId()).orElse(null);
        if (report == null) return ReportVerification.invalid();
        AcademicPeriod period = periodRepository.findById(report.getPeriodId()).orElse(null);
        Student student = studentRepository.findById(report.getStudentId()).orElse(null);
        ClassEntity clazz = classRepository.findById(report.getClassId()).orElse(null);
        String center = partnerRepository.findById(report.getRootTenantId()).map(Partner::getName).orElse(null);
        return new ReportVerification(true, center,
                student == null ? null : student.getFullName(),
                period == null ? Map.of() : period.getNameI18n(),
                clazz == null ? null : clazz.getClassName(), revision.getRevisionNo(), revision.getCreatedAt(),
                verifiedSignatures(revision.getSignatureChain()),
                revision.getContentHash());
    }

    private static List<VerifiedSignature> verifiedSignatures(List<ReportSignature> signatures) {
        return (signatures == null ? List.<ReportSignature>of() : signatures).stream()
                .map(s -> new VerifiedSignature(s.name(), s.role(), s.action(), s.approvalStep(), s.signedAt()))
                .toList();
    }

    // ═════════════════════════ Luật và quyền ═════════════════════════

    /** Duyệt bước 1: chủ hoặc học vụ; bước 2 trở đi: chỉ chủ. */
    private void assertCanApproveStep(int step, ReportActor actor) {
        boolean allowed = actor.owner() || (actor.academic() && step == 1);
        if (!allowed) {
            throw new ForbiddenException("You cannot approve step %d of this report card.".formatted(step));
        }
    }

    private void assertEditable(PeriodReport report) {
        if (!report.getStatus().isEditable()) {
            throw new IllegalStateException("A report card that is %s cannot be edited.".formatted(report.getStatus()));
        }
    }

    private void assertSubmitted(PeriodReport report) {
        if (report.getStatus() != ReportStatus.SUBMITTED) {
            throw new IllegalStateException("The report card is not waiting for review.");
        }
    }

    private void assertNotLocked(AcademicPeriod period) {
        if (period.isLocked()) throw new IllegalStateException("This period is locked.");
    }

    private void assertPeriodOpenForReports(AcademicPeriod period) {
        assertNotLocked(period);
        if (period.getStatus() != PeriodStatus.GRADING) {
            throw new IllegalStateException("Grading has not started for this period.");
        }
    }

    /** Kỳ phải đang GRADING mới tạo / sửa / chuyển trạng thái phiếu (luật 6; chỉ từ lúc này mới tạo phiếu). */
    private AcademicPeriod gradingPeriod(Integer periodId, ReportActor actor) {
        AcademicPeriod period = findPeriod(periodId, actor.rootTenantId());
        assertPeriodOpenForReports(period);
        return period;
    }

    private AcademicPeriod gradingPeriodOf(PeriodReport report) {
        AcademicPeriod period = periodOf(report);
        assertPeriodOpenForReports(period);
        return period;
    }

    private void assertClassInPeriod(Integer classId, Integer periodId) {
        if (classPeriodRepository.findByClassIdAndPeriodId(classId, periodId).isEmpty()) {
            throw new BusinessException("This class does not belong to the period.");
        }
    }

    private void assertTemplateInTenant(Integer templateId, Integer rootTenantId) {
        if (templateId != null && reportTemplateRepository.findByIdAndRootTenantId(templateId, rootTenantId).isEmpty()) {
            throw new ForbiddenException("Report template is outside your tenant scope.");
        }
    }

    /**
     * Giáo viên của phiếu: giáo viên đăng nhập tự là chính mình; nhân sự chọn giáo viên (hoặc lấy giáo viên chủ nhiệm).
     * Giáo viên chủ nhiệm đã gán thì người khác không soạn thay dưới tên mình.
     */
    private Integer resolveTeacher(Integer requested, ClassEntity clazz, ReportActor actor, Integer periodId) {
        Integer teacherId = actor.isTeacher() ? actor.teacherId() : requested;
        // Giáo viên môn được gán chấm lớp này trong kỳ: phiếu vẫn đứng tên giáo viên chủ nhiệm (Q9).
        if (teacherId != null && clazz.getTeacherId() != null && !teacherId.equals(clazz.getTeacherId())
                && graderRepository.existsByClassIdAndPeriodIdAndTeacherId(clazz.getId(), periodId, teacherId)) {
            return clazz.getTeacherId();
        }
        if (teacherId != null && clazz.getTeacherId() != null && !teacherId.equals(clazz.getTeacherId())) {
            throw new ForbiddenException("Report teacher is not assigned to this class.");
        }
        return teacherId != null ? teacherId : clazz.getTeacherId();
    }

    /** Lớp phải thuộc trung tâm của caller (và chi nhánh của caller nếu có). 404 để không lộ lớp tenant khác. */
    private ClassEntity classInScope(Integer classId, ReportActor actor) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (!actor.rootTenantId().equals(root)
                || (actor.branchId() != null && !actor.branchId().equals(clazz.getPartnerId()))) {
            throw new ResourceNotFoundException("Class not found: " + classId);
        }
        return clazz;
    }

    private AcademicPeriod findPeriod(Integer periodId, Integer rootTenantId) {
        return periodRepository.findByIdAndRootTenantId(periodId, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Academic period not found: " + periodId));
    }

    private AcademicPeriod periodOf(PeriodReport report) {
        return periodRepository.findById(report.getPeriodId())
                .orElseThrow(() -> new ResourceNotFoundException("Academic period not found: " + report.getPeriodId()));
    }

    /** Phiếu trong phạm vi caller; teacher chỉ thấy phiếu của mình, chi nhánh chỉ thấy phiếu lớp của mình. */
    private boolean visibleTo(PeriodReport report, ReportActor actor) {
        if (!actor.rootTenantId().equals(report.getRootTenantId())) return false;
        if (actor.isTeacher()) {
            return actor.teacherId().equals(report.getTeacherId())
                    || graderRepository.existsByClassIdAndPeriodIdAndTeacherId(report.getClassId(), report.getPeriodId(), actor.teacherId());
        }
        if (actor.branchId() == null) return true;
        return classRepository.findById(report.getClassId())
                .map(c -> actor.branchId().equals(c.getPartnerId())).orElse(false);
    }

    private PeriodReport loadForRead(Integer id, ReportActor actor) {
        return reportRepository.findLiveById(id)
                .filter(r -> visibleTo(r, actor))
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
    }

    /** Khoá dòng để hai người cùng duyệt / sửa không đè nhau. */
    private PeriodReport loadForUpdate(Integer id, ReportActor actor) {
        return reportRepository.findLiveByIdForUpdate(id)
                .filter(r -> visibleTo(r, actor))
                .orElseThrow(() -> new ResourceNotFoundException("Report card not found: " + id));
    }

    /** Soạn / nộp / xoá: giáo viên chỉ phiếu của mình (đã gồm trong visibleTo), nhân sự trong phạm vi. */
    private PeriodReport loadForWrite(Integer id, ReportActor actor) {
        return loadForUpdate(id, actor);
    }

    /** Duyệt / trả / đính chính: giáo viên không có quyền này dù là chủ phiếu. */
    private PeriodReport loadForReview(Integer id, ReportActor actor) {
        if (actor.isTeacher()) throw new ForbiddenException("Teachers cannot review report cards.");
        return loadForUpdate(id, actor);
    }

    // ═════════════════════════ Giáo viên môn (Q9) ═════════════════════════

    /**
     * Phần phiếu người gọi được chấm. {@code itemCodes} là mã các môn (mục cấp 1) được sửa, null = tất cả. {@code general}: được
     * sửa nhận xét chung, trường tuỳ biến, AI và nộp phiếu (giáo viên chủ nhiệm và nhân sự). Lớp không chia môn → ALL.
     */
    private record GradingScope(Set<String> itemCodes, boolean general, boolean subject) {
        static final GradingScope ALL = new GradingScope(null, true, false);

        boolean allows(String topCode) {
            return itemCodes == null || itemCodes.contains(topCode);
        }
    }

    private GradingScope scopeOf(PeriodReport report, ReportActor actor) {
        if (!actor.isTeacher() || report.getFrameworkId() == null) return GradingScope.ALL;
        ClassEntity clazz = classRepository.findById(report.getClassId()).orElse(null);
        return clazz == null ? GradingScope.ALL : scopeOf(clazz, report.getPeriodId(), report.getFrameworkId(), actor);
    }

    private GradingScope scopeOf(ClassEntity clazz, Integer periodId, Integer frameworkId, ReportActor actor) {
        if (!actor.isTeacher() || frameworkId == null) return GradingScope.ALL;
        List<ClassPeriodGrader> graders = graderRepository.findByClassIdAndPeriodId(clazz.getId(), periodId);
        if (graders.isEmpty()) return GradingScope.ALL;
        Integer me = actor.teacherId();
        Set<String> tops = frameworkService.usableDefinition(actor.rootTenantId(), frameworkId).items().stream()
                .map(FrameworkDefinition.Item::code).collect(Collectors.toCollection(LinkedHashSet::new));
        if (me.equals(clazz.getTeacherId())) {
            // Giáo viên chủ nhiệm chấm phần chưa giao cho ai và phần giao cho chính mình; môn của giáo viên khác chỉ xem.
            Set<String> editable = new LinkedHashSet<>(tops);
            graders.stream().filter(g -> !me.equals(g.getTeacherId())).forEach(g -> editable.remove(g.getItemCode()));
            return new GradingScope(editable, true, false);
        }
        Set<String> mine = graders.stream().filter(g -> me.equals(g.getTeacherId())).map(ClassPeriodGrader::getItemCode)
                .filter(tops::contains).collect(Collectors.toCollection(LinkedHashSet::new));
        return new GradingScope(mine, false, true);
    }

    private static List<String> editableCodes(GradingScope scope) {
        return scope.itemCodes() == null ? null : scope.itemCodes().stream().sorted().toList();
    }

    /** Mã mục → mã môn (mục cấp 1) chứa nó; mục cấp 1 tự trỏ về mình. */
    private static Map<String, String> topOf(FrameworkDefinition.Definition definition) {
        Map<String, String> out = new HashMap<>();
        for (FrameworkDefinition.Item top : definition.items()) mark(top, top.code(), out);
        return out;
    }

    private static void mark(FrameworkDefinition.Item item, String top, Map<String, String> out) {
        out.put(item.code(), top);
        for (FrameworkDefinition.Item child : item.children()) mark(child, top, out);
    }

    private void touchPart(PeriodReport report, String topCode, ReportActor actor) {
        if (actor == null || !actor.isTeacher()) return;
        Map<String, Map<String, Object>> next = report.getPartUpdates() == null
                ? new LinkedHashMap<>() : new LinkedHashMap<>(report.getPartUpdates());
        Map<String, Object> stamp = new LinkedHashMap<>();
        stamp.put("teacherId", actor.teacherId());
        stamp.put("at", LocalDateTime.now().toString());
        next.put(topCode, stamp);
        report.setPartUpdates(next);
    }

    /** Ghi nhận xét theo môn: môn phải có trong khung và nằm trong phần người gọi được chấm. Chữ rỗng xoá nhận xét. */
    private void applySubjectComments(PeriodReport report, Map<String, String> requested, GradingScope scope, ReportActor actor) {
        if (requested == null || requested.isEmpty()) return;
        if (report.getFrameworkId() == null) {
            throw new BusinessException("NO_FRAMEWORK", "This class has no assessment framework for the period, so subject comments cannot be written.");
        }
        Set<String> tops = frameworkService.usableDefinition(report.getRootTenantId(), report.getFrameworkId()).items().stream()
                .map(FrameworkDefinition.Item::code).collect(Collectors.toSet());
        Map<String, String> next = report.getSubjectComments() == null
                ? new LinkedHashMap<>() : new LinkedHashMap<>(report.getSubjectComments());
        for (Map.Entry<String, String> e : requested.entrySet()) {
            String code = e.getKey();
            if (!tops.contains(code)) throw new BusinessException("SUBJECT_UNKNOWN", "Unknown subject: " + code);
            if (!scope.allows(code)) throw new ForbiddenException("This subject is graded by another teacher: " + code);
            String text = e.getValue() == null ? "" : e.getValue().trim();
            if (text.length() > 2000) throw new BusinessException("COMMENT_TOO_LONG", "A subject comment can have at most 2000 characters.");
            String before = next.getOrDefault(code, "");
            if (text.equals(before)) continue;
            if (text.isEmpty()) next.remove(code); else next.put(code, text);
            touchPart(report, code, actor);
        }
        report.setSubjectComments(next);
    }

    private static boolean filled(String text) {
        return text != null && !text.isBlank();
    }

    private static boolean filled(Collection<?> items) {
        return items != null && !items.isEmpty();
    }

    private static void denyGeneral(boolean touched) {
        if (touched) throw new ForbiddenException("Subject teachers can only grade their own subjects.");
    }

    /** Giáo viên môn không sửa nhận xét chung, mẫu, AI hay trường tuỳ biến của phiếu. */
    private void assertOnlySubjectContent(PeriodReport report, CreatePeriodReportRequest r) {
        denyGeneral(r.reportTemplateId() != null || filled(r.level()) || filled(r.comment()) || filled(r.results())
                || filled(r.aiDraftComment()) || filled(r.aiStrengths()) || filled(r.aiImprovements()) || filled(r.aiNextSteps()));
    }

    private void assertOnlySubjectContent(PeriodReport report, UpdatePeriodReportRequest r) {
        boolean sameComment = r.comment() == null
                || Objects.equals(r.comment().trim(), report.getComment() == null ? "" : report.getComment().trim());
        denyGeneral(r.reportTemplateId() != null || filled(r.level()) || !sameComment || filled(r.results())
                || filled(r.aiDraftComment()) || filled(r.aiStrengths()) || filled(r.aiImprovements()) || filled(r.aiNextSteps())
                || (r.customFields() != null && !r.customFields().isEmpty()));
    }

    /** Giáo viên môn của lớp trong kỳ, kèm tên để hiện cạnh môn. */
    private List<GraderInfo> gradersOf(Integer classId, Integer periodId) {
        List<ClassPeriodGrader> graders = graderRepository.findByClassIdAndPeriodId(classId, periodId);
        if (graders.isEmpty()) return List.of();
        Map<Integer, Teacher> teachers = byId(teacherRepository.findAllById(
                graders.stream().map(ClassPeriodGrader::getTeacherId).collect(Collectors.toSet())), Teacher::getId);
        return graders.stream().sorted(Comparator.comparing(ClassPeriodGrader::getItemCode))
                .map(g -> new GraderInfo(g.getItemCode(), g.getTeacherId(),
                        teachers.get(g.getTeacherId()) == null ? null : teachers.get(g.getTeacherId()).getFullName()))
                .toList();
    }

    /** Báo giáo viên chủ nhiệm và mọi giáo viên môn của lớp khi phiếu bị trả lại. */
    private void notifyReturned(PeriodReport report) {
        Set<Integer> teacherIds = new LinkedHashSet<>();
        if (report.getTeacherId() != null) teacherIds.add(report.getTeacherId());
        graderRepository.findByClassIdAndPeriodId(report.getClassId(), report.getPeriodId())
                .forEach(g -> teacherIds.add(g.getTeacherId()));
        if (teacherIds.isEmpty()) return;
        String lang = partnerRepository.findById(report.getRootTenantId()).map(Partner::getSourceLang)
                .filter(l -> l != null && !l.isBlank()).orElse("en");
        String student = studentRepository.findById(report.getStudentId()).map(Student::getFullName).orElse("");
        String clazz = classRepository.findById(report.getClassId()).map(ClassEntity::getClassName).orElse("");
        for (Teacher t : teacherRepository.findAllById(teacherIds)) {
            if (t.getUserId() == null) continue;
            notificationService.notifyTeacherUser(report.getRootTenantId(), t.getUserId(),
                    StaffNotice.REPORT_RETURNED.title(lang), student + " — " + clazz, "/reports");
        }
    }

    private List<PartStatus> partsOf(PeriodReport r) {
        if (r.getFrameworkId() == null) return List.of();
        return partsOf(r, frameworkService.usableDefinition(r.getRootTenantId(), r.getFrameworkId()));
    }

    /** Một môn xong khi mọi mục chấm tay bắt buộc của môn có kết quả (cùng luật với {@link #assertFrameworkComplete}). */
    private List<PartStatus> partsOf(PeriodReport r, FrameworkDefinition.Definition definition) {
        Map<String, String> topOf = topOf(definition);
        AssessmentEngine.Output calc = r.getFrameworkResults();
        Map<String, Boolean> complete = new LinkedHashMap<>();
        for (FrameworkDefinition.Item top : definition.items()) complete.put(top.code(), true);
        for (FrameworkDefinition.Item i : EntryValidator.gradableItems(definition).values()) {
            if (!i.isRequired()) continue;
            boolean done = calc != null && calc.items().get(i.code()) != null
                    && calc.items().get(i.code()).status() != AssessmentEngine.Status.INCOMPLETE;
            if (!done) complete.put(topOf.get(i.code()), false);
        }
        List<PartStatus> out = new ArrayList<>();
        for (FrameworkDefinition.Item top : definition.items()) {
            Map<String, Object> stamp = r.getPartUpdates() == null ? null : r.getPartUpdates().get(top.code());
            Integer by = stamp == null || !(stamp.get("teacherId") instanceof Number n) ? null : n.intValue();
            out.add(new PartStatus(top.code(), complete.get(top.code()), by, stamp == null ? null : (String) stamp.get("at")));
        }
        return out;
    }

    // ═════════════════════════ Khung đánh giá ═════════════════════════

    /** Chốt khung của phiếu theo khung đã chốt cho lớp trong kỳ (lúc kỳ sang GRADING); lớp chưa có khung → phiếu theo mẫu cũ. */
    private void attachFramework(PeriodReport report, AcademicPeriod period) {
        classPeriodRepository.findByClassIdAndPeriodId(report.getClassId(), period.getId())
                .map(ClassPeriod::getFrameworkId)
                .ifPresent(report::setFrameworkId);
    }

    /** Thay toàn bộ điểm đã nhập. Kiểm so với khung; sai thì từ chối cả lô, không lưu một phần. */
    private void replaceEntries(PeriodReport report, List<EntryRequest> requested, GradingScope scope, ReportActor actor) {
        if (report.getFrameworkId() == null) {
            throw new BusinessException("NO_FRAMEWORK", "This class has no assessment framework for the period, so scores cannot be entered.");
        }
        Map<String, Integer> nextSeq = new HashMap<>();
        List<AssessmentEngine.Entry> entries = new ArrayList<>();
        for (EntryRequest e : requested) {
            int seq = e.seq() != null ? e.seq() : nextSeq.merge(e.item() + "|" + e.component(), 1, Integer::sum);
            entries.add(new AssessmentEngine.Entry(e.item(), e.component(), seq, e.score(), e.level(), e.weight()));
        }
        FrameworkDefinition.Definition definition = frameworkService.usableDefinition(report.getRootTenantId(), report.getFrameworkId());
        List<AssessmentEngine.Entry> all = entries;
        if (scope.itemCodes() != null) {
            // Giáo viên chỉ ghi phần mình: điểm ngoài phần đó bị từ chối, điểm của người khác được giữ nguyên.
            Map<String, String> topOf = topOf(definition);
            for (AssessmentEngine.Entry e : entries) {
                String top = topOf.get(e.item());
                if (top != null && !scope.allows(top)) {
                    throw new BusinessException("ENTRIES_INVALID", "ITEM_NOT_ASSIGNED: " + e.item() + " belongs to another teacher.");
                }
            }
            all = new ArrayList<>();
            for (AssessmentEngine.Entry old : report.getFrameworkEntries() == null ? List.<AssessmentEngine.Entry>of() : report.getFrameworkEntries()) {
                String top = topOf.get(old.item());
                if (top != null && !scope.allows(top)) all.add(old);
            }
            all.addAll(entries);
        }
        List<FrameworkValidator.Issue> issues = EntryValidator.check(definition, all);
        if (!issues.isEmpty()) {
            String sample = String.join("; ", issues.stream().limit(3).map(i -> i.path() + ": " + i.message()).toList());
            throw new BusinessException("ENTRIES_INVALID", "Some scores are not valid for this framework. " + sample);
        }
        report.setFrameworkEntries(all);
        Map<String, String> topOfAll = topOf(definition);
        entries.stream().map(e -> topOfAll.get(e.item())).filter(Objects::nonNull).distinct()
                .forEach(top -> touchPart(report, top, actor));
    }

    /** Engine tính lại mọi mục + xếp loại từ điểm đã nhập và chuyên cần (luật 9: client không gửi điểm tổng). */
    private void calculate(PeriodReport report, AcademicPeriod period) {
        customFieldService.populateAutomatic(report, period);
        if (report.getFrameworkId() == null) return;
        FrameworkDefinition.Definition definition = frameworkService.usableDefinition(report.getRootTenantId(), report.getFrameworkId());
        List<AssessmentEngine.Entry> entries = report.getFrameworkEntries() == null ? List.of() : report.getFrameworkEntries();
        try {
            report.setFrameworkResults(engine.compute(definition, new AssessmentEngine.Input(entries,
                    autoValueService.valuesFor(definition, report.getStudentId(), report.getClassId(),
                            period.getStartDate(), period.getEndDate()), null)));
        } catch (RuntimeException ex) {
            throw new BusinessException("FRAMEWORK_INVALID", "The framework cannot be calculated: " + ex.getMessage());
        }
    }

    /** Nộp được khi mọi mục phải chấm tay (bắt buộc) đã đủ dữ liệu. Mục AUTO thiếu dữ liệu (chưa có buổi nào) không chặn. */
    private void assertFrameworkComplete(PeriodReport report) {
        FrameworkDefinition.Definition definition = frameworkService.usableDefinition(report.getRootTenantId(), report.getFrameworkId());
        AssessmentEngine.Output calc = report.getFrameworkResults();
        List<String> missing = EntryValidator.gradableItems(definition).values().stream()
                .filter(FrameworkDefinition.Item::isRequired)
                .filter(i -> calc == null || calc.items().get(i.code()) == null
                        || calc.items().get(i.code()).status() == AssessmentEngine.Status.INCOMPLETE)
                .map(FrameworkDefinition.Item::code).toList();
        if (!missing.isEmpty()) {
            Map<String, String> topOf = topOf(definition);
            String subjects = missing.stream().map(topOf::get).filter(Objects::nonNull).distinct().collect(Collectors.joining(", "));
            throw new BusinessException("REPORT_INCOMPLETE", "Finish grading before submitting. Missing: " + String.join(", ", missing)
                    + (subjects.isEmpty() ? "" : " (subjects: " + subjects + ")"));
        }
    }

    private void applyAiDraftAudit(PeriodReport report, String aiDraft, String savedComment) {
        if (aiDraft == null || aiDraft.isBlank()) return;
        report.setAiDraftUsed(true);
        report.setAiDraftEditRatio(ReportAiDraftSupport.editRatio(aiDraft, savedComment));
    }

    // ═════════════════════════ Dựng response ═════════════════════════

    private ReportRevision.Content liveContent(PeriodReport r) {
        return ReportRevision.Content.builder()
                .reportTemplateId(r.getReportTemplateId())
                .frameworkId(r.getFrameworkId())
                .frameworkEntries(r.getFrameworkEntries() == null ? new ArrayList<>() : new ArrayList<>(r.getFrameworkEntries()))
                .frameworkResults(r.getFrameworkResults())
                .customFields(r.getCustomFields() == null ? new java.util.LinkedHashMap<>() : new java.util.LinkedHashMap<>(r.getCustomFields()))
                .level(r.getLevel())
                .comment(r.getComment())
                .results(r.getResults() == null ? new ArrayList<>() : new ArrayList<>(r.getResults()))
                .aiDraftUsed(r.isAiDraftUsed())
                .aiDraftEditRatio(r.getAiDraftEditRatio())
                .aiStrengths(r.getAiStrengths() == null ? new ArrayList<>() : new ArrayList<>(r.getAiStrengths()))
                .aiImprovements(r.getAiImprovements() == null ? new ArrayList<>() : new ArrayList<>(r.getAiImprovements()))
                .aiNextSteps(r.getAiNextSteps() == null ? new ArrayList<>() : new ArrayList<>(r.getAiNextSteps()))
                .subjectComments(r.getSubjectComments() == null ? new java.util.LinkedHashMap<>() : new java.util.LinkedHashMap<>(r.getSubjectComments()))
                .build();
    }

    private PeriodReportDetail detailOf(PeriodReport r) {
        return detailOf(r, null);
    }

    private PeriodReportDetail detailOf(PeriodReport r, ReportActor actor) {
        PeriodReportSummary summary = summariesOf(List.of(r)).get(0);
        AcademicPeriod period = periodOf(r);
        return new PeriodReportDetail(summary, r.getReportTemplateId(), r.getLevel(), r.getComment(),
                r.getResults() == null ? List.of() : r.getResults(),
                r.isAiDraftUsed(), r.getAiDraftEditRatio(),
                r.getAiStrengths() == null ? List.of() : r.getAiStrengths(),
                r.getAiImprovements() == null ? List.of() : r.getAiImprovements(),
                r.getAiNextSteps() == null ? List.of() : r.getAiNextSteps(),
                scoresOf(r.getReportTemplateId(), r.getRootTenantId(), r.getResults()),
                previousScores(r, period),
                r.getFrameworkId(),
                r.getFrameworkEntries() == null ? List.of() : r.getFrameworkEntries(),
                r.getFrameworkResults(),
                r.getCustomFields() == null ? java.util.Map.of() : r.getCustomFields(),
                r.getSubjectComments() == null ? Map.of() : r.getSubjectComments(),
                gradersOf(r.getClassId(), r.getPeriodId()),
                partsOf(r),
                actor == null ? null : editableCodes(scopeOf(r, actor)),
                r.getSignatureChain() == null ? List.of() : List.copyOf(r.getSignatureChain()));
    }

    /** Danh sách → summary cho cả lô: học viên, lớp, giáo viên, kỳ mỗi thứ 1 câu truy vấn. */
    private List<PeriodReportSummary> summariesOf(List<PeriodReport> reports) {
        if (reports.isEmpty()) return List.of();
        Map<Integer, Student> students = byId(studentRepository.findAllById(ids(reports, PeriodReport::getStudentId)), Student::getId);
        Map<Integer, ClassEntity> classes = byId(classRepository.findAllById(ids(reports, PeriodReport::getClassId)), ClassEntity::getId);
        Map<Integer, Teacher> teachers = byId(teacherRepository.findAllById(
                ids(reports, PeriodReport::getTeacherId)), Teacher::getId);
        Map<Integer, AcademicPeriod> periods = byId(periodRepository.findAllById(ids(reports, PeriodReport::getPeriodId)), AcademicPeriod::getId);
        Set<String> acked = acknowledgementRepository.findByReportIdIn(reports.stream().map(PeriodReport::getId).toList()).stream()
                .map(a -> a.getReportId() + "|" + a.getRevisionNo()).collect(Collectors.toSet());
        return reports.stream().map(r -> {
            AcademicPeriod p = periods.get(r.getPeriodId());
            Student s = students.get(r.getStudentId());
            ClassEntity c = classes.get(r.getClassId());
            Teacher t = r.getTeacherId() == null ? null : teachers.get(r.getTeacherId());
            return new PeriodReportSummary(r.getId(), r.getPeriodId(), p == null ? null : p.getNameI18n(),
                    r.getClassId(), c == null ? null : c.getClassName(),
                    r.getStudentId(), s == null ? null : s.getFullName(),
                    r.getTeacherId(), t == null ? null : t.getFullName(),
                    r.getStatus(), r.getApprovalStep(), p == null ? 0 : p.getApprovalSteps(),
                    r.getSubmittedAt(), r.getReturnedReason(), r.hasBeenPublished(), r.getReleasedAt(),
                    r.isNotReleased(), r.getUpdatedAt(),
                    r.getPublishedRevisionNo() != null && acked.contains(r.getId() + "|" + r.getPublishedRevisionNo()));
        }).toList();
    }

    /** Phiếu đã phát hành → view phụ huynh, nội dung lấy từ bản chụp (1 câu cho cả lô). */
    private List<ReleasedPeriodReport> releasedViews(List<PeriodReport> reports, Integer parentId) {
        if (reports.isEmpty()) return List.of();
        Map<Integer, LocalDateTime> ackedAt = new HashMap<>();
        if (parentId != null) {
            Map<Integer, Integer> published = reports.stream().collect(Collectors.toMap(PeriodReport::getId,
                    r -> r.getPublishedRevisionNo() == null ? -1 : r.getPublishedRevisionNo()));
            for (ReportAcknowledgement a : acknowledgementRepository.findByParentIdAndReportIdIn(parentId, published.keySet())) {
                if (a.getRevisionNo().equals(published.get(a.getReportId()))) ackedAt.put(a.getReportId(), a.getAcknowledgedAt());
            }
        }
        Map<Integer, ReportRevision> snapshots = revisionRepository
                .findPublishedSnapshots(reports.stream().map(PeriodReport::getId).toList()).stream()
                .collect(Collectors.toMap(ReportRevision::getReportId, Function.identity(), (a, b) -> a));
        Map<Integer, Student> students = byId(studentRepository.findAllById(ids(reports, PeriodReport::getStudentId)), Student::getId);
        Map<Integer, ClassEntity> classes = byId(classRepository.findAllById(ids(reports, PeriodReport::getClassId)), ClassEntity::getId);
        Map<Integer, Teacher> teachers = byId(teacherRepository.findAllById(
                ids(reports, PeriodReport::getTeacherId)), Teacher::getId);
        Map<Integer, AcademicPeriod> periods = byId(periodRepository.findAllById(ids(reports, PeriodReport::getPeriodId)), AcademicPeriod::getId);
        List<ReleasedPeriodReport> out = new ArrayList<>();
        Map<String, List<GraderInfo>> gradersByClassPeriod = new HashMap<>();
        Map<Integer, com.fasterxml.jackson.databind.JsonNode> frameworks = new HashMap<>();
        ReportInsightsService.Batch batch = insightsService.batch();
        for (PeriodReport r : reports) {
            ReportRevision snapshot = snapshots.get(r.getId());
            if (snapshot == null) continue;   // không thể xảy ra khi published_revision_no có giá trị; bỏ qua cho an toàn
            ReportRevision.Content c = snapshot.getContent();
            AcademicPeriod p = periods.get(r.getPeriodId());
            Student s = students.get(r.getStudentId());
            ClassEntity cl = classes.get(r.getClassId());
            Teacher t = r.getTeacherId() == null ? null : teachers.get(r.getTeacherId());
            ReportInsightsService.Insights insights = insightsService.insights(r, c,
                    p == null || c.getFrameworkId() == null ? null : comparisonFor(r, p, c.getFrameworkId(), batch), batch);
            out.add(new ReleasedPeriodReport(r.getId(), r.getPeriodId(), p == null ? null : p.getNameI18n(),
                    r.getClassId(), cl == null ? null : cl.getClassName(),
                    r.getStudentId(), s == null ? null : s.getFullName(), t == null ? null : t.getFullName(),
                    c.getReportTemplateId(), c.getLevel(), c.getComment(), c.getResults(),
                    c.getAiStrengths(), c.getAiImprovements(), c.getAiNextSteps(),
                    snapshot.getRevisionNo(), r.getReleasedAt(), verifiedSignatures(snapshot.getSignatureChain()),
                    snapshot.getContentHash(), snapshot.getVerificationCode(),
                    scoresOf(c.getReportTemplateId(), r.getRootTenantId(), c.getResults()),
                    p == null ? List.of() : previousScores(r, p),
                    c.getFrameworkId(),
                    c.getFrameworkId() == null ? null : frameworks.computeIfAbsent(c.getFrameworkId(),
                            id -> frameworkService.definitionTree(r.getRootTenantId(), id)),
                    c.getFrameworkResults(), ackedAt.get(r.getId()),
                    customFieldService.describe(r.getRootTenantId(), c.getCustomFields()),
                    insights.radar(), insights.classAverage(), insights.classSize(), insights.rank(), insights.progress(),
                    insights.acknowledgementMode(), insights.previousKind(),
                    c.getSubjectComments() == null ? Map.of() : c.getSubjectComments(),
                    gradersByClassPeriod.computeIfAbsent(r.getClassId() + "|" + r.getPeriodId(),
                            k -> gradersOf(r.getClassId(), r.getPeriodId()))));
        }
        return out;
    }

    /** Radar 0–1 mỗi mục của template — cùng công thức nháp AI để radar lúc xem khớp radar lúc chấm. */
    private List<SectionScore> scoresOf(Integer templateId, Integer rootTenantId, List<Report.ReportDetailInfo> results) {
        if (templateId == null || rootTenantId == null) return List.of();
        ReportTemplate template = reportTemplateRepository
                .findWithSectionsByIdAndRootTenantId(templateId, rootTenantId).orElse(null);
        if (template == null) return List.of();
        return ReportAiDraftSupport.sectionScores(ReportAiDraftSupport.flatten(template, results)).stream()
                .map(sc -> new SectionScore(sc.section(), sc.score())).toList();
    }

    /**
     * "Kỳ trước" (luật 7): bản đã phát hành gần nhất của CÙNG học viên, CÙNG chương trình (lớp → khoá → chương trình),
     * thuộc kỳ kết thúc trước khi kỳ này bắt đầu. Không lấy phiếu chưa phát hành, phiếu chương trình khác, phiếu kỳ sau.
     */
    private List<SectionScore> previousScores(PeriodReport current, AcademicPeriod period) {
        return findPrevious(current, period)
                .map(prev -> scoresOf(prev.content().getReportTemplateId(), prev.report().getRootTenantId(),
                        prev.content().getResults()))
                .orElse(List.of());
    }

    private record Previous(PeriodReport report, ReportRevision.Content content) {}

    private Optional<Previous> findPrevious(PeriodReport current, AcademicPeriod period) {
        Integer programId = programOfClass(current.getClassId());
        if (programId == null) return Optional.empty();

        List<PeriodReport> candidates = reportRepository
                .findPublishedForStudent(current.getStudentId(), current.getRootTenantId()).stream()
                .filter(r -> !r.getId().equals(current.getId()))
                .toList();
        if (candidates.isEmpty()) return Optional.empty();
        Map<Integer, AcademicPeriod> periods = byId(periodRepository.findAllById(ids(candidates, PeriodReport::getPeriodId)), AcademicPeriod::getId);

        PeriodReport best = null;
        for (PeriodReport c : candidates) {
            AcademicPeriod cp = periods.get(c.getPeriodId());
            if (cp == null || !cp.getEndDate().isBefore(period.getStartDate())) continue;
            if (!programId.equals(programOfClass(c.getClassId()))) continue;
            if (best == null || cp.getEndDate().isAfter(periods.get(best.getPeriodId()).getEndDate())) best = c;
        }
        if (best == null) return Optional.empty();
        PeriodReport found = best;
        return revisionRepository.findByReportIdAndRevisionNo(found.getId(), found.getPublishedRevisionNo())
                .map(rev -> new Previous(found, rev.getContent()));
    }

    private Integer programOfClass(Integer classId) {
        return classRepository.findById(classId)
                .map(ClassEntity::getCourseId)
                .flatMap(courseId -> courseId == null ? Optional.<Course>empty() : courseRepository.findById(courseId))
                .map(Course::getProgramId)
                .orElse(null);
    }

    private static <T> Set<Integer> ids(Collection<PeriodReport> reports, Function<PeriodReport, Integer> getter) {
        return reports.stream().map(getter).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private static <T> Map<Integer, T> byId(Collection<T> items, Function<T, Integer> idGetter) {
        return items.stream().collect(Collectors.toMap(idGetter, Function.identity(), (a, b) -> a));
    }
}
