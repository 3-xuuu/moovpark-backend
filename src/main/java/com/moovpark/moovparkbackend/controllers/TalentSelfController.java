package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.services.talent.TalentMatchScorer;
import com.moovpark.moovparkbackend.services.talent.TalentMatchScorer.MatchScore;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Hồ sơ + đơn ứng tuyển của chính ứng viên đang đăng nhập — talent.moovpark.com/me/**.
 * Mirror AffiliateSelfController (principal là UserDetails email-only, tra ngược
 * bảng TalentProfile qua email vì talent_profiles không gắn users).
 */
@RestController
@RequestMapping("/api/talent")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Talent - Self", description = "Hồ sơ & đơn ứng tuyển của ứng viên đang đăng nhập")
public class TalentSelfController {

    private final TalentProfileRepository talentProfileRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostRepository jobPostRepository;
    private final PartnerRepository partnerRepository;
    private final FileService fileService;
    private final com.moovpark.moovparkbackend.services.JobInterviewService interviewService;
    private final ProGuidePassTokenFactory tokenFactory;
    private final HybeLiveSessionClient hybeLiveClient;
    private final com.moovpark.moovparkbackend.repositories.SavedJobRepository savedJobRepository;
    private final com.moovpark.moovparkbackend.services.JobApplicationService jobApplicationService;
    private final com.moovpark.moovparkbackend.repositories.TalentCertificateRepository certificateRepository;

    private final com.moovpark.moovparkbackend.services.talent.TalentPrivacyService privacyService;
    private final com.moovpark.moovparkbackend.repositories.TalentSavedSearchRepository savedSearchRepository;
    private final com.moovpark.moovparkbackend.repositories.TalentRosterRepository rosterRepository;
    private final com.moovpark.moovparkbackend.services.talent.TalentPublicTutorService publicTutorService;

    @Operation(summary = "Hồ sơ của chính ứng viên đang đăng nhập")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    public ResponseEntity<ProfileView> me(@AuthenticationPrincipal UserDetails principal) {
        TalentProfile profile = resolveSelf(principal);
        return ResponseEntity.ok(ProfileView.of(profile, certificateRepository.findByTalentProfileIdOrderByIdAsc(profile.getId())));
    }

    @DeleteMapping("/me/cv")
    @Transactional
    public ResponseEntity<Void> deleteCv(@AuthenticationPrincipal UserDetails principal) {
        privacyService.deleteCv(resolveSelf(principal));
        return ResponseEntity.noContent().build();
    }

    /** Một dòng "đăng hộ": trung tâm nào, trạng thái, ngày đồng ý. Không có email mời hay hash. */
    public record ExportRosterEntry(Integer partnerId, String status, java.time.LocalDateTime invitedAt, java.time.LocalDateTime consentedAt,
                                    java.time.LocalDateTime withdrawnAt) {}

    public record ExportSavedSearch(String name, String keyword, String country, String province, String groupCode,
                                    String employmentType, String subject, String gradeLevel, boolean online, boolean emailAlerts,
                                    java.time.LocalDateTime createdAt) {}

    /** Toàn bộ dữ liệu cá nhân ứng viên đang giữ, để người dùng tải về (quyền truy cập dữ liệu). */
    public record DataExport(java.time.LocalDateTime exportedAt, ProfileView profile, List<ApplicationView> applications,
                             List<InterviewView> interviews, List<SavedJobView> savedJobs, List<ExportSavedSearch> savedSearches,
                             List<ExportRosterEntry> roster) {}

    @Operation(summary = "Tải toàn bộ dữ liệu cá nhân của chính ứng viên (JSON)")
    @GetMapping("/me/export")
    @Transactional(readOnly = true)
    public ResponseEntity<DataExport> exportMe(@AuthenticationPrincipal UserDetails principal) {
        TalentProfile profile = resolveSelf(principal);
        var certs = certificateRepository.findByTalentProfileIdOrderByIdAsc(profile.getId());
        var searches = savedSearchRepository.findByTalentProfileIdOrderByCreatedAtDescIdDesc(profile.getId()).stream()
                .map(x -> new ExportSavedSearch(x.getName(), x.getKeyword(), x.getCountry(), x.getProvince(), x.getGroupCode(),
                        x.getEmploymentType() == null ? null : x.getEmploymentType().name(), x.getSubject(), x.getGradeLevel(),
                        x.isOnline(), x.isNotify(), x.getCreatedAt())).toList();
        var roster = rosterRepository.findByTalentProfileIdOrderByIdDesc(profile.getId()).stream()
                .map(r -> new ExportRosterEntry(r.getPartnerId(), r.getStatus().name(), r.getInvitedAt(), r.getConsentedAt(), r.getWithdrawnAt())).toList();
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"moov-network-my-data.json\"")
                .header("Cache-Control", "private, no-store, max-age=0")
                .body(new DataExport(java.time.LocalDateTime.now(), ProfileView.of(profile, certs),
                        myApplications(principal).getBody(), myInterviews(principal).getBody(),
                        mySavedJobs(principal).getBody(), searches, roster));
    }

    public record EraseRequest(@jakarta.validation.constraints.Pattern(regexp = "DELETE") String confirmation) {}

    @DeleteMapping("/me")
    @Transactional
    public ResponseEntity<Void> eraseMe(@AuthenticationPrincipal UserDetails principal,
            @jakarta.validation.Valid @RequestBody EraseRequest request) {
        if (!"DELETE".equals(request.confirmation())) throw new BusinessException("Confirm deletion with DELETE.");
        privacyService.erase(resolveSelf(principal));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Cập nhật hồ sơ ứng viên")
    @PutMapping("/me")
    @Transactional
    public ResponseEntity<ProfileView> updateMe(
            @AuthenticationPrincipal UserDetails principal,
            @jakarta.validation.Valid @org.springframework.web.bind.annotation.RequestBody UpdateProfileRequest request) {
        TalentProfile profile = resolveSelf(principal);

        if (request.fullName() != null && !request.fullName().isBlank()) profile.setFullName(request.fullName());
        if (request.phone() != null) profile.setPhone(request.phone());
        if (request.headline() != null) profile.setHeadline(request.headline());
        if (request.yearsExp() != null) profile.setYearsExp(request.yearsExp());
        if (request.bio() != null) profile.setBio(request.bio());
        if (request.skills() != null) profile.setSkills(String.join(",", request.skills()));
        if (request.videoUrl() != null) profile.setVideoUrl(request.videoUrl());
        if (request.country() != null) profile.setCountry(request.country());
        if (request.province() != null) profile.setProvince(request.province());
        if (request.openToWork() != null) profile.setOpenToWork(request.openToWork());
        if (request.subjects() != null) profile.setSubjects(TalentTutoringCodes.subjects(request.subjects()));
        if (request.gradeLevels() != null) profile.setGradeLevels(TalentTutoringCodes.gradeLevels(request.gradeLevels()));
        if (Boolean.TRUE.equals(request.clearTeachLocation())) {
            profile.setTeachLatitude(null);
            profile.setTeachLongitude(null);
        } else if (request.teachLatitude() != null || request.teachLongitude() != null) {
            TalentTutoringCodes.assertCoordinates(request.teachLatitude(), request.teachLongitude());
            // Làm tròn ~1 km TRƯỚC khi lưu: toạ độ chính xác của gia sư không bao giờ vào DB.
            profile.setTeachLatitude(TalentTutoringCodes.roundCoordinate(request.teachLatitude()));
            profile.setTeachLongitude(TalentTutoringCodes.roundCoordinate(request.teachLongitude()));
        }
        if (request.teachRadiusKm() != null) profile.setTeachRadiusKm(request.teachRadiusKm());
        if (request.teachOnline() != null) profile.setTeachOnline(request.teachOnline());
        if (request.availability() != null) profile.setAvailability(TalentTutoringCodes.scheduleSlots(request.availability()));
        // Công tắc công khai áp SAU các trường khác: kiểm tên, môn, openToWork, nội dung headline/bio theo giá trị mới.
        publicTutorService.applyPublicSetting(profile, request.publicProfile());
        publicTutorService.assertStillSafe(profile);
        // KHÔNG cho tự sửa: email (định danh đăng nhập), convertedUserId (chỉ set lúc Hire).
        talentProfileRepository.save(profile);

        log.info("Talent self-updated profile: id={}", profile.getId());
        return ResponseEntity.ok(ProfileView.of(profile, certificateRepository.findByTalentProfileIdOrderByIdAsc(profile.getId())));
    }

    /**
     * Điểm khớp của ứng viên đang đăng nhập với các tin {@code slugs} (tối đa 50), cho
     * thẻ việc làm và trang chi tiết. Tin không khai dữ liệu lớp gia sư không có trong kết quả.
     */
    @Operation(summary = "Điểm khớp của ứng viên với các tin tuyển")
    @GetMapping("/me/job-matches")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, MatchScore>> jobMatches(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam List<String> slugs) {
        TalentProfile profile = resolveSelf(principal);
        List<String> requested = slugs.stream().distinct().limit(50).toList();
        Map<String, MatchScore> result = new java.util.LinkedHashMap<>();
        for (JobPost jp : jobPostRepository.findBySlugInAndStatus(requested, JobPostStatus.PUBLISHED)) {
            MatchScore score = TalentMatchScorer.score(jp, profile);
            if (score != null) result.put(jp.getSlug(), score);
        }
        return ResponseEntity.ok(result);
    }

    private static final int MAX_CERTIFICATES = 20;

    /**
     * Thêm một chứng chỉ, file PDF hoặc ảnh tuỳ chọn (tối đa 10 MB). Admin MoovPark xác minh sau khi xem file;
     * sửa chứng chỉ = xoá rồi thêm lại, nên chứng chỉ đã sửa luôn phải xác minh lại.
     */
    @Operation(summary = "Thêm chứng chỉ (kèm file tuỳ chọn)")
    @PostMapping(value = "/me/certificates", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<ProfileView> addCertificate(
            @AuthenticationPrincipal UserDetails principal,
            @RequestPart("name") String name,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        TalentProfile profile = resolveSelf(principal);
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty() || trimmed.length() > 200) {
            throw new BusinessException("Enter the certificate name (up to 200 characters).");
        }
        if (certificateRepository.countByTalentProfileId(profile.getId()) >= MAX_CERTIFICATES) {
            throw new BusinessException("You can add up to " + MAX_CERTIFICATES + " certificates.");
        }
        String fileUrl = null;
        if (file != null && !file.isEmpty()) {
            fileUrl = "application/pdf".equals(file.getContentType())
                    ? fileService.saveDocumentFile(file, "talent-certificates", 10 * 1024 * 1024)
                    : saveCertificateImage(file);
        }
        certificateRepository.save(com.moovpark.moovparkbackend.models.TalentCertificate.builder()
                .talentProfileId(profile.getId()).name(trimmed).fileUrl(fileUrl).build());
        return ResponseEntity.ok(ProfileView.of(profile, certificateRepository.findByTalentProfileIdOrderByIdAsc(profile.getId())));
    }

    @Operation(summary = "Xoá chứng chỉ")
    @DeleteMapping("/me/certificates/{certificateId}")
    @Transactional
    public ResponseEntity<ProfileView> deleteCertificate(
            @AuthenticationPrincipal UserDetails principal, @PathVariable Integer certificateId) {
        TalentProfile profile = resolveSelf(principal);
        var certificate = certificateRepository.findByIdAndTalentProfileId(certificateId, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found."));
        certificateRepository.delete(certificate);
        if (certificate.getFileUrl() != null) fileService.deletePrivateFile(certificate.getFileUrl());
        return ResponseEntity.ok(ProfileView.of(profile, certificateRepository.findByTalentProfileIdOrderByIdAsc(profile.getId())));
    }

    /** Ảnh chứng chỉ: chỉ nhận ảnh (saveImageFile còn nhận video, không hợp ở đây). */
    private String saveCertificateImage(MultipartFile file) {
        if (file.getContentType() == null || !file.getContentType().startsWith("image/")) {
            throw new BusinessException("Upload the certificate as a PDF or an image.");
        }
        return fileService.saveImageFile(file, "talent-certificates", 10 * 1024 * 1024);
    }

    @Operation(summary = "Upload ảnh đại diện (JPG, PNG, WebP; tối đa 5MB). Ảnh cũ bị xoá")
    @PostMapping(value = "/me/avatar", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<ProfileView> uploadAvatar(
            @AuthenticationPrincipal UserDetails principal,
            @RequestPart("file") MultipartFile file) {
        TalentProfile profile = resolveSelf(principal);
        String previous = profile.getAvatarUrl();
        profile.setAvatarUrl(fileService.saveImageFile(file, "talent-avatars", 5 * 1024 * 1024));
        talentProfileRepository.save(profile);
        if (previous != null) fileService.deleteFile(previous);
        return ResponseEntity.ok(ProfileView.of(profile, certificateRepository.findByTalentProfileIdOrderByIdAsc(profile.getId())));
    }

    @Operation(summary = "Xoá ảnh đại diện")
    @DeleteMapping("/me/avatar")
    @Transactional
    public ResponseEntity<ProfileView> deleteAvatar(@AuthenticationPrincipal UserDetails principal) {
        TalentProfile profile = resolveSelf(principal);
        String previous = profile.getAvatarUrl();
        profile.setAvatarUrl(null);
        talentProfileRepository.save(profile);
        if (previous != null) fileService.deleteFile(previous);
        return ResponseEntity.ok(ProfileView.of(profile, certificateRepository.findByTalentProfileIdOrderByIdAsc(profile.getId())));
    }

    @Operation(summary = "Upload CV (PDF) — trả URL để gắn vào hồ sơ qua PUT /me")
    @PostMapping(value = "/me/cv", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<Map<String, String>> uploadCv(
            @AuthenticationPrincipal UserDetails principal,
            @RequestPart("file") MultipartFile file) {
        TalentProfile profile = resolveSelf(principal);
        String url = fileService.saveDocumentFile(file, "talent-cv", 10 * 1024 * 1024);
        fileService.deletePrivateFile(profile.getCvUrl());
        profile.setCvUrl(url);
        talentProfileRepository.save(profile);
        return ResponseEntity.ok(Map.of("url", url));
    }

    /**
     * Nộp hồ sơ vào 1 JobPost — BẮT BUỘC đăng nhập (JWT chain /api/talent/**).
     *
     * <p>Trước 2026-08-04 đây là endpoint public (/api/public/job-posts/{slug}/apply),
     * nhận fullName/email/phone thẳng từ body — ai cũng nộp được dưới email người
     * khác. Giờ danh tính lấy từ JWT, ứng viên phải OTP đăng nhập trước, và service
     * chặn nếu hồ sơ chưa đủ tên+SĐT+CV (TalentProfile#isComplete).</p>
     */
    @Operation(summary = "Nộp hồ sơ vào 1 tin tuyển dụng (yêu cầu đăng nhập)")
    @PostMapping(value = "/jobs/{slug}/apply", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<Void> applyToJob(
            @AuthenticationPrincipal UserDetails principal,
            @PathVariable String slug,
            @RequestPart(value = "cvFile", required = false) MultipartFile cvFile) {
        TalentProfile profile = resolveSelf(principal);
        jobApplicationService.apply(slug, profile.getEmail(), cvFile);
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).build();
    }

    @Operation(summary = "Đơn ứng tuyển của chính ứng viên đang đăng nhập")
    @GetMapping("/me/applications")
    @Transactional(readOnly = true)
    public ResponseEntity<List<ApplicationView>> myApplications(@AuthenticationPrincipal UserDetails principal) {
        TalentProfile profile = resolveSelf(principal);
        List<JobApplication> applications =
                jobApplicationRepository.findByTalentProfileIdOrderByCreatedAtDesc(profile.getId());

        Map<Integer, JobPost> jobPosts = jobPostRepository
                .findAllById(applications.stream().map(JobApplication::getJobPostId).distinct().toList())
                .stream().collect(Collectors.toMap(JobPost::getId, jp -> jp));
        Map<Integer, String> centerNames = partnerRepository
                .findAllById(jobPosts.values().stream().map(JobPost::getPartnerId).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, Partner::getName));

        return ResponseEntity.ok(applications.stream()
                .map(app -> {
                    JobPost jp = jobPosts.get(app.getJobPostId());
                    return new ApplicationView(
                            app.getId(),
                            jp != null ? jp.getSlug() : null,
                            jp != null ? jp.getTitle() : null,
                            jp != null ? centerNames.get(jp.getPartnerId()) : null,
                            app.getStage(),
                            app.getCreatedAt());
                })
                .toList());
    }

    @Operation(summary = "Tin tuyển dụng đã lưu")
    @GetMapping("/me/saved-jobs")
    @Transactional(readOnly = true)
    public ResponseEntity<List<SavedJobView>> mySavedJobs(@AuthenticationPrincipal UserDetails principal) {
        TalentProfile profile = resolveSelf(principal);
        var saved = savedJobRepository.findByTalentProfileIdOrderByCreatedAtDesc(profile.getId());

        Map<Integer, JobPost> jobPosts = jobPostRepository
                .findAllById(saved.stream().map(com.moovpark.moovparkbackend.models.SavedJob::getJobPostId).toList())
                .stream().collect(Collectors.toMap(JobPost::getId, jp -> jp));
        Map<Integer, Partner> centers = partnerRepository
                .findAllById(jobPosts.values().stream().map(JobPost::getPartnerId).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, p -> p));

        return ResponseEntity.ok(saved.stream()
                .map(s -> jobPosts.get(s.getJobPostId()))
                .filter(java.util.Objects::nonNull)
                .map(jp -> {
                    Partner center = centers.get(jp.getPartnerId());
                    return new SavedJobView(
                        jp.getId(), jp.getSlug(), jp.getTitle(),
                        center != null ? center.getName() : null,
                        center != null ? center.getAvatarUrl() : null,
                        jp.getEmploymentType(), jp.getSalaryMin(), jp.getSalaryMax(),
                        jp.getSalaryCurrency(), jp.getCountry(), jp.getProvince(),
                        // Tin đã đóng vẫn hiện trong danh sách đã lưu, nhưng gắn cờ để
                        // FE làm mờ + ẩn nút ứng tuyển — im lặng bỏ đi thì ứng viên
                        // tưởng hệ thống làm mất tin họ đánh dấu.
                        jp.getStatus() == com.moovpark.moovparkbackend.models.enums.JobPostStatus.PUBLISHED);
                })
                .toList());
    }

    /**
     * Nhận slug chứ không phải id: trang công khai chỉ biết slug (PublicJobDetail
     * cố ý không lộ id nội bộ), và slug là thứ đã nằm sẵn trên URL.
     */
    @Operation(summary = "Lưu / bỏ lưu 1 tin — trả về trạng thái sau thao tác")
    @PostMapping("/me/saved-jobs/{slug}/toggle")
    @Transactional
    public ResponseEntity<Map<String, Boolean>> toggleSavedJob(
            @AuthenticationPrincipal UserDetails principal,
            @PathVariable String slug) {
        TalentProfile profile = resolveSelf(principal);
        Integer jobPostId = jobPostRepository.findBySlug(slug)
                .map(JobPost::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));

        var existing = savedJobRepository.findByTalentProfileIdAndJobPostId(profile.getId(), jobPostId);
        if (existing.isPresent()) {
            savedJobRepository.delete(existing.get());
            return ResponseEntity.ok(Map.of("saved", false));
        }
        savedJobRepository.save(com.moovpark.moovparkbackend.models.SavedJob.builder()
                .talentProfileId(profile.getId())
                .jobPostId(jobPostId)
                .build());
        return ResponseEntity.ok(Map.of("saved", true));
    }

    @Operation(summary = "Lịch phỏng vấn của chính ứng viên đang đăng nhập")
    @GetMapping("/me/interviews")
    @Transactional(readOnly = true)
    public ResponseEntity<List<InterviewView>> myInterviews(@AuthenticationPrincipal UserDetails principal) {
        TalentProfile profile = resolveSelf(principal);
        List<JobInterview> interviews = interviewService.listForTalent(profile.getId());

        Map<Integer, JobApplication> applications = jobApplicationRepository
                .findAllById(interviews.stream().map(JobInterview::getJobApplicationId).distinct().toList())
                .stream().collect(Collectors.toMap(JobApplication::getId, a -> a));
        Map<Integer, JobPost> jobPosts = jobPostRepository
                .findAllById(applications.values().stream().map(JobApplication::getJobPostId).distinct().toList())
                .stream().collect(Collectors.toMap(JobPost::getId, jp -> jp));
        Map<Integer, String> centerNames = partnerRepository
                .findAllById(jobPosts.values().stream().map(JobPost::getPartnerId).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, Partner::getName));

        return ResponseEntity.ok(interviews.stream().map(iv -> {
            JobApplication app = applications.get(iv.getJobApplicationId());
            JobPost jp = app == null ? null : jobPosts.get(app.getJobPostId());
            return new InterviewView(
                    iv.getId(),
                    jp != null ? jp.getTitle() : null,
                    jp != null ? centerNames.get(jp.getPartnerId()) : null,
                    iv.getScheduledAt(), iv.getDurationMinutes(), iv.getNote(),
                    iv.getStatus(), iv.getHybeliveCode());
        }).toList());
    }

    /**
     * Token ProGuidePass để ứng viên vào phòng phỏng vấn.
     *
     * <p><b>WHY sub namespaced {@code "moovpark:talent:<profileId>"}:</b> ứng viên
     * KHÔNG có row trong {@code users}, và phải khác hẳn namespace của người phỏng
     * vấn ({@code moovpark:interviewer:<userId>}) để host-check bên HybeLive không
     * nhầm ứng viên thành chủ phòng.</p>
     */
    @Operation(summary = "Token vào phòng phỏng vấn (chỉ khi phòng đã mở)")
    @PostMapping("/me/interviews/{interviewId}/join-token")
    @Transactional(readOnly = true)
    public ResponseEntity<JoinTokenResponse> joinToken(
            @AuthenticationPrincipal UserDetails principal,
            @PathVariable Integer interviewId) {
        TalentProfile profile = resolveSelf(principal);
        JobInterview interview = interviewService.findOwnedByTalent(interviewId, profile.getId());

        if (interview.getHybeliveCode() == null || interview.getHybeliveCode().isBlank()) {
            throw new BusinessException("The interview room has not been opened yet. Please wait for the interviewer.");
        }

        String sub = "moovpark:talent:" + profile.getId();
        String token = tokenFactory.mintToken(sub, profile.getFullName(), profile.getFullName(), profile.getEmail());
        return ResponseEntity.ok(new JoinTokenResponse(
                token, hybeLiveClient.getBaseUrl(), tokenFactory.getAccessTokenMinutes(),
                interview.getHybeliveCode(), profile.getFullName()));
    }

    private TalentProfile resolveSelf(UserDetails principal) {
        if (principal == null) {
            throw new ResourceNotFoundException("Could not identify the signed-in candidate.");
        }
        var profile = org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ? talentProfileRepository.findByEmail(principal.getUsername())
                : talentProfileRepository.findByEmailForUpdate(principal.getUsername());
        return profile.orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found."));
    }

    public record ProfileView(
            Integer id, String email, String fullName, String phone, String headline,
            Integer yearsExp, String bio, List<String> skills, String cvUrl, String videoUrl,
            String country, String province, boolean openToWork,
            /** Server tự chấm (TalentProfile#isComplete) — FE đừng suy lại kẻo lệch luật khi đổi. */
            boolean profileComplete,
            List<String> subjects, List<String> gradeLevels,
            List<com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView> certificates,
            /** Admin MoovPark đã xác minh danh tính. */
            boolean identityVerified,
            /** Đã làm tròn ~1 km. Chỉ trả cho chính ứng viên. */
            Double teachLatitude, Double teachLongitude, Integer teachRadiusKm,
            boolean teachOnline, List<String> availability,
            /** Gia sư tự bật hiện ở /tutors (chỉ hiện khi đồng thời openToWork). */
            boolean publicProfile,
            /** Slug trang công khai, null nếu chưa từng bật. Xem trước ở /tutors/{publicSlug}. */
            String publicSlug,
            /** Ảnh đại diện (null nếu chưa có). */
            String avatarUrl) {

        static ProfileView of(TalentProfile p, List<com.moovpark.moovparkbackend.models.TalentCertificate> certificates) {
            List<String> skillList = p.getSkills() == null || p.getSkills().isBlank()
                    ? List.of()
                    : List.of(p.getSkills().split(","));
            return new ProfileView(p.getId(), p.getEmail(), p.getFullName(), p.getPhone(), p.getHeadline(),
                    p.getYearsExp(), p.getBio(), skillList, p.getCvUrl(), p.getVideoUrl(),
                    p.getCountry(), p.getProvince(), Boolean.TRUE.equals(p.getOpenToWork()),
                    p.isComplete(),
                    TalentTutoringCodes.split(p.getSubjects()), TalentTutoringCodes.split(p.getGradeLevels()),
                    certificates.stream().map(com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView::of).toList(),
                    p.getIdentityVerifiedAt() != null,
                    p.getTeachLatitude(), p.getTeachLongitude(), p.getTeachRadiusKm(),
                    p.isTeachOnline(), TalentTutoringCodes.split(p.getAvailability()),
                    p.isPublicProfile(), p.getPublicSlug(), p.getAvatarUrl());
        }
    }

    public record UpdateProfileRequest(
            @Size(max = 150) String fullName,
            /** Bắt buộc để nộp đơn (TalentProfile#isComplete) — trước đây không có ô này nên ứng viên không tự điền được. */
            @Size(max = 30) String phone,
            @Size(max = 150) String headline,
            Integer yearsExp,
            String bio,
            List<String> skills,
            /** Link video giới thiệu, chỉ http/https (chuỗi rỗng = xoá). Chặn javascript:/data: hiện ra thành link ở Kanban. */
            @Size(max = 500) @jakarta.validation.constraints.Pattern(regexp = "^$|^https?://\\S+$",
                    message = "videoUrl must be an http(s) link") String videoUrl,
            @Size(max = 2) String country,
            @Size(max = 120) String province,
            Boolean openToWork,
            /** Mã TutorSubject / GradeLevel / khung giờ. null = không đổi, rỗng = xoá. */
            List<String> subjects,
            List<String> gradeLevels,
            /** Server làm tròn ~1 km trước khi lưu. */
            Double teachLatitude,
            Double teachLongitude,
            /** true = xoá khu vực dạy (bỏ qua teachLatitude/Longitude). */
            Boolean clearTeachLocation,
            @Min(1) @Max(100) Integer teachRadiusKm,
            Boolean teachOnline,
            List<String> availability,
            /** true = hiện hồ sơ ở /tutors, false = ẩn, null = không đổi. */
            Boolean publicProfile) {
    }

    public record ApplicationView(
            Integer id, String jobSlug, String jobTitle, String centerName,
            com.moovpark.moovparkbackend.models.enums.ApplicationStage stage,
            LocalDateTime appliedAt) {
    }

    public record InterviewView(
            Integer id, String jobTitle, String centerName,
            LocalDateTime scheduledAt, Integer durationMinutes, String note,
            com.moovpark.moovparkbackend.models.enums.InterviewStatus status,
            String hybeliveCode) {
    }

    public record SavedJobView(
            Integer jobPostId, String slug, String title, String centerName, String centerLogoUrl,
            com.moovpark.moovparkbackend.models.enums.EmploymentType employmentType,
            Integer salaryMin, Integer salaryMax, String salaryCurrency,
            String country, String province,
            /** false = tin đã đóng/gỡ — FE làm mờ và ẩn nút ứng tuyển. */
            boolean stillOpen) {
    }

    public record JoinTokenResponse(
            String accessToken, String hybeLiveBaseUrl, long tokenExpiresMinutes,
            String code, String displayName) {
    }
}
