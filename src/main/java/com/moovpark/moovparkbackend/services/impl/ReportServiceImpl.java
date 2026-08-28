package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportSummary;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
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

        // TERM → giữ term, bỏ sessionDate; SESSION → ngược lại. Tránh dữ liệu lẫn lộn.
        String periodType = normalizePeriod(request.periodType());
        boolean session = "SESSION".equals(periodType);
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
                .build();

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

        if (request.reportTemplateId() != null) report.setReportTemplateId(request.reportTemplateId());
        if (request.level() != null) report.setLevel(request.level());
        if (request.periodType() != null) report.setPeriodType(normalizePeriod(request.periodType()));
        if (request.term() != null) report.setTerm(request.term());
        if (request.comment() != null) report.setComment(request.comment());
        if (request.results() != null) report.setResults(request.results());
        // WHY check != null thay vi overwrite truc tiep: PATCH-style partial update —
        // client khong gui sessionDate → giu nguyen gia tri cu. Muon clear → gui
        // explicit null se bi bo qua o day; neu can clear, them flag rieng.
        if (request.sessionDate() != null) report.setSessionDate(request.sessionDate());

        if (file != null && !file.isEmpty()) {
            fileService.deleteFile(report.getFileUrl());
            report.setFileUrl(fileService.saveFile(file, "reports"));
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
    private String normalizePeriod(String v) {
        if (v == null) return "TERM";
        String up = v.trim().toUpperCase();
        return ("SESSION".equals(up) || "TERM".equals(up)) ? up : "TERM";
    }

    private ReportSummary toSummary(Report r) {
        return new ReportSummary(
                r.getId(),
                r.getStudent() != null ? r.getStudent().getFullName() : null,
                r.getTeacher() != null ? r.getTeacher().getFullName() : null,
                r.getClassEntity() != null ? r.getClassEntity().getClassName() : null,
                r.getProgram() != null ? r.getProgram().getName() : null,
                r.getComment(), r.getFileUrl(),
                r.getSessionDate(), r.getCreatedAt()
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
                r.getSessionDate(), r.getCreatedAt(), r.getUpdatedAt()
        );
    }
}
