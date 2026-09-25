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

    @Operation(summary = "Hồ sơ của chính ứng viên đang đăng nhập")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    public ResponseEntity<ProfileView> me(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(ProfileView.of(resolveSelf(principal)));
    }

    @Operation(summary = "Cập nhật hồ sơ ứng viên")
    @PutMapping("/me")
    @Transactional
    public ResponseEntity<ProfileView> updateMe(
            @AuthenticationPrincipal UserDetails principal,
            @org.springframework.web.bind.annotation.RequestBody UpdateProfileRequest request) {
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
        // KHÔNG cho tự sửa: email (định danh đăng nhập), convertedUserId (chỉ set lúc Hire).
        talentProfileRepository.save(profile);

        log.info("Talent self-updated profile: id={}", profile.getId());
        return ResponseEntity.ok(ProfileView.of(profile));
    }

    @Operation(summary = "Upload CV (PDF) — trả URL để gắn vào hồ sơ qua PUT /me")
    @PostMapping(value = "/me/cv", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<Map<String, String>> uploadCv(
            @AuthenticationPrincipal UserDetails principal,
            @RequestPart("file") MultipartFile file) {
        TalentProfile profile = resolveSelf(principal);
        String url = fileService.saveDocumentFile(file, "talent-cv", 10 * 1024 * 1024);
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
        return talentProfileRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found."));
    }

    public record ProfileView(
            Integer id, String email, String fullName, String phone, String headline,
            Integer yearsExp, String bio, List<String> skills, String cvUrl, String videoUrl,
            String country, String province, boolean openToWork,
            /** Server tự chấm (TalentProfile#isComplete) — FE đừng suy lại kẻo lệch luật khi đổi. */
            boolean profileComplete) {

        static ProfileView of(TalentProfile p) {
            List<String> skillList = p.getSkills() == null || p.getSkills().isBlank()
                    ? List.of()
                    : List.of(p.getSkills().split(","));
            return new ProfileView(p.getId(), p.getEmail(), p.getFullName(), p.getPhone(), p.getHeadline(),
                    p.getYearsExp(), p.getBio(), skillList, p.getCvUrl(), p.getVideoUrl(),
                    p.getCountry(), p.getProvince(), Boolean.TRUE.equals(p.getOpenToWork()),
                    p.isComplete());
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
            String videoUrl,
            @Size(max = 2) String country,
            @Size(max = 120) String province,
            Boolean openToWork) {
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
