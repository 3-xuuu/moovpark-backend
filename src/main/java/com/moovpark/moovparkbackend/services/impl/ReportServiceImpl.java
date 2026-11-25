package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.AiDraftRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.AiDraftResponse;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.ReportApprovalRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportSummary;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.ReportService;
import com.moovpark.moovparkbackend.services.StudentScopeGuard;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final ReportRepository reportRepository;
    private final FileService fileService;
    private final StudentScopeGuard studentScopeGuard;
    private final ClassRepository classRepository;
    private final StudentClassRepository studentClassRepository;
    private final PartnerRepository partnerRepository;
    private final ReportTemplateRepository reportTemplateRepository;
    // Moov AI Phase 3 (plan AI_SERVICE §7.2): nháp nhận xét.
    private final com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.AttendanceRepository attendanceRepository;
    private final com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository moovPassKeyRepository;
    private final com.moovpark.moovparkbackend.repositories.MoovPassScanLogRepository moovPassScanLogRepository;
    private final com.moovpark.moovparkbackend.services.AiServiceClient aiServiceClient;
    private final com.moovpark.moovparkbackend.repositories.ParentRepository parentRepository;
    // Review 2026-09-17 (Mục 2 — làm giàu input AI): điểm danh/bài tập/lesson ĐÚNG lớp+kỳ.
    private final com.moovpark.moovparkbackend.repositories.AssignmentRepository assignmentRepository;
    private final com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository assignmentSubmissionRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassScheduleLessonRepository classScheduleLessonRepository;
    // Phiếu kỳ (V47): "kỳ trước" của nháp AI cho phiếu kỳ đọc bản đã phát hành của kỳ trước, không đọc phiếu theo buổi.
    private final com.moovpark.moovparkbackend.repositories.AcademicPeriodRepository academicPeriodRepository;
    private final com.moovpark.moovparkbackend.services.PeriodReportService periodReportService;
    private final com.moovpark.moovparkbackend.services.AcademicPolicyService academicPolicies;
    private final com.moovpark.moovparkbackend.services.ParentConsentService parentConsentService;

    /**
     * Audit A13-02 / Q27: AI nháp nhận xét gửi dữ liệu học tập của bé ra ai-service (có thể ở nước ngoài).
     * Tắt mặc định — trung tâm tự bật qua {@code academic_policies.ai.reportDraftEnabled} sau khi xác nhận có hồ sơ
     * chuyển dữ liệu ra nước ngoài và đồng ý của phụ huynh (Q37). Giá trị này chỉ là fallback khi chưa có policy.
     */
    @Value("${app.ai.report-draft-enabled:false}")
    private boolean aiReportDraftEnabledFallback;

    // WHY giu ten bien `partnerId` trong signature:
    //   Controller (web + mobile) van gui param "partnerId" — value sau V20260514
    //   chinh la rootTenantId (JWT da chua dung gia tri). Doi ten o service =
    //   breaking change wire-compat. Doi y nghia ben repository la du.

    @Override
    @Transactional(readOnly = true)
    public List<ReportSummary> getReports(Integer rootTenantId, Integer branchId) {
        // branchId != null (zone) -> chỉ report của lớp thuộc zone; null -> toàn pool root.
        var reports = branchId != null
                ? reportRepository.findWithDetailsByZone(branchId)
                : reportRepository.findWithDetailsByRootTenantId(rootTenantId);
        return reports.stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReportSummary> pageReports(Integer rootTenantId, Integer branchId, String search, Pageable pageable) {
        // 2-query pattern: tranh "HHH000104: firstResult/maxResults specified with collection
        // fetch; applying in memory" — page id truoc, fetch full detail sau.
        String searchTerm = search == null ? "" : search.trim();
        Page<Integer> idPage = branchId != null
                ? reportRepository.pageReportIdsByZone(branchId, searchTerm, pageable)
                : reportRepository.pageReportIds(rootTenantId, searchTerm, pageable);
        if (idPage.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, idPage.getTotalElements());
        }
        // WHY giu order theo idPage (khong reuse order tu findWithDetailsByIdIn)?
        //   → findWithDetailsByIdIn ORDER BY createdAt DESC nhung pageReportIds
        //     co the dung Sort param tu controller. Index map giu thu tu Page step 1.
        List<Report> reports = reportRepository.findWithDetailsByIdIn(idPage.getContent());
        Map<Integer, Report> byId = reports.stream()
                .collect(Collectors.toMap(Report::getId, Function.identity()));
        List<ReportSummary> ordered = idPage.getContent().stream()
                .map(byId::get)
                .filter(java.util.Objects::nonNull)
                .map(this::toSummary)
                .toList();
        return new PageImpl<>(ordered, pageable, idPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportSummary> getReportsByStudents(List<Integer> studentIds, Integer partnerId) {
        if (studentIds == null || studentIds.isEmpty()) {
            return List.of();
        }
        return reportRepository.findWithDetailsByStudentIdInAndRootTenantId(studentIds, partnerId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportSummary> getReportsByTeacher(Integer teacherId, Integer partnerId) {
        return reportRepository.findWithDetailsByTeacherIdAndRootTenantId(teacherId, partnerId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReportDetail getReport(Integer id) {
        Report report = reportRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found for ID: " + id));
        return toDetail(report);
    }

    @Override
    @Transactional
    public ReportDetail createReport(CreateReportRequest request, MultipartFile file,
                                     Integer partnerId, Integer branchId) {
        // Guard IDOR: HS phải thuộc scope caller (partnerId = rootTenantId).
        studentScopeGuard.assertInScope(request.studentId(), partnerId, branchId);
        var clazz = classRepository.findById(request.classId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + request.classId()));
        Integer classRootId = partnerRepository.findById(clazz.getPartnerId())
                .map(partner -> partner.resolveTenantRootId())
                .orElseThrow(() -> new ResourceNotFoundException("Class tenant not found."));
        if (!partnerId.equals(classRootId) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ForbiddenException("Class is outside your report scope.");
        }
        var enrollment = studentClassRepository.findByStudentIdAndClassId(request.studentId(), request.classId());
        if (enrollment.isEmpty() || enrollment.get().isWithdrawn()) {
            throw new ForbiddenException("Student is not actively enrolled in the report class.");
        }
        if (request.teacherId() != null && clazz.getTeacherId() != null
                && !request.teacherId().equals(clazz.getTeacherId())) {
            throw new ForbiddenException("Report teacher is not assigned to this class.");
        }
        if (request.reportTemplateId() != null
                && reportTemplateRepository.findByIdAndRootTenantId(request.reportTemplateId(), partnerId).isEmpty()) {
            throw new ForbiddenException("Report template is outside your tenant scope.");
        }

        // Phiếu tổng kết theo kỳ không tạo ở đây nữa (V47): nó cần kỳ, có vòng đời và bị khoá cùng kỳ.
        assertSessionReport(request.periodType());
        String periodType = "SESSION";
        boolean session = true;
        Report report = Report.builder()
                .rootTenantId(partnerId)
                .studentId(request.studentId())
                .classId(request.classId())
                .programId(request.programId())
                .teacherId(request.teacherId())
                .reportTemplateId(request.reportTemplateId())
                .level(request.level())
                .periodType(periodType)
                .term(session ? null : request.term())
                .comment(request.comment())
                .results(request.results() != null ? request.results() : List.of())
                .sessionDate(session ? request.sessionDate() : null)
                .aiStrengths(request.aiStrengths() != null ? request.aiStrengths() : List.of())
                .aiImprovements(request.aiImprovements() != null ? request.aiImprovements() : List.of())
                .aiNextSteps(request.aiNextSteps() != null ? request.aiNextSteps() : List.of())
                .status("PENDING")
                .build();
        applyAiDraftAudit(report, request.aiDraftComment(), request.comment());

        if (file != null && !file.isEmpty()) {
            report.setFileUrl(fileService.saveFile(file, "reports"));
        }

        reportRepository.save(report);

        // WHY: Re-fetch with JOIN FETCH to populate relationship names for response
        return getReport(report.getId());
    }

    @Override
    @Transactional
    public ReportDetail updateReport(Integer id, UpdateReportRequest request, MultipartFile file, Integer partnerId) {
        Report report = reportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found for ID: " + id));

        if (request.reportTemplateId() != null) {
            // L4: mẫu phải thuộc trung tâm — kiểm cả lúc sửa (trước đây chỉ kiểm lúc tạo).
            if (reportTemplateRepository.findByIdAndRootTenantId(request.reportTemplateId(), partnerId).isEmpty()) {
                throw new ForbiddenException("Report template is outside your tenant scope.");
            }
            report.setReportTemplateId(request.reportTemplateId());
        }
        if (request.level() != null) report.setLevel(request.level());
        assertSessionReport(request.periodType());
        if (request.comment() != null) report.setComment(request.comment());
        if (request.results() != null) report.setResults(request.results());
        if (request.aiDraftComment() != null) applyAiDraftAudit(report, request.aiDraftComment(), report.getComment());
        if (request.aiStrengths() != null) report.setAiStrengths(request.aiStrengths());
        if (request.aiImprovements() != null) report.setAiImprovements(request.aiImprovements());
        if (request.aiNextSteps() != null) report.setAiNextSteps(request.aiNextSteps());
        // WHY check != null thay vi overwrite truc tiep: PATCH-style partial update —
        // client khong gui sessionDate → giu nguyen gia tri cu. Muon clear → gui
        // explicit null se bi bo qua o day; neu can clear, them flag rieng.
        if (request.sessionDate() != null) report.setSessionDate(request.sessionDate());

        // Any content change must be reviewed again before parents can see it.
        report.setStatus("PENDING");
        report.setApprovedAt(null);
        report.setApprovedByUserId(null);

        if (file != null && !file.isEmpty()) {
            fileService.deleteFile(report.getFileUrl());
            report.setFileUrl(fileService.saveFile(file, "reports"));
        }

        reportRepository.save(report);
        return getReport(id);
    }

    @Override
    @Transactional
    public ReportDetail updateApprovalStatus(Integer id, ReportApprovalRequest request, Integer approvedByUserId) {
        Report report = reportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found for ID: " + id));
        String status = request.status() == null ? "" : request.status().trim().toUpperCase();
        if (!"PENDING".equals(status) && !"APPROVED".equals(status)) {
            throw new BusinessException("Report status must be PENDING or APPROVED.");
        }
        report.setStatus(status);
        if ("APPROVED".equals(status)) {
            report.setApprovedAt(java.time.LocalDateTime.now());
            report.setApprovedByUserId(approvedByUserId);
        } else {
            report.setApprovedAt(null);
            report.setApprovedByUserId(null);
        }
        reportRepository.save(report);
        return getReport(id);
    }

    @Override
    @Transactional
    public void deleteReport(Integer id) {
        Report report = reportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found for ID: " + id));
        fileService.deleteFile(report.getFileUrl());
        reportRepository.delete(report);
    }

    /** Whitelist TERM|SESSION; null/không hợp lệ → TERM (mặc định). */
    /** GV lưu từ nháp AI → ghi cờ + tỷ lệ sửa (plan §7.2). Không có nháp → không đụng. */
    private void applyAiDraftAudit(Report report, String aiDraft, String savedComment) {
        if (aiDraft == null || aiDraft.isBlank()) return;
        report.setAiDraftUsed(true);
        report.setAiDraftEditRatio(ReportAiDraftSupport.editRatio(aiDraft, savedComment));
    }

    /**
     * Nháp AI: gom criteria đã chấm + điểm section (BE tính) + điểm danh + MoovPass → ai-service
     * → thay {{child}} bằng tên thật. KHÔNG lưu report; GV sửa rồi lưu qua create/update.
     */
    @Override
    @Transactional(readOnly = true)
    public AiDraftResponse generateAiDraft(AiDraftRequest request, Integer rootTenantId, Integer branchId) {
        if (!academicPolicies.boolValue(rootTenantId, branchId, null, "ai", "reportDraftEnabled", aiReportDraftEnabledFallback)) {
            throw new BusinessException("AI_DRAFT_DISABLED",
                    "AI report draft is off. Center must confirm a cross-border data transfer record and parent consent before enabling it.");
        }
        studentScopeGuard.assertInScope(request.studentId(), rootTenantId, branchId);
        var student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + request.studentId()));
        // Q27/Q37: trung tâm bật AI chưa đủ — phụ huynh của bé cũng phải đồng ý riêng cho mục đích AI.
        if (student.getParentId() == null
                || !parentConsentService.hasGranted(student.getParentId(), com.moovpark.moovparkbackend.models.enums.ConsentPurpose.AI_PROCESSING)) {
            throw new BusinessException("AI_CONSENT_MISSING",
                    "The parent has not consented to AI processing of this child's data.");
        }
        var clazz = classRepository.findById(request.classId())
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + request.classId()));
        // Same scope rule as createReport: a class of another tenant/branch must not feed the AI prompt (and bill credits).
        Integer draftClassRootId = partnerRepository.findById(clazz.getPartnerId())
                .map(p -> p.resolveTenantRootId())
                .orElseThrow(() -> new ResourceNotFoundException("Class tenant not found."));
        if (!rootTenantId.equals(draftClassRootId) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ForbiddenException("Class is outside your report scope.");
        }
        var template = request.reportTemplateId() == null ? null
                : reportTemplateRepository.findWithSectionsByIdAndRootTenantId(request.reportTemplateId(), rootTenantId)
                        .orElseThrow(() -> new ForbiddenException("Report template is outside your tenant scope."));

        List<ReportAiDraftSupport.CriterionRow> rows = ReportAiDraftSupport.flatten(template, request.results());
        List<ReportAiDraftSupport.SectionScore> scores = ReportAiDraftSupport.sectionScores(rows);

        // Che tên thật (bé + bạn cùng lớp) trong mọi văn bản tự do trước khi rời BE (review AI P2-10).
        var classmateNames = studentClassRepository.findByClassIdWithStudent(request.classId()).stream()
                .map(sc -> sc.getStudent())
                .filter(st -> st != null && !st.getId().equals(student.getId()))
                .map(st -> st.getFullName())
                .toList();
        var names = ReportAiDraftSupport.NameMasker.of(student.getFullName(), classmateNames);

        boolean sessionReport = "SESSION".equalsIgnoreCase(request.periodType()) && request.sessionDate() != null;

        // Soạn phiếu kỳ (có periodId): khoảng thời gian là chính kỳ, "kỳ trước" là bản đã phát hành của kỳ trước
        // cùng chương trình. Không periodId: giữ hành vi cũ (phiếu gần nhất của học viên).
        var period = !sessionReport && request.periodId() != null
                ? academicPeriodRepository.findByIdAndRootTenantId(request.periodId(), rootTenantId)
                        .orElseThrow(() -> new ResourceNotFoundException("Academic period not found: " + request.periodId()))
                : null;
        // Phiếu kỳ chấm theo khung đánh giá không có tiêu chí theo mẫu: lấy các mục đã chấm của chính phiếu làm tiêu chí cho nháp.
        if (template == null && period != null && rows.isEmpty()) {
            var actor = new com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor(null, rootTenantId, branchId, null, false, false);
            rows = periodReportService.aiCriteria(request.studentId(), request.classId(), period.getId(), actor).stream()
                    .map(c -> new ReportAiDraftSupport.CriterionRow(c.section(), c.label(), c.type(), c.value(), c.max())).toList();
            scores = ReportAiDraftSupport.sectionScores(rows);
        }
        var previousPublished = period == null ? null
                : periodReportService.previousPublished(request.studentId(), request.classId(), period.getId(),
                        new com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor(
                                null, rootTenantId, branchId, null, false, false));

        // Với report theo buổi, chỉ so với report có ngày nghiệp vụ TRƯỚC buổi đang chọn — không
        // lấy một report tương lai chỉ vì nó được tạo trước trong DB. Report theo kỳ giữ hành vi cũ.
        Report previousReport = period != null ? null
                : sessionReport
                ? findPreviousReportBeforeDate(request.studentId(), rootTenantId, request.sessionDate())
                : findPreviousReport(request.studentId(), rootTenantId, null, null);
        String previousComment = period != null
                ? (previousPublished == null ? null : previousPublished.comment())
                : (previousReport == null ? null : previousReport.getComment());
        String previous = previousComment == null || previousComment.isBlank()
                ? null
                : names.apply(previousComment.length() > 600 ? previousComment.substring(0, 600) : previousComment);
        var previousScores = period != null
                ? (previousPublished == null ? List.<com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore>of()
                        : previousPublished.scores())
                : sectionScoresOfReport(previousReport);

        // Mốc BẮT ĐẦU của "kỳ này": ngày report trước đó → ngày HS ghi danh lớp này → fallback
        // 120 ngày (≈1 kỳ) nếu thiếu cả 2 mốc trên (review 2026-09-17: trước đây lấy CẢ LỊCH SỬ
        // đi học của HS ở MỌI lớp — HS học 2 năm thì báo cáo kỳ này lẫn dữ liệu 2 năm).
        java.time.LocalDate periodFrom;
        java.time.LocalDate periodTo;
        if (sessionReport) {
            periodFrom = request.sessionDate();
            periodTo = request.sessionDate();
        } else if (period != null) {
            periodFrom = period.getStartDate();
            periodTo = java.time.LocalDate.now().isBefore(period.getEndDate()) ? java.time.LocalDate.now() : period.getEndDate();
        } else {
            periodFrom = previousReport != null
                    ? (previousReport.getSessionDate() != null ? previousReport.getSessionDate()
                            : previousReport.getCreatedAt() != null ? previousReport.getCreatedAt().toLocalDate() : null)
                    : null;
            if (periodFrom == null) {
                periodFrom = studentClassRepository.findByStudentIdAndClassId(request.studentId(), request.classId())
                        .map(sc -> sc.getRegistrationDate() != null ? sc.getRegistrationDate().toLocalDate() : null)
                        .orElse(null);
            }
            if (periodFrom == null) periodFrom = java.time.LocalDate.now().minusDays(120);
            periodTo = java.time.LocalDate.now();
        }

        // Điểm danh ĐÚNG LỚP + ĐÚNG KỲ (không phải cả lịch sử HS ở mọi lớp). `absent` tách khỏi
        // `excused` (nghỉ có phép) — rule 5 của prompt cấm coi nghỉ có phép là dấu hiệu tiêu cực.
        long present = 0, absent = 0, excused = 0, late = 0;
        for (var c : attendanceRepository.aggregateByStudentAndClassInRange(request.studentId(), request.classId(), periodFrom, periodTo)) {
            switch (c.getStatus()) {
                case PRESENT -> present += c.getTotal();
                case LATE -> late += c.getTotal();
                case ABSENT -> absent += c.getTotal();
                case LEAVE_REQUESTED, LEAVE_APPROVED -> excused += c.getTotal();
            }
        }
        var attendance = new java.util.LinkedHashMap<String, Object>();
        attendance.put("present", present);
        attendance.put("absent", absent);
        attendance.put("late", late);
        attendance.put("excused", excused);
        attendance.put("total", present + absent + excused + late);

        // MoovPass: report theo buổi chỉ lấy đúng ngày buổi học; report theo kỳ giữ cửa sổ 60 ngày.
        var keyIds = moovPassKeyRepository.findByStudentId(request.studentId()).stream().map(k -> k.getId()).toList();
        var scanFrom = sessionReport ? periodFrom : java.time.LocalDate.now().minusDays(60);
        var scanTo = sessionReport ? periodTo : java.time.LocalDate.now();
        long scans = keyIds.isEmpty() ? 0
                : moovPassScanLogRepository.countByMoovPassKeyIdInAndScannedDateBetween(
                        keyIds, scanFrom, scanTo);

        // Bài tập về nhà ĐÚNG LỚP + ĐÚNG KỲ — dấu hiệu thái độ học tập thật, không suy diễn.
        // Bài nộp của học viên cho mọi bài trong kỳ: 1 câu (trước: 1 câu mỗi bài).
        var assignments = assignmentRepository.findByClassIdAndDateRange(request.classId(), periodFrom, periodTo);
        var submissionByAssignment = new java.util.HashMap<Integer, com.moovpark.moovparkbackend.models.AssignmentSubmission>();
        if (!assignments.isEmpty()) {
            assignmentSubmissionRepository.findByAssignmentIdInAndStudentId(
                            assignments.stream().map(a -> a.getId()).toList(), request.studentId())
                    .forEach(s -> submissionByAssignment.putIfAbsent(s.getAssignmentId(), s));
        }
        long hwSubmitted = 0, hwLate = 0;
        var homeworkItems = new java.util.ArrayList<java.util.Map<String, Object>>();
        for (var a : assignments) {
            var sub = java.util.Optional.ofNullable(submissionByAssignment.get(a.getId()));
            boolean submitted = sub.isPresent();
            boolean isLateSubmission = sub.map(com.moovpark.moovparkbackend.models.AssignmentSubmission::isLate).orElse(false);
            if (submitted) hwSubmitted++;
            if (isLateSubmission) hwLate++;
            var m = new java.util.LinkedHashMap<String, Object>();
            m.put("title", a.getTitle());
            m.put("submitted", submitted);
            m.put("late", isLateSubmission);
            m.put("grade", sub.map(com.moovpark.moovparkbackend.models.AssignmentSubmission::getGrade).orElse(null));
            m.put("feedback", names.apply(sub.map(com.moovpark.moovparkbackend.models.AssignmentSubmission::getFeedback).orElse(null)));
            homeworkItems.add(m);
        }
        // Đếm/tỉ lệ tính trên TOÀN BỘ bài trong kỳ; `items` gửi tối đa 10 bài GẦN NHẤT (tránh
        // phình token với lớp giao bài tập dày) — assignments đã ORDER BY assignedAt ASC.
        var homeworkItemsSample = homeworkItems.size() > 10
                ? homeworkItems.subList(homeworkItems.size() - 10, homeworkItems.size()) : homeworkItems;
        var homework = assignments.isEmpty() ? null
                : java.util.Map.of("assigned", assignments.size(), "submitted", hwSubmitted, "late", hwLate, "items", homeworkItemsSample);

        // Tên bài học lớp đã học trong kỳ — grounding next_steps vào chủ đề THẬT.
        var lessonsCovered = classScheduleLessonRepository.findLessonTitlesByClassIdAndDateRange(request.classId(), periodFrom, periodTo);

        // Micro-note GV ghi mỗi buổi điểm danh (Mục 2 — nguồn quan sát thật duy nhất giữa 2 kỳ
        // báo cáo). Tối đa 20 dòng gần nhất tránh phình token với lớp học lâu.
        var sessionNotesAll = attendanceRepository.findSessionNotesByStudentAndClassInRange(request.studentId(), request.classId(), periodFrom, periodTo);
        var sessionNotes = names.apply(sessionNotesAll.size() > 20 ? sessionNotesAll.subList(sessionNotesAll.size() - 20, sessionNotesAll.size()) : sessionNotesAll);

        // Ưu tiên ngôn ngữ PH TỰ CHỌN ở family-web — trước đây `lang` chỉ nhận
        // request.lang() = ngôn ngữ GIAO DIỆN của GV/admin đang bấm "AI gợi ý"
        // (teacher-web/moovpark-web gửi locale của chính họ), nên GV Việt viết
        // cho PH nước ngoài vẫn ra tiếng Việt. Parent.preferredLang null (PH
        // chưa từng đổi ngôn ngữ) → giữ request.lang() (override thủ công nếu
        // có) → cuối cùng mới fallback sourceLang tenant.
        String parentLang = student.getParentId() == null ? null
                : parentRepository.findById(student.getParentId()).map(p -> p.getPreferredLang()).orElse(null);
        String lang = parentLang != null && !parentLang.isBlank() ? parentLang
                : request.lang() != null && !request.lang().isBlank() ? request.lang()
                : partnerRepository.findById(rootTenantId).map(p -> p.getSourceLang()).orElse("en");
        Integer age = student.getDateOfBirth() == null ? null
                : java.time.Period.between(student.getDateOfBirth(), java.time.LocalDate.now()).getYears();

        // LinkedHashMap (không Map.of) vì cần value null (age/level/term có thể null).
        var studentNode = new java.util.LinkedHashMap<String, Object>();
        studentNode.put("placeholder", "{{child}}");
        studentNode.put("age", age);
        studentNode.put("gender", student.getGender() == null ? null : student.getGender().name().substring(0, 1));
        var course = new java.util.LinkedHashMap<String, Object>();
        course.put("title", template != null ? template.getTitle() : clazz.getClassName());
        course.put("level", request.level() != null ? request.level() : (template != null ? template.getLevel() : null));
        course.put("term", request.term() != null ? request.term() : (template != null ? template.getTerm() : null));

        var body = new java.util.LinkedHashMap<String, Object>();
        // Danh tính tenant — ai-service cần để TÍNH CREDIT cho đúng ví.
        //
        // WHY gửi cả hai: `root_id` là ví (cấp + chặn ở root), `partner_id` là node
        // thật sự phát sinh (để còn trả lời được "chi nhánh nào đốt hết credit của
        // cả chuỗi"). Thiếu root_id thì nháp báo cáo không thuộc về ai và chạy MIỄN
        // PHÍ — đây là hành động ĐẮT NHẤT trong rate card, nên đó là lỗ hổng doanh
        // thu chứ không phải thiếu sót nhỏ.
        body.put("root_id", rootTenantId);
        body.put("partner_id", branchId != null ? branchId : rootTenantId);
        body.put("lang", lang);
        body.put("period_type", sessionReport ? "SESSION" : "TERM");
        body.put("session_date", sessionReport ? request.sessionDate().toString() : null);
        body.put("student", studentNode);
        body.put("course", course);
        body.put("criteria", rows.stream().map(r -> {
            var m = new java.util.LinkedHashMap<String, Object>();
            m.put("section", r.section());
            m.put("label", r.label());
            m.put("type", r.type() == null ? "TEXT" : r.type());
            m.put("value", names.apply(r.value()));
            m.put("max", r.max());
            return m;
        }).toList());
        body.put("section_scores", scores.stream()
                .map(sc -> java.util.Map.<String, Object>of("section", sc.section(), "score", sc.score())).toList());
        body.put("section_scores_previous", previousScores.stream()
                .map(sc -> java.util.Map.<String, Object>of("section", sc.section(), "score", sc.score())).toList());
        body.put("attendance", attendance);
        body.put("moovpass", java.util.Map.of("scans", scans, "period_days", sessionReport ? 1 : 60));
        body.put("homework", homework);
        body.put("lessons_covered", lessonsCovered);
        body.put("session_notes", sessionNotes);
        body.put("teacher_notes", names.apply(request.teacherNotes()));
        body.put("previous_report_summary", previous);

        var json = aiServiceClient.reportDraft(body);
        String childName = student.getFullName() == null ? "" : student.getFullName();
        java.util.function.Function<String, String> fill = t -> t == null ? null : t.replace("{{child}}", childName);
        java.util.function.Function<String, List<String>> list = k -> {
            var n = json.get(k);
            if (n == null || !n.isArray()) return List.of();
            var out = new java.util.ArrayList<String>();
            n.forEach(x -> out.add(fill.apply(x.asText())));
            return out;
        };
        return new AiDraftResponse(
                fill.apply(json.path("comment").asText("")),
                list.apply("strengths"), list.apply("improvements"), list.apply("next_steps"),
                scores.stream().map(sc -> new com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore(
                        sc.section(), sc.score())).toList(),
                previousScores);
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore> previousSectionScores(
            Integer studentId, Integer classId, Integer periodId, Integer rootTenantId, Integer branchId) {
        studentScopeGuard.assertInScope(studentId, rootTenantId, branchId);
        // Đang soạn phiếu kỳ: "kỳ trước" là bản đã phát hành của kỳ trước cùng chương trình (luật 7).
        if (periodId != null && classId != null) {
            var previous = periodReportService.previousPublished(studentId, classId, periodId,
                    new com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor(
                            null, rootTenantId, branchId, null, false, false));
            return previous == null ? List.of() : previous.scores();
        }
        // Chưa có report hiện tại (đang chấm report MỚI) → không exclude, không giới hạn
        // thời điểm: lấy report gần nhất bất kể lúc nào.
        return sectionScoresOfReport(findPreviousReport(studentId, rootTenantId, null, null));
    }

    /**
     * Report gần nhất TRƯỚC ĐÓ của cùng HS (cùng tenant) có nội dung dùng được (comment hoặc
     * results) — nguồn chung cho "tiến bộ so với kỳ trước" (prompt AI) VÀ overlay radar 2 kỳ
     * (Mục 1). `excludeReportId`/`beforeCreatedAt` NULL khi đang NHÁP (report hiện tại chưa tồn
     * tại) → lấy report mới nhất bất kể thời điểm; khi XEM 1 report đã lưu thì loại chính nó và
     * chỉ tính report tạo TRƯỚC nó (không lấy report tương lai làm "kỳ trước").
     */
    private Report findPreviousReport(Integer studentId, Integer rootTenantId, Integer excludeReportId, java.time.LocalDateTime beforeCreatedAt) {
        return reportRepository.findByStudentIdAndRootTenantId(studentId, rootTenantId).stream()
                .filter(r -> excludeReportId == null || !excludeReportId.equals(r.getId()))
                .filter(r -> beforeCreatedAt == null || (r.getCreatedAt() != null && r.getCreatedAt().isBefore(beforeCreatedAt)))
                .filter(r -> (r.getComment() != null && !r.getComment().isBlank()) || (r.getResults() != null && !r.getResults().isEmpty()))
                .max(java.util.Comparator.comparing(Report::getCreatedAt,
                        java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())))
                .orElse(null);
    }

    /** Report gần nhất theo ngày nghiệp vụ, dùng khi đang nháp một báo cáo theo buổi. */
    private Report findPreviousReportBeforeDate(Integer studentId, Integer rootTenantId, java.time.LocalDate beforeDate) {
        return reportRepository.findByStudentIdAndRootTenantId(studentId, rootTenantId).stream()
                .filter(r -> (r.getComment() != null && !r.getComment().isBlank())
                        || (r.getResults() != null && !r.getResults().isEmpty()))
                .filter(r -> {
                    var date = r.getSessionDate() != null ? r.getSessionDate()
                            : r.getCreatedAt() != null ? r.getCreatedAt().toLocalDate() : null;
                    return date != null && date.isBefore(beforeDate);
                })
                .max(java.util.Comparator.comparing(r -> r.getSessionDate() != null ? r.getSessionDate()
                        : r.getCreatedAt().toLocalDate()))
                .orElse(null);
    }

    /** Null / SESSION qua; TERM bị từ chối kèm chỉ dẫn sang API phiếu kỳ. */
    private void assertSessionReport(String periodType) {
        if (periodType != null && !periodType.isBlank() && !"SESSION".equalsIgnoreCase(periodType.trim())) {
            throw new BusinessException("Term report cards are created inside an academic period: use /api/period-reports.");
        }
    }

    private ReportSummary toSummary(Report r) {
        return new ReportSummary(
                r.getId(),
                r.getStudent() != null ? r.getStudent().getFullName() : null,
                r.getTeacher() != null ? r.getTeacher().getFullName() : null,
                r.getClassEntity() != null ? r.getClassEntity().getClassName() : null,
                r.getProgram() != null ? r.getProgram().getName() : null,
                r.getComment(), r.getFileUrl(),
                r.getSessionDate(), r.getCreatedAt(),
                r.getStatus(), r.isAiDraftUsed(), r.getAiDraftEditRatio(),
                r.getApprovedAt(), r.getApprovedByUserId()
        );
    }

    private ReportDetail toDetail(Report r) {
        return new ReportDetail(
                r.getId(),
                r.getClassId(),
                r.getClassEntity() != null ? r.getClassEntity().getClassName() : null,
                r.getProgramId(),
                r.getProgram() != null ? r.getProgram().getName() : null,
                r.getStudentId(),
                r.getStudent() != null ? r.getStudent().getFullName() : null,
                r.getTeacherId(),
                r.getTeacher() != null ? r.getTeacher().getFullName() : null,
                r.getReportTemplateId(),
                r.getLevel(),
                r.getPeriodType(), r.getTerm(),
                r.getComment(), r.getFileUrl(), r.getResults(),
                r.getSessionDate(), r.getCreatedAt(), r.getUpdatedAt(),
                r.getStatus(), r.isAiDraftUsed(), r.getAiDraftEditRatio(),
                r.getApprovedAt(), r.getApprovedByUserId(),
                r.getAiStrengths() != null ? r.getAiStrengths() : List.of(),
                r.getAiImprovements() != null ? r.getAiImprovements() : List.of(),
                r.getAiNextSteps() != null ? r.getAiNextSteps() : List.of(),
                sectionScoresOfReport(r),
                sectionScoresOfReport(findPreviousReport(r.getStudentId(), r.getRootTenantId(), r.getId(), r.getCreatedAt()))
        );
    }

    /**
     * Điểm radar (0–1/section) của 1 report đã lưu — dùng cả lúc XEM report (current + previous
     * overlay) lẫn lúc NHÁP AI (`generateAiDraft.previousScores`). Cùng công thức
     * `ReportAiDraftSupport` để radar lúc xem khớp radar lúc chấm. `r` null hoặc không có
     * template/results (free-text, report trước chưa từng chấm theo mẫu) → rỗng, không lỗi.
     */
    private List<com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore> sectionScoresOfReport(Report r) {
        if (r == null || r.getReportTemplateId() == null || r.getRootTenantId() == null) return List.of();
        var template = reportTemplateRepository
                .findWithSectionsByIdAndRootTenantId(r.getReportTemplateId(), r.getRootTenantId())
                .orElse(null);
        if (template == null) return List.of();
        var rows = ReportAiDraftSupport.flatten(template, r.getResults());
        return ReportAiDraftSupport.sectionScores(rows).stream()
                .map(sc -> new com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore(sc.section(), sc.score()))
                .toList();
    }
}
