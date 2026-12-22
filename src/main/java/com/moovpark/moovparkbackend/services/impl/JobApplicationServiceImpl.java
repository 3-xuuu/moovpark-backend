package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.BulkStageResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.HireResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.services.talent.TalentMatchScorer;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobApplicationStageChangedEvent;
import com.moovpark.moovparkbackend.services.JobApplicationSubmittedEvent;
import com.moovpark.moovparkbackend.services.TalentHireAccountCreatedEvent;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.PayrollService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.talentwallet.TalentPlacementService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletGuard;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
import com.moovpark.moovparkbackend.utils.JobApplicationExportI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobApplicationServiceImpl implements JobApplicationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostRepository jobPostRepository;
    private final TalentProfileRepository talentProfileRepository;
    private final com.moovpark.moovparkbackend.services.talent.TalentFileLinks fileLinks;
    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.TalentCertificateRepository talentCertificateRepository;
    private final JobCategoryRepository jobCategoryRepository;
    private final JobInterviewRepository jobInterviewRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordGeneratorService passwordGenerator;
    private final FileService fileService;
    private final EmailService emailService;
    private final PlanQuotaValidator quotaValidator;
    private final ApplicationEventPublisher eventPublisher;
    private final com.moovpark.moovparkbackend.services.DelegationGuard delegationGuard;
    private final com.moovpark.moovparkbackend.services.talent.TalentPosterAccess posterAccess;
    private final com.moovpark.moovparkbackend.services.talent.TalentOpenInterviews openInterviews;
    private final TalentWalletGuard talentWalletGuard;
    private final TalentPlacementService talentPlacementService;
    private final com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy talentWalletPolicy;
    private final PayrollService payrollService;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private final com.moovpark.moovparkbackend.services.talentwallet.TalentFeeRateService talentFeeRateService;

    /** Tin không còn nhận hồ sơ (hết hạn, hoặc add-on Talent của trung tâm đã hết): câu báo dành cho ứng viên. */
    public static final String JOB_CLOSED = "TALENT_JOB_CLOSED";

    /**
     * Base URL public của chính backend — CV/video lưu local storage chỉ có
     * relative path (mirror FileServiceImpl "wwwroot pattern"), phải nối tiền
     * tố này mới thành link bấm được trong Excel. Cloudinary URL đã tuyệt đối
     * sẵn nên bỏ qua (xem resolvePublicUrl). Mirror getFileUrl() phía FE
     * (image-utils.ts) — 2 nơi phải đồng bộ logic nếu 1 bên đổi.
     */
    @org.springframework.beans.factory.annotation.Value("${app.backend.url:https://api.moovpark.com}")
    private String backendUrl;

    // ══════════════════════════════════════════════════════════
    //                    PUBLIC — APPLY
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional
    public void apply(String jobPostSlug, String talentEmail, MultipartFile cvFile) {
        var jobPost = jobPostRepository.findBySlugAndStatus(jobPostSlug, JobPostStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found or not published."));
        // Add-on của trung tâm hết hạn: tin đã bị ẩn khỏi trang công khai (JobPostServiceImpl). Ai còn giữ link cũ thì nhận câu
        // báo dành cho ứng viên, không phải câu "mở Subscription để gia hạn" viết cho trung tâm (TALENT_PLAN B14).
        if (!posterAccess.canRecruit(jobPost.getPartnerId())) {
            throw new BusinessException(JOB_CLOSED, "This job posting is no longer accepting applications.");
        }

        // Tin hết hạn VẪN hiện trên /jobs (gắn nhãn, không biến mất im lặng) nhưng
        // không nhận hồ sơ mới — center chưa kịp bấm Đóng tin không có nghĩa là còn
        // tuyển. Search public không lọc theo expiresAt nữa (xem publishedJobSpec).
        if (jobPost.getExpiresAt() != null && jobPost.getExpiresAt().isBefore(java.time.LocalDateTime.now())) {
            throw new BusinessException(JOB_CLOSED, "This job posting is no longer accepting applications.");
        }

        var profile = talentProfileRepository.findByEmail(talentEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Talent profile not found."));

        // CV mới gửi kèm được ghi vào hồ sơ TRƯỚC khi chấm đủ/thiếu: ứng viên đã
        // có tên + SĐT chỉ thiếu CV thì nộp kèm CV ngay tại đây là hợp lệ, bắt họ
        // quay lại trang hồ sơ tải lên rồi mới cho nộp là thừa một vòng.
        if (cvFile != null && !cvFile.isEmpty()) {
            String nextCv = fileService.saveDocumentFile(cvFile, "talent-cv", 10 * 1024 * 1024);
            fileService.deletePrivateFile(profile.getCvUrl());
            profile.setCvUrl(nextCv);
            talentProfileRepository.save(profile);
        }

        if (!profile.isComplete()) {
            throw new BusinessException(
                    "Please complete your profile (full name, phone number and CV) before applying.");
        }

        if (jobApplicationRepository.existsByJobPostIdAndTalentProfileId(jobPost.getId(), profile.getId())) {
            throw new BusinessException("You have already applied to this job post.");
        }

        var application = JobApplication.builder()
                .jobPostId(jobPost.getId())
                .talentProfileId(profile.getId())
                .stage(ApplicationStage.NEW)
                // Chụp lúc ứng tuyển: hire() đọc lại cột này, không tính lại (TALENT_PLAN B2).
                .existingMember(isExistingMember(profile, rootOf(jobPost.getPartnerId())))
                .build();
        jobApplicationRepository.save(application);

        // AFTER_COMMIT (xem JobApplicationEmailListener) — báo center chủ tin qua email.
        eventPublisher.publishEvent(new JobApplicationSubmittedEvent(application.getId()));
        log.info("JobApplication created: jobPost={}, talentProfile={}", jobPost.getId(), profile.getId());
    }

    // ══════════════════════════════════════════════════════════
    //                    PARTNER ADMIN — KANBAN
    // ══════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public Page<JobApplicationSummary> listApplications(Integer jobPostId, Integer partnerId, Pageable pageable) {
        JobPost jobPost = findOwnedJobPost(jobPostId, partnerId);
        Integer hiringRootId = rootOf(jobPost.getPartnerId());
        boolean lite = posterAccess.isLite(jobPost.getPartnerId());
        Page<JobApplication> applications = jobApplicationRepository.findByJobPostIdOrderByCreatedAtDesc(jobPostId, pageable);

        var profileIds = applications.getContent().stream().map(JobApplication::getTalentProfileId).distinct().toList();
        Map<Integer, TalentProfile> profilesById = profileIds.isEmpty() ? Map.of()
                : talentProfileRepository.findAllById(profileIds).stream()
                        .collect(java.util.stream.Collectors.toMap(TalentProfile::getId, p -> p));

        var certificates = certificatesOf(profilesById.keySet());
        return applications.map(app -> {
            TalentProfile profile = profilesById.get(app.getTalentProfileId());
            return toSummary(app, profile, profile != null && existingMemberOf(app, profile, hiringRootId), jobPost,
                    certificates.getOrDefault(app.getTalentProfileId(), List.of()), lite);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobApplicationSummary> summarize(List<JobApplication> applications, Map<Integer, JobPost> jobsById) {
        if (applications.isEmpty()) return List.of();
        Map<Integer, TalentProfile> profilesById = talentProfileRepository
                .findAllById(applications.stream().map(JobApplication::getTalentProfileId).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(TalentProfile::getId, p -> p));
        var certificates = certificatesOf(profilesById.keySet());
        java.util.Set<Integer> litePartnerIds = partnerRepository.findAllById(jobsById.values().stream()
                        .map(JobPost::getPartnerId).distinct().toList()).stream()
                .filter(posterAccess::usesLiteRules).map(Partner::getId).collect(java.util.stream.Collectors.toSet());
        return applications.stream().map(app -> {
            TalentProfile profile = profilesById.get(app.getTalentProfileId());
            JobPost jobPost = jobsById.get(app.getJobPostId());
            boolean existingMember = profile != null && jobPost != null
                    && existingMemberOf(app, profile, rootOf(jobPost.getPartnerId()));
            boolean lite = jobPost != null && litePartnerIds.contains(jobPost.getPartnerId());
            return toSummary(app, profile, existingMember, jobPost, certificates.getOrDefault(app.getTalentProfileId(), List.of()), lite);
        }).toList();
    }

    @Override
    @Transactional
    public void moveStage(Integer jobPostId, Integer applicationId, Integer partnerId, ApplicationStage stage, String note) {
        JobApplicationService.assertManualStageAllowed(stage);
        assertTalentWrite(partnerId);
        var jobPost = findOwnedJobPost(jobPostId, partnerId);
        var application = findApplication(jobPostId, applicationId);
        application.moveTo(stage);
        if (note != null) application.setNote(note);
        jobApplicationRepository.save(application);
        openInterviews.afterStageChange(application, jobPost);

        // AFTER_COMMIT (xem JobApplicationEmailListener) — báo candidate qua email.
        eventPublisher.publishEvent(new JobApplicationStageChangedEvent(applicationId, stage));
    }

    @Override
    @Transactional
    public BulkStageResult bulkMoveStage(Integer jobPostId, Integer partnerId, List<Integer> applicationIds, ApplicationStage stage) {
        // Từ chối cả lô (không bỏ qua từng dòng): HIRED không bao giờ hợp lệ ở đây, người gọi cần biết để dùng nút Hire.
        JobApplicationService.assertManualStageAllowed(stage);
        assertTalentWrite(partnerId);
        var jobPost = findOwnedJobPost(jobPostId, partnerId);
        int moved = 0;
        int skipped = 0;
        // Hồ sơ của cả lô: 1 câu (trước: 1 câu mỗi id). Cùng điều kiện với findApplication:
        // đúng id VÀ thuộc đúng tin tuyển dụng, không thì bỏ qua dòng đó.
        Map<Integer, JobApplication> byId = new HashMap<>();
        jobApplicationRepository.findAllById(applicationIds.stream().filter(Objects::nonNull).distinct().toList())
                .forEach(a -> byId.put(a.getId(), a));
        for (Integer applicationId : applicationIds) {
            try {
                var application = byId.get(applicationId);
                if (application == null || !Objects.equals(application.getJobPostId(), jobPostId)) {
                    throw new ResourceNotFoundException("Application not found.");
                }
                application.moveTo(stage);
                jobApplicationRepository.save(application);
                openInterviews.afterStageChange(application, jobPost);
                // Mirror moveStage() — mỗi hồ sơ chuyển thật sự phải kích cùng
                // email candidate, bulk không phải đường tắt né thông báo.
                eventPublisher.publishEvent(new JobApplicationStageChangedEvent(applicationId, stage));
                moved++;
            } catch (BusinessException | ResourceNotFoundException e) {
                // Hồ sơ đã terminal (HIRED/REJECTED) hoặc không thuộc tin này —
                // bỏ qua từng dòng thay vì hỏng cả batch (rollback toàn bộ vì 1
                // hồ sơ lỗi sẽ rất khó chịu khi chọn 30 dòng cùng lúc).
                skipped++;
            }
        }
        return new BulkStageResult(moved, skipped);
    }

    @Override
    @Transactional
    public void markViewed(Integer jobPostId, Integer applicationId, Integer partnerId) {
        assertTalentWrite(partnerId);
        findOwnedJobPost(jobPostId, partnerId);
        var application = findApplication(jobPostId, applicationId);
        application.setViewedAt(java.time.LocalDateTime.now());
        jobApplicationRepository.save(application);
    }

    // ══════════════════════════════════════════════════════════
    //                    EXPORT EXCEL
    // ══════════════════════════════════════════════════════════

    private static final DateTimeFormatter EXPORT_DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    @Transactional(readOnly = true)
    public byte[] exportApplicationsExcel(Integer jobPostId, Integer partnerId, List<Integer> applicationIds,
                                           String lang, String exportedByName) {
        JobPost jobPost = findOwnedJobPost(jobPostId, partnerId);

        List<JobApplication> all = jobApplicationRepository
                .findByJobPostIdOrderByCreatedAtDesc(jobPostId, Pageable.unpaged()).getContent();
        // ids != tin này (typo/tenant khác) bị lọc bỏ ÂM THẦM ở đây, không phải lỗi —
        // ownership thật sự vẫn nằm ở "all" (đã lọc theo jobPostId phía trên).
        List<JobApplication> targets = (applicationIds == null || applicationIds.isEmpty())
                ? all
                : all.stream().filter(a -> applicationIds.contains(a.getId())).toList();
        return writeApplicationsWorkbook(targets, Map.of(jobPostId, jobPost), false, lang, exportedByName);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportApplicationsAcrossJobs(List<JobApplication> applications, Map<Integer, JobPost> jobsById,
                                               String lang, String exportedByName) {
        return writeApplicationsWorkbook(applications, jobsById, true, lang, exportedByName);
    }

    /** {@code acrossJobs} = thêm cột tin tuyển và mức khớp (màn "Tất cả ứng viên"). */
    private byte[] writeApplicationsWorkbook(List<JobApplication> targets, Map<Integer, JobPost> jobsById,
                                             boolean acrossJobs, String lang, String exportedByName) {
        Map<Integer, TalentProfile> profilesById = targets.isEmpty() ? Map.of()
                : talentProfileRepository.findAllById(
                        targets.stream().map(JobApplication::getTalentProfileId).distinct().toList())
                        .stream().collect(java.util.stream.Collectors.toMap(TalentProfile::getId, p -> p));

        // Buổi phỏng vấn GẦN NHẤT của mỗi hồ sơ (list đã ORDER BY scheduledAt DESC ở
        // repository) — cột export chỉ cần 1 dòng, không phải cả lịch sử nhiều vòng.
        Map<Integer, JobInterview> latestInterviewByApplication = targets.isEmpty() ? Map.of()
                : jobInterviewRepository
                        .findByJobApplicationIdInOrderByScheduledAtDesc(targets.stream().map(JobApplication::getId).toList())
                        .stream().collect(java.util.stream.Collectors.toMap(
                                JobInterview::getJobApplicationId, iv -> iv, (first, dup) -> first));

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            CellStyle headerStyle = ExcelImportSupport.headerStyle(wb);
            Sheet sheet = wb.createSheet(JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.SHEET_NAME));

            List<String> headers = new ArrayList<>();
            if (acrossJobs) headers.add(JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_JOB));
            headers.addAll(List.of(
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_NAME),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_HEADLINE),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_EMAIL),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_PHONE),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_YEARS_EXP),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_STAGE),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_APPLIED_AT),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_VIEWED),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_RATING),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_NOTE),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_CV_URL),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_VIDEO_URL),
                    JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_INTERVIEW_AT)));
            if (acrossJobs) headers.add(JobApplicationExportI18n.t(lang, JobApplicationExportI18n.Key.H_MATCH));
            ExcelImportSupport.writeHeader(sheet, headers.toArray(new String[0]), headerStyle);

            int rowIdx = 1;
            java.util.Set<Integer> litePartnerIds = partnerRepository.findAllById(jobsById.values().stream()
                            .map(JobPost::getPartnerId).distinct().toList()).stream()
                    .filter(posterAccess::usesLiteRules).map(Partner::getId).collect(java.util.stream.Collectors.toSet());
            for (JobApplication app : targets) {
                TalentProfile profile = profilesById.get(app.getTalentProfileId());
                JobInterview interview = latestInterviewByApplication.get(app.getId());
                JobPost jobPost = jobsById.get(app.getJobPostId());
                Row row = sheet.createRow(rowIdx++);
                int col = 0;
                if (acrossJobs) setCell(row, col++, jobPost == null ? null : jobPost.getTitle());
                setCell(row, col++, profile == null ? null : profile.getFullName());
                setCell(row, col++, profile == null ? null : profile.getHeadline());
                // Cùng quy tắc che liên hệ với Kanban: file Excel không phải đường vòng lấy SĐT/email trước vòng Đề nghị.
                // Tổ chức áp luật Lite (kể cả Lite đã nâng cấp chưa có add-on): người đã ứng tuyển thì liên hệ hiện luôn.
                boolean revealContact = app.getStage().revealsContact()
                        || (jobPost != null && litePartnerIds.contains(jobPost.getPartnerId()));
                setCell(row, col++, profile == null || !revealContact ? null : profile.getEmail());
                setCell(row, col++, profile == null || !revealContact ? null : profile.getPhone());
                setCell(row, col++, profile == null ? null : profile.getYearsExp());
                setCell(row, col++, JobApplicationExportI18n.stageLabel(lang, app.getStage()));
                setCell(row, col++, app.getCreatedAt() == null ? null : app.getCreatedAt().format(EXPORT_DT_FMT));
                setCell(row, col++, JobApplicationExportI18n.t(lang, app.getViewedAt() != null
                        ? JobApplicationExportI18n.Key.YES : JobApplicationExportI18n.Key.NO));
                setCell(row, col++, app.getRating());
                setCell(row, col++, app.getNote());
                // Link có chữ ký, hết hạn sau 15 phút như trên Kanban: file Excel hay bị gửi tiếp, không được mang link CV vĩnh viễn.
                setCell(row, col++, profile == null ? null : fileLinks.link(profile.getCvUrl()));
                setCell(row, col++, resolvePublicUrl(profile == null ? null : profile.getVideoUrl()));
                setCell(row, col++, interview == null || interview.getScheduledAt() == null
                        ? null : interview.getScheduledAt().format(EXPORT_DT_FMT));
                if (acrossJobs) {
                    var match = profile == null || jobPost == null ? null : TalentMatchScorer.score(jobPost, profile);
                    setCell(row, col, match == null ? null : match.score());
                }
            }

            // Dòng truy vết — cách data 1 dòng trống cho dễ phân biệt, không lẫn vào
            // dữ liệu ứng viên nếu ai đó sort/filter cột trong Excel sau khi tải về.
            rowIdx++;
            Row footer = sheet.createRow(rowIdx);
            footer.createCell(0).setCellValue(JobApplicationExportI18n.t(
                    lang, JobApplicationExportI18n.Key.EXPORTED_BY,
                    exportedByName == null ? "" : exportedByName,
                    LocalDateTime.now().format(EXPORT_DT_FMT)));

            wb.write(os);
            return os.toByteArray();
        } catch (java.io.IOException e) {
            log.error("Failed to export job applications Excel ({} rows): {}", targets.size(), e.getMessage(), e);
            throw new IllegalStateException("Could not export applications", e);
        }
    }

    /** Số/text vào đúng kiểu ô — mirror setCell ở AttendanceReportServiceImpl. */
    private static void setCell(Row row, int col, Object value) {
        Cell cell = row.createCell(col);
        if (value == null) {
            cell.setBlank();
        } else if (value instanceof Number n) {
            cell.setCellValue(n.doubleValue());
        } else {
            cell.setCellValue(String.valueOf(value));
        }
    }

    /**
     * CV/video lưu Cloudinary đã là URL tuyệt đối → giữ nguyên. Lưu local storage
     * chỉ có relative path → nối {@code backendUrl}. Mirror getFileUrl() phía FE
     * (image-utils.ts) vì export chạy server-side, không đi qua code đó được.
     */
    private String resolvePublicUrl(String stored) {
        if (stored == null || stored.isBlank()) return null;
        if (stored.startsWith("http://") || stored.startsWith("https://")) return stored;
        return backendUrl + (stored.startsWith("/") ? stored : "/" + stored);
    }

    @Override
    @Transactional
    public HireResult hire(Integer jobPostId, Integer applicationId, Integer partnerId,
                           StaffRole staffRoleOverride, boolean callerIsOwner, Integer classId,
                           java.math.BigDecimal teacherPayPerSession) {
        assertTalentWrite(partnerId);
        if (posterAccess.isLite(partnerId)) {
            // Lite không có danh sách giáo viên, xếp lớp, phí 5% hay ví: chỉ đánh dấu đã tuyển (markHiredLite).
            throw new BusinessException("TALENT_LITE_USE_MARK_HIRED",
                    "Talent Lite organisations mark applicants as hired without creating MoovOS accounts.");
        }
        var jobPost = findOwnedJobPost(jobPostId, partnerId);
        Integer hiringPartnerId = jobPost.getPartnerId();
        // Gốc tenant luôn qua resolveTenantRootId: tin của chi nhánh vẫn trừ ví của trung tâm gốc.
        Integer hiringRootId = partnerRepository.findById(hiringPartnerId)
                .map(Partner::resolveTenantRootId).orElse(hiringPartnerId);
        var application = findApplication(jobPostId, applicationId);
        var profile = talentProfileRepository.findById(application.getTalentProfileId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent profile not found."));

        // Người đã làm ở trung tâm trước khi ứng tuyển thì không do Talent mang tới: không tính phí, không cần số dư.
        // Đọc ảnh chụp lúc ứng tuyển; tính lại tại đây thì trung tâm tạo trước giáo viên trùng email là né được phí (B2).
        boolean existingMember = existingMemberOf(application, profile, hiringRootId);
        if (classId != null && existingMember) {
            throw new BusinessException("TALENT_EXISTING_TEACHER",
                    "This person already works at your center, so no Talent fee applies. Assign the class from the class page.");
        }

        if (jobPost.getJobCategoryId() == null) {
            throw new BusinessException(
                    "This job post has no job title yet — edit the post to choose a job title before hiring.");
        }
        var category = jobCategoryRepository.findById(jobPost.getJobCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found."));

        // Category không cần tài khoản (Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo trì)
        // — KHÔNG tạo User, KHÔNG hỏi vai trò hệ thống (không có quyền nào để gán).
        // Mirror StaffServiceImpl.createStaff nhánh needsSystemAccount=false.
        if (!category.isNeedsSystemAccount()) {
            return hireWithoutAccount(application, profile, category, hiringPartnerId, applicationId, jobPostId);
        }

        boolean isTeacherHire = category.getTrack() == JobCategoryTrack.TEACHER;
        StaffRole effectiveStaffRole = isTeacherHire ? null : resolveEffectiveStaffRole(category, staffRoleOverride);
        // ROLE-AUDIT H5: HR chỉ hire vào vai trò trong HR_ASSIGNABLE (không ACCOUNTANT, không HR).
        // Hire giáo viên không có vai trò staff (effectiveStaffRole = null): Set.of(...).contains(null) ném NPE, nên bỏ qua.
        if (!callerIsOwner && !isTeacherHire && !StaffRole.HR_ASSIGNABLE.contains(effectiveStaffRole)) {
            throw new ForbiddenException(
                    "Only the school owner can grant the role " + effectiveStaffRole + ". Please ask the school owner to approve this application.");
        }
        UserRole newUserRole = isTeacherHire ? UserRole.TEACHER : mapStaffRoleToUserRole(effectiveStaffRole);

        // Gia sư do Talent mang tới (ví đang bật): mọi lần Hired đều mở placement, kể cả khi chưa giao lớp, để phí đi theo gia sư ở
        // mọi lớp trung tâm xếp sau này. Căn cứ phí là lương mỗi buổi nên Hired gia sư Talent bắt buộc nhập lương. Chủ trung tâm và
        // HR đều làm được (UAT 7.2.4): HR vốn đã quản lý bảng lương nên nhập mức lương lúc tuyển không mở thêm quyền mới.
        // Kiểm tra trước khi tạo tài khoản để lỗi không để lại tài khoản thừa.
        boolean chargeable = isTeacherHire && !existingMember && talentWalletPolicy.isEnabled();
        Long feeBase = null;
        if (chargeable) {
            // Lương gia sư khác loại tiền ví (SG/TH/EU: ví USD, lương tiền địa phương) thì chưa có cách tính phí: báo ngay, trước khi
            // bắt trung tâm nạp ví hay nhập lương (B4). Không quy đổi tỷ giá.
            talentPlacementService.assertFeeCurrencySupported(hiringRootId);
            // Ví phí Talent hết số dư thì không giao thêm gia sư mới từ Talent (Kanban và lớp đang chạy không bị chặn). Chỉ chặn
            // hire có tính phí: tuyển nhân viên, người sẵn có của trung tâm, hay trung tâm phí 0% không trừ gì từ ví (B6, B7).
            if (talentFeeRateService.rateFor(hiringRootId) > 0) talentWalletGuard.assertCanSpend(hiringRootId);
            feeBase = talentPlacementService.feeBaseFromPay(hiringRootId, teacherPayPerSession);
        } else if (classId != null) {
            if (!isTeacherHire) throw new BusinessException("Only tutor hires can be assigned to a class.");
            // Ví tắt: không có nơi tính phí nên không giao lớp qua Talent (báo đúng lỗi cầu chì pháp lý).
            talentWalletPolicy.assertTopUpAllowed();
        }

        boolean createdNewAccount;
        User user;
        if (profile.getConvertedUserId() != null) {
            user = userRepository.findById(profile.getConvertedUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found."));
            // Hồ sơ đã được hire ở một trung tâm khác thì tài khoản đó không thuộc trung tâm này: không dùng lại, nếu không
            // assignRole sẽ ghi đè Teacher của trung tâm kia (1 gia sư = 1 trung tâm ở giai đoạn này).
            assertBelongsToTenant(user, hiringRootId, profile.getEmail());
            createdNewAccount = false;
        } else {
            User existing = findExistingAccount(profile.getEmail());
            if (existing != null) {
                assertBelongsToTenant(existing, hiringRootId, profile.getEmail());
                // Người của chính trung tâm ứng tuyển thêm vị trí khác — dùng lại
                // tài khoản đang có, chỉ gắn thêm vai trò mới ở assignRole(). KHÔNG ghi convertedUserId: cột đó chỉ
                // dành cho tài khoản do Talent tạo, là dấu hiệu để tính phí Talent (xem isExistingMember).
                user = existing;
                createdNewAccount = false;
            } else {
                user = createUserForHire(profile, newUserRole);
                profile.setConvertedUserId(user.getId());
                talentProfileRepository.save(profile);
                createdNewAccount = true;
            }
        }

        // Teacher thuộc trung tâm gốc (rootTenantId), kể cả khi tin do chi nhánh đăng; Staff thì ở đúng đơn vị đăng tin (B8).
        assignRole(user, profile, category, effectiveStaffRole, newUserRole, hiringPartnerId, hiringRootId);

        if (teacherPayPerSession != null) {
            if (!isTeacherHire) throw new BusinessException("Only tutor hires can have a pay per session.");
            var payee = teacherRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));
            // Hợp đồng ký với đơn vị trả lương buổi dạy: lớp được giao ở chi nhánh tự chạy lương thì ký ở chi nhánh đó.
            Integer teachingNodeId = classId == null ? hiringPartnerId
                    : classRepository.findById(classId).map(ClassEntity::getPartnerId).orElse(hiringPartnerId);
            payrollService.openTeacherContract(hiringRootId, payee.getId(), teacherPayPerSession, teachingNodeId);
        }

        Integer placementId = null;
        if (chargeable) {
            var teacher = teacherRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher not found."));
            placementId = talentPlacementService.place(hiringRootId, teacher, classId, feeBase, applicationId).getId();
        }

        application.moveTo(ApplicationStage.HIRED);
        jobApplicationRepository.save(application);

        log.info("JobApplication hired: application={}, jobPost={}, user={}, category={}, existingMember={}",
                applicationId, jobPostId, user.getId(), category.getCode(), existingMember);
        return new HireResult(applicationId, user.getId(), newUserRole.name(), createdNewAccount, placementId, existingMember);
    }

    /**
     * Ứng viên đã là giáo viên / nhân viên của trung tâm từ trước (tài khoản không do Talent tạo). Tài khoản Talent tạo lúc Hired
     * luôn được ghi vào {@code convertedUserId}; người sẵn có thì không, nên hồ sơ có {@code convertedUserId} luôn là gia sư Talent.
     */
    private boolean isExistingMember(TalentProfile profile, Integer rootId) {
        if (profile.getConvertedUserId() != null) return false;
        User existing = findExistingAccount(profile.getEmail());
        return existing != null && belongsToTenant(existing, rootId);
    }

    /** Ảnh chụp lúc ứng tuyển; hồ sơ nộp trước cột {@code existing_member} (NULL) thì tính lại như trước. */
    private boolean existingMemberOf(JobApplication application, TalentProfile profile, Integer rootId) {
        if (application.getExistingMember() != null) return application.getExistingMember();
        return isExistingMember(profile, rootId);
    }

    /** Trung tâm gốc của đơn vị đăng tin (tin của chi nhánh thuộc trung tâm gốc). */
    private Integer rootOf(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(Partner::resolveTenantRootId).orElse(partnerId);
    }

    /**
     * Nhánh hire cho category needsSystemAccount=false — tạo Staff KHÔNG tài
     * khoản trực tiếp từ TalentProfile (danh tính lưu vào cột fallback, xem
     * Staff.java), không đụng User/UserRole. userId=null trong HireResult báo
     * FE biết đây không phải 1 tài khoản đăng nhập được.
     */
    private HireResult hireWithoutAccount(JobApplication application, TalentProfile profile, JobCategory category,
                                           Integer partnerId, Integer applicationId, Integer jobPostId) {
        quotaValidator.assertCanAdd(QuotaResource.STAFF, partnerId);
        var staff = Staff.builder()
                .partnerId(partnerId)
                .role(null)
                .position(profile.getHeadline())
                .jobCategoryId(category.getId())
                .fullNameFallback(profile.getFullName())
                .emailFallback(profile.getEmail())
                .phoneFallback(profile.getPhone())
                .isActive(true)
                .build();
        staffRepository.save(staff);

        application.moveTo(ApplicationStage.HIRED);
        jobApplicationRepository.save(application);

        // Nhánh này KHÔNG tạo tài khoản nên không có email credential nào khác báo
        // tin — gửi thẳng thư chúc mừng ở đây (mirror createUserForHire, cũng gửi
        // trong transaction vì sendEmail đã @Async, không chặn request).
        if (profile.getEmail() != null && !profile.getEmail().isBlank()) {
            String body = EmailLayout.p("Hi " + esc(profile.getFullName()) + ",")
                    + EmailLayout.p("You have been hired for the <strong>" + esc(category.getName())
                            + "</strong> position. Welcome aboard.")
                    + EmailLayout.table("Position", esc(category.getName()))
                    + EmailLayout.p("The center will contact you directly with onboarding details.")
                    + EmailLayout.signature();
            // Reply-To = email trung tâm: ứng viên hỏi về nhận việc thì tới trung tâm.
            emailService.sendEmail(profile.getEmail(), "You're hired — " + category.getName(),
                    EmailLayout.wrap("Congratulations, you're hired", body),
                    partnerRepository.findById(partnerId).map(Partner::getEmail).orElse(null));
        }

        log.info("JobApplication hired (no-account staff): application={}, jobPost={}, category={}",
                applicationId, jobPostId, category.getCode());
        return new HireResult(applicationId, null, category.getName(), false, null, false);
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE HELPERS
    // ══════════════════════════════════════════════════════════

    private void assertTalentWrite(Integer partnerId) {
        posterAccess.assertCanRecruit(partnerId);
    }

    @Override
    @Transactional
    public void markHiredLite(Integer applicationId, Integer partnerId) {
        if (!posterAccess.isLite(partnerId)) {
            throw new BusinessException("Use the hire endpoint for MoovOS centers.");
        }
        Integer jobPostId = jobPostIdOf(applicationId);
        var jobPost = findOwnedJobPost(jobPostId, partnerId);
        var application = findApplication(jobPostId, applicationId);
        // Lite: chỉ đổi trạng thái — không tạo tài khoản giáo viên, không xếp lớp, không phí 5%, không chạm ví.
        application.moveTo(ApplicationStage.HIRED);
        jobApplicationRepository.save(application);
        openInterviews.afterStageChange(application, jobPost);
        // Cùng email báo ứng viên như khi kéo thẻ (JobApplicationEmailListener, AFTER_COMMIT).
        eventPublisher.publishEvent(new JobApplicationStageChangedEvent(applicationId, ApplicationStage.HIRED));
        log.info("Lite JobApplication marked hired: application={}, jobPost={}", applicationId, jobPostId);
    }

    @Override
    @Transactional(readOnly = true)
    public Integer jobPostIdOf(Integer applicationId) {
        return jobApplicationRepository.findById(applicationId)
                .map(JobApplication::getJobPostId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
    }

    private JobPost findOwnedJobPost(Integer jobPostId, Integer partnerId) {
        delegationGuard.assertDelegated(partnerId,
                com.moovpark.moovparkbackend.models.enums.DelegatedCapability.MANAGE_RECRUITMENT);
        return jobPostRepository.findOwnedOrChildJobPost(jobPostId, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
    }

    private JobApplication findApplication(Integer jobPostId, Integer applicationId) {
        return jobApplicationRepository.findByIdAndJobPostId(applicationId, jobPostId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
    }

    /**
     * Tài khoản đã tồn tại mang email này, null nếu chưa có.
     *
     * <p>PHẢI tra CẢ username LẪN email: chỉ user do chính luồng hire sinh ra mới
     * có {@code username == email}. User tạo tay hoặc import Excel thường có
     * username riêng ("gv001") — chỉ kiểm username sẽ lọt, rồi vỡ ở ràng buộc
     * UNIQUE của cột email và trả 500 mù cho người đăng tin.</p>
     */
    private User findExistingAccount(String email) {
        return userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.findByUsername(email).orElse(null));
    }

    /**
     * Chỉ cho tái dùng tài khoản khi người đó ĐÃ thuộc chính tenant đang tuyển
     * (Staff của center/zone con, hoặc Teacher trong pool của center).
     *
     * <p>WHY chặn phần còn lại: trùng email có thể là người của trung tâm khác,
     * là phụ huynh, hoặc đơn giản là gõ nhầm. Gắn bừa vào tài khoản đó = cấp
     * quyền vận hành tenant này cho người ngoài.</p>
     */
    private void assertBelongsToTenant(User existing, Integer partnerId, String email) {
        if (!belongsToTenant(existing, partnerId)) {
            throw new BusinessException(
                    ("Email \"%s\" already has an account in the system but does not belong to your center. "
                            + "Ask the candidate to use another email, or contact a MoovPark administrator "
                            + "if this person really belongs to your center.").formatted(email));
        }
    }

    private boolean belongsToTenant(User existing, Integer partnerId) {
        boolean isStaffHere = staffRepository.findByUserId(existing.getId())
                .filter(s -> belongsToScope(s.getPartnerId(), partnerId))
                .isPresent();
        boolean isTeacherHere = teacherRepository.findByUserId(existing.getId())
                .filter(t -> partnerId.equals(t.getRootTenantId()))
                .isPresent();
        return isStaffHere || isTeacherHere;
    }

    /** Staff có thể nằm ở chính root hoặc ở chi nhánh con — mirror StaffRepository root-scope. */
    private boolean belongsToScope(Integer staffPartnerId, Integer rootPartnerId) {
        if (staffPartnerId == null) return false;
        if (staffPartnerId.equals(rootPartnerId)) return true;
        return partnerRepository.findById(staffPartnerId)
                .map(p -> rootPartnerId.equals(p.getParentId()))
                .orElse(false);
    }

    /** Tạo User mới cho ứng viên trúng tuyển — mirror TeacherManagementServiceImpl.applyAsTeacher. */
    private User createUserForHire(TalentProfile profile, UserRole userRole) {
        String rawPassword = passwordGenerator.generate(16);
        var user = User.builder()
                .username(profile.getEmail())
                .email(profile.getEmail())
                .phoneNumber(profile.getPhone())
                .fullName(profile.getFullName())
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(userRole))
                .build();
        userRepository.save(user);

        // Thư chứa mật khẩu chỉ gửi SAU KHI hire commit (JobApplicationEmailListener, AFTER_COMMIT). Gửi ngay ở đây thì một lỗi
        // phía sau (quota, trùng lịch lớp, placement...) rollback tài khoản nhưng ứng viên vẫn nhận mật khẩu của tài khoản không có thật.
        eventPublisher.publishEvent(new TalentHireAccountCreatedEvent(
                profile.getEmail(), profile.getEmail(), rawPassword, userRole.name()));
        return user;
    }

    /** Branch theo category.track: TEACHER -> Teacher entity; STAFF -> Staff(role=effectiveStaffRole). */
    private void assignRole(User user, TalentProfile profile, JobCategory category,
                             StaffRole effectiveStaffRole, UserRole newUserRole, Integer partnerId, Integer rootId) {
        // Tài khoản tạo mới đã mang sẵn role (createUserForHire), nhưng tài khoản
        // TÁI DÙNG thì chưa: lễ tân cũ trúng tuyển vị trí học vụ mà roles vẫn chỉ
        // có RECEPTION thì đăng nhập xong vẫn ra quyền lễ tân, không vào được
        // trang học vụ. Thêm role mới vào (giữ role cũ — họ có thể kiêm nhiệm).
        if (!user.getRoles().contains(newUserRole)) {
            user.getRoles().add(newUserRole);
            userRepository.save(user);
        }

        if (category.getTrack() == JobCategoryTrack.TEACHER) {
            quotaValidator.assertCanAdd(QuotaResource.TEACHER, partnerId);
            var existingTeacher = teacherRepository.findByUserId(user.getId());
            if (existingTeacher.isPresent()) {
                // Đã là Teacher (hire lần nữa vào tin GV khác của cùng center) —
                // cập nhật chức danh theo tin mới nhất, không tạo dòng thứ hai.
                var teacher = existingTeacher.get();
                // Không ghi đè Teacher của trung tâm khác (invariant: 1 teacher = 1 rootTenantId).
                if (!rootId.equals(teacher.getRootTenantId())) {
                    throw new BusinessException("This tutor already belongs to another center.");
                }
                teacher.setJobCategoryId(category.getId());
                teacherRepository.save(teacher);
                return;
            }
            var teacher = Teacher.builder()
                    .userId(user.getId())
                    .rootTenantId(rootId)
                    .fullName(profile.getFullName())
                    .email(profile.getEmail())
                    .phoneNumber(profile.getPhone())
                    .areaOfExpertise(profile.getHeadline())
                    .yearsOfExperience(profile.getYearsExp() == null ? null : String.valueOf(profile.getYearsExp()))
                    .tellUs(profile.getBio())
                    .jobCategoryId(category.getId())
                    .isActive(true)
                    .build();
            teacherRepository.save(teacher);
            return;
        }

        // Đã là nhân viên ở đây (ứng tuyển thêm vị trí khác) → ĐỔI vai trò trên bản
        // ghi cũ, tuyệt đối KHÔNG tạo dòng thứ hai: StaffRepository#findByUserId trả
        // Optional và được gọi ngay lúc đăng nhập (TokenClaimsBuilder), nên 2 Staff
        // active cùng userId sẽ ném NonUniqueResultException — người vừa trúng tuyển
        // mất luôn khả năng đăng nhập.
        var existingStaff = staffRepository.findByUserIdAndPartnerId(user.getId(), partnerId);
        if (existingStaff.isPresent()) {
            var staff = existingStaff.get();
            staff.setRole(effectiveStaffRole);
            staff.setJobCategoryId(category.getId());
            if (profile.getHeadline() != null) staff.setPosition(profile.getHeadline());
            staff.setActive(true);
            staffRepository.save(staff);
            return;
        }

        quotaValidator.assertCanAdd(QuotaResource.STAFF, partnerId);
        var staff = Staff.builder()
                .userId(user.getId())
                .partnerId(partnerId)
                .role(effectiveStaffRole)
                .position(profile.getHeadline())
                .jobCategoryId(category.getId())
                .isActive(true)
                .build();
        staffRepository.save(staff);
    }

    /**
     * Category không có defaultStaffRole (Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo
     * trì — không role hệ thống nào khớp ngữ nghĩa) → người duyệt BẮT BUỘC chọn
     * tay lúc Hire, mirror hành vi cũ của JobRoleKind.OTHER.
     */
    private StaffRole resolveEffectiveStaffRole(JobCategory category, StaffRole staffRoleOverride) {
        if (category.getDefaultStaffRole() != null) return category.getDefaultStaffRole();
        if (staffRoleOverride == null) {
            throw new BusinessException(
                    ("Job title \"%s\" has no default system role — choose the role to grant the candidate.")
                            .formatted(category.getName()));
        }
        return staffRoleOverride;
    }

    private UserRole mapStaffRoleToUserRole(StaffRole staffRole) {
        return switch (staffRole) {
            case RECEPTION -> UserRole.RECEPTION;
            case ACADEMIC -> UserRole.ACADEMIC;
            case SALES -> UserRole.SALES;
            case ACCOUNTANT -> UserRole.ACCOUNTANT;
            case HR -> UserRole.HR;
            case GATE_SCANNER -> UserRole.GATE_SCANNER;
            case CASHIER -> UserRole.CASHIER;
        };
    }

    /** Chứng chỉ của nhiều hồ sơ trong một câu truy vấn, nhóm theo hồ sơ. */
    private Map<Integer, List<com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView>> certificatesOf(
            java.util.Collection<Integer> profileIds) {
        if (profileIds.isEmpty()) return Map.of();
        return talentCertificateRepository.findByTalentProfileIdInOrderByIdAsc(profileIds).stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        com.moovpark.moovparkbackend.models.TalentCertificate::getTalentProfileId,
                        java.util.stream.Collectors.mapping(
                                com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView::of,
                                java.util.stream.Collectors.toList())));
    }

    private JobApplicationSummary toSummary(JobApplication app, TalentProfile profile, boolean existingMember, JobPost jobPost,
                                            List<com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView> certificates,
                                            boolean liteEmployer) {
        // SĐT/email chỉ hiện từ OFFER (xem ApplicationStage.revealsContact). CV vẫn hiện: trung tâm cần CV để sàng lọc.
        // Talent Lite: ứng viên tự ứng tuyển vào tin của tổ chức thì liên hệ hiện ngay từ NEW (TALENT_PLAN "Mở liên hệ",
        // user chốt 2026-11-20) — Lite không thu phí 5% nên không có gì để né.
        boolean revealContact = liteEmployer || app.getStage().revealsContact();
        return new JobApplicationSummary(
                app.getId(), app.getTalentProfileId(), app.getStage(),
                profile == null ? null : profile.getFullName(),
                profile == null || !revealContact ? null : profile.getEmail(),
                profile == null || !revealContact ? null : profile.getPhone(),
                profile == null ? null : profile.getHeadline(),
                profile == null ? null : profile.getYearsExp(),
                profile == null ? null : fileLinks.link(profile.getCvUrl()),
                profile == null ? null : profile.getVideoUrl(),
                app.getNote(), app.getRating(), app.getCreatedAt(), app.getRespondedAt(), app.getViewedAt(), existingMember,
                profile == null ? List.of() : TalentTutoringCodes.split(profile.getSubjects()),
                profile == null ? List.of() : TalentTutoringCodes.split(profile.getGradeLevels()),
                certificates.stream().map(c -> new com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView(
                        c.id(), c.name(), fileLinks.link(c.fileUrl()), c.verified())).toList(),
                profile != null && profile.getIdentityVerifiedAt() != null,
                profile != null && profile.isTeachOnline(),
                profile == null ? List.of() : TalentTutoringCodes.split(profile.getAvailability()),
                profile == null ? null : TalentMatchScorer.score(jobPost, profile),
                !revealContact);
    }
}
