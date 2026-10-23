package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobInterviewRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.JobInterviewService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Phỏng vấn video cho luồng tuyển dụng — mirror MeetingBookingService (lịch hẹn
 * investor): đặt lịch trước, phòng HybeLive chỉ sinh lúc người phỏng vấn bấm vào.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JobInterviewServiceImpl implements JobInterviewService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    private final JobInterviewRepository interviewRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostRepository jobPostRepository;
    private final TalentProfileRepository talentProfileRepository;
    private final PartnerRepository partnerRepository;
    private final EmailService emailService;
    private final com.moovpark.moovparkbackend.services.DelegationGuard delegationGuard;
    private final FlexibleAddonService flexibleAddonService;

    /** Base URL trang ứng viên — build link vào phòng trong email. */
    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    @Override
    @Transactional
    public JobInterview schedule(Integer jobPostId, Integer applicationId, Integer partnerId,
                                 LocalDateTime scheduledAt, Integer durationMinutes, String note) {
        assertTalentWrite(partnerId);
        JobPost jobPost = findOwnedJobPost(jobPostId, partnerId);
        JobApplication application = findApplication(jobPostId, applicationId);

        if (scheduledAt == null) {
            throw new BusinessException("Please select an interview time.");
        }

        JobInterview interview = interviewRepository.save(JobInterview.builder()
                .jobApplicationId(application.getId())
                .scheduledAt(scheduledAt)
                .durationMinutes(durationMinutes == null || durationMinutes <= 0 ? 30 : durationMinutes)
                .note(note)
                .status(InterviewStatus.SCHEDULED)
                .build());

        sendInviteEmail(interview, jobPost, application);
        log.info("JobInterview scheduled: id={}, application={}, at={}",
                interview.getId(), applicationId, scheduledAt);
        return interview;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobInterview> listForApplication(Integer jobPostId, Integer applicationId, Integer partnerId) {
        findOwnedJobPost(jobPostId, partnerId);
        findApplication(jobPostId, applicationId);
        return interviewRepository.findByJobApplicationIdOrderByScheduledAtDesc(applicationId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobInterview> listForJobPost(Integer jobPostId, Integer partnerId) {
        findOwnedJobPost(jobPostId, partnerId);
        List<Integer> applicationIds = jobApplicationRepository
                .findByJobPostIdOrderByCreatedAtDesc(jobPostId, org.springframework.data.domain.Pageable.unpaged())
                .getContent().stream().map(JobApplication::getId).toList();
        if (applicationIds.isEmpty()) return List.of();
        return interviewRepository.findByJobApplicationIdInOrderByScheduledAtDesc(applicationIds);
    }

    @Override
    @Transactional
    public JobInterview markLive(Integer interviewId, Integer partnerId, String code, String deepLink) {
        assertTalentWrite(partnerId);
        JobInterview interview = findOwnedInterview(interviewId, partnerId);
        JobApplication application = jobApplicationRepository.findById(interview.getJobApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        JobPost jobPost = jobPostRepository.findById(application.getJobPostId())
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));

        interview.setHybeliveCode(code);
        interview.setHybeliveDeepLink(deepLink);
        interview.setStatus(InterviewStatus.LIVE);
        interviewRepository.save(interview);

        sendRoomOpenEmail(interview, jobPost, application);
        log.info("JobInterview live: id={}, code={}", interviewId, code);
        return interview;
    }

    @Override
    @Transactional
    public JobInterview updateStatus(Integer interviewId, Integer partnerId, InterviewStatus status) {
        assertTalentWrite(partnerId);
        JobInterview interview = findOwnedInterview(interviewId, partnerId);
        interview.setStatus(status);
        return interviewRepository.save(interview);
    }

    @Override
    @Transactional(readOnly = true)
    public JobInterview findOwned(Integer interviewId, Integer partnerId) {
        return findOwnedInterview(interviewId, partnerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobInterview> listForTalent(Integer talentProfileId) {
        List<Integer> applicationIds = jobApplicationRepository
                .findByTalentProfileIdOrderByCreatedAtDesc(talentProfileId)
                .stream().map(JobApplication::getId).toList();
        if (applicationIds.isEmpty()) return List.of();
        return interviewRepository.findByJobApplicationIdInOrderByScheduledAtDesc(applicationIds);
    }

    @Override
    @Transactional(readOnly = true)
    public JobInterview findOwnedByTalent(Integer interviewId, Integer talentProfileId) {
        JobInterview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found."));
        JobApplication application = jobApplicationRepository.findById(interview.getJobApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        // Guard sở hữu: ứng viên chỉ vào được buổi phỏng vấn của chính hồ sơ mình.
        if (!application.getTalentProfileId().equals(talentProfileId)) {
            throw new ResourceNotFoundException("Interview not found.");
        }
        return interview;
    }

    // ══════════════════════════════════════════════════════════
    //                    PRIVATE
    // ══════════════════════════════════════════════════════════

    private void assertTalentWrite(Integer partnerId) {
        flexibleAddonService.assertEntitled(partnerId, FlexibleAddonCode.TALENT_NETWORK);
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
     * Interview chỉ nhận id (không kèm jobPostId) nên phải lần ngược
     * interview → application → jobPost để kiểm tin đó có thuộc center đang gọi không.
     */
    private JobInterview findOwnedInterview(Integer interviewId, Integer partnerId) {
        JobInterview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found."));
        JobApplication application = jobApplicationRepository.findById(interview.getJobApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found."));
        findOwnedJobPost(application.getJobPostId(), partnerId);
        return interview;
    }

    /** Reply-To cho thư gửi ứng viên: ứng viên trả lời là tới trung tâm. Null = Reply-To mặc định. */
    private String centerEmailOf(JobPost jobPost) {
        return partnerRepository.findById(jobPost.getPartnerId())
                .map(com.moovpark.moovparkbackend.models.Partner::getEmail).orElse(null);
    }

    private String centerNameOf(JobPost jobPost) {
        return partnerRepository.findById(jobPost.getPartnerId())
                .map(p -> p.getName()).orElse("MoovPark");
    }

    private TalentProfile profileOf(JobApplication application) {
        return talentProfileRepository.findById(application.getTalentProfileId())
                .orElseThrow(() -> new ResourceNotFoundException("Talent profile not found."));
    }

    private void sendInviteEmail(JobInterview interview, JobPost jobPost, JobApplication application) {
        TalentProfile profile = profileOf(application);
        String center = centerNameOf(jobPost);
        String body = EmailLayout.p("Hi " + esc(profile.getFullName()) + ",")
                + EmailLayout.p("<strong>" + esc(center) + "</strong> would like to interview you for the "
                        + "<strong>" + esc(jobPost.getTitle()) + "</strong> position.")
                + EmailLayout.table(
                        "Position", esc(jobPost.getTitle()),
                        "Center", esc(center),
                        "Scheduled", interview.getScheduledAt().format(FMT),
                        "Duration", interview.getDurationMinutes() + " minutes",
                        "Note", interview.getNote() != null && !interview.getNote().isBlank()
                                ? esc(interview.getNote()) : "—")
                + EmailLayout.p("When it is time, open the Interviews page to join the room. We will also "
                        + "email you as soon as the room opens.")
                + EmailLayout.button(talentUrl + "/me/interviews", "View my interviews")
                + EmailLayout.p("Good luck with your interview.")
                + EmailLayout.signature();
        emailService.sendEmail(profile.getEmail(),
                "Interview invitation — " + jobPost.getTitle(),
                EmailLayout.wrap("Interview invitation", body), centerEmailOf(jobPost));
    }

    /**
     * Mail lúc phòng mở là BẮT BUỘC (không chỉ dựa vào trang lịch): buổi phỏng vấn
     * hẹn từ nhiều ngày trước, đến giờ ứng viên thường không đang mở web.
     */
    private void sendRoomOpenEmail(JobInterview interview, JobPost jobPost, JobApplication application) {
        TalentProfile profile = profileOf(application);
        String center = centerNameOf(jobPost);
        String joinUrl = talentUrl + "/me/interviews?code=" + esc(interview.getHybeliveCode());
        String body = EmailLayout.p("Hi " + esc(profile.getFullName()) + ",")
                + EmailLayout.p("<strong>" + esc(center) + "</strong> is ready to interview you for the "
                        + "<strong>" + esc(jobPost.getTitle()) + "</strong> position.")
                + EmailLayout.button(joinUrl, "Join the interview")
                + EmailLayout.table("Room code", esc(interview.getHybeliveCode()))
                + EmailLayout.small("You can also open the Interviews page and enter the room code manually.")
                + EmailLayout.signature();
        emailService.sendEmail(profile.getEmail(),
                "Interview room is open — " + jobPost.getTitle(),
                EmailLayout.wrap("The interview room is open", body), centerEmailOf(jobPost));
    }

    /** Escape tối thiểu để chèn vào HTML email an toàn (mirror MeetingBookingService). */
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
