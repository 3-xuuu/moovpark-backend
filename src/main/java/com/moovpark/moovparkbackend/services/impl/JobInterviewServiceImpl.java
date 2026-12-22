package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobInterviewRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.services.JobInterviewMailer;
import com.moovpark.moovparkbackend.services.JobInterviewService;
import com.moovpark.moovparkbackend.services.talent.TalentPosterAccess;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Phỏng vấn video cho luồng tuyển dụng — mirror MeetingBookingService (lịch hẹn
 * investor): đặt lịch trước, phòng HybeLive chỉ sinh lúc người phỏng vấn bấm vào.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JobInterviewServiceImpl implements JobInterviewService {

    private final JobInterviewRepository interviewRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostRepository jobPostRepository;
    private final JobInterviewMailer mailer;
    private final com.moovpark.moovparkbackend.services.DelegationGuard delegationGuard;
    private final TalentPosterAccess posterAccess;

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

        mailer.invited(interview, jobPost, application);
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

        mailer.roomOpened(interview, jobPost, application);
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
        // Cùng cổng với kanban: MoovOS cần add-on Talent, Lite đang hoạt động thì qua.
        posterAccess.assertCanRecruit(partnerId);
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
}
