package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.JobApplicationStageChangedEvent;
import com.moovpark.moovparkbackend.services.JobApplicationSubmittedEvent;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Email cho luồng ứng tuyển — 2 hướng:
 *   (a) candidate ← admin đổi stage kanban (JobApplicationStageChangedEvent)
 *   (b) center admin ← candidate vừa nộp hồ sơ (JobApplicationSubmittedEvent)
 *
 * WHY AFTER_COMMIT + @Async (mirror SubscriptionPaidEmailListener)?
 *   Event publish TRONG transaction của moveStage()/apply(). Gửi ngay mà tx sau
 *   đó rollback (hiếm nhưng có thể) → candidate/admin nhận mail báo trạng thái
 *   không khớp DB. Đợi commit xong mới gửi, và gửi async để không chặn request.
 *
 * Toàn bộ nội dung email tiếng Anh (yêu cầu chuẩn hoá — brand quốc tế, không
 * đa ngữ theo country cho luồng recruitment).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobApplicationEmailListener {

    private final JobApplicationRepository applicationRepository;
    private final JobPostRepository jobPostRepository;
    private final TalentProfileRepository talentProfileRepository;
    private final PartnerRepository partnerRepository;
    private final EmailService emailService;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    @Value("${app.admin.url:https://admin.moovpark.com}")
    private String adminUrl;

    // ══════════════════════════════════════════════════════════
    //         (a) STAGE CHANGED → email candidate
    // ══════════════════════════════════════════════════════════

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onStageChanged(JobApplicationStageChangedEvent event) {
        // HIRED đã có email riêng (credential mới hoặc chúc mừng — xem
        // JobApplicationServiceImpl.hire()); NEW là trạng thái khởi tạo, không
        // phải một "thay đổi" đáng báo. Bỏ qua để tránh gửi trùng/thừa.
        ApplicationStage stage = event.newStage();
        if (stage == ApplicationStage.HIRED || stage == ApplicationStage.NEW) return;

        JobApplication application = applicationRepository.findById(event.applicationId()).orElse(null);
        if (application == null) {
            log.warn("StageChangedEmail: application not found id={}", event.applicationId());
            return;
        }
        // Defence: chỉ gửi khi DB thật sự đang ở đúng stage của event (tránh
        // gửi nhầm nếu 2 lần đổi stage liên tiếp làm event bắn ra không đúng thứ tự).
        if (application.getStage() != stage) {
            log.info("StageChangedEmail: skip stale event — application={}, event.stage={}, current={}",
                    event.applicationId(), stage, application.getStage());
            return;
        }

        JobPost jobPost = jobPostRepository.findById(application.getJobPostId()).orElse(null);
        TalentProfile profile = talentProfileRepository.findById(application.getTalentProfileId()).orElse(null);
        if (jobPost == null || profile == null || profile.getEmail() == null || profile.getEmail().isBlank()) {
            log.warn("StageChangedEmail: skip — missing jobPost/profile/email, application={}", event.applicationId());
            return;
        }

        Partner centerPartner = partnerRepository.findById(jobPost.getPartnerId()).orElse(null);
        String center = centerPartner != null ? centerPartner.getName() : "MoovPark";
        String subject = "Update on your application — " + jobPost.getTitle();
        String bodyLine = switch (stage) {
            case SCREENING -> "Your application is now being reviewed by our recruiting team.";
            case INTERVIEW -> "Good news — your application has moved to the interview stage. "
                    + center + " will reach out to schedule a time with you.";
            case OFFER -> "Great news — " + center + " would like to make you an offer for this position.";
            case REJECTED -> "Thank you for your interest and the time you invested in this application. "
                    + "After careful review, " + center + " has decided not to move forward at this time. "
                    + "We encourage you to apply for other openings on MoovPark.";
            default -> "Your application status has been updated.";
        };
        String body = EmailLayout.p("Hi " + esc(profile.getFullName()) + ",")
                + EmailLayout.p(bodyLine)
                + EmailLayout.table(
                        "Position", esc(jobPost.getTitle()),
                        "Center", esc(center),
                        "Status", stage.name().charAt(0) + stage.name().substring(1).toLowerCase())
                + EmailLayout.p("You can track this application anytime on your Applications page.")
                + EmailLayout.button(talentUrl + "/me/applications", "View my applications")
                + EmailLayout.signature();

        // Reply-To = email trung tâm: ứng viên trả lời thì tới đúng nơi tuyển, không tới hộp thư MoovPark.
        emailService.sendEmail(profile.getEmail(), subject,
                EmailLayout.wrap("Application update", body),
                centerPartner != null ? centerPartner.getEmail() : null);
        log.info("StageChangedEmail sent: application={}, stage={}, to={}",
                event.applicationId(), stage, profile.getEmail());
    }

    // ══════════════════════════════════════════════════════════
    //         (b) SUBMITTED → email center admin
    // ══════════════════════════════════════════════════════════

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onSubmitted(JobApplicationSubmittedEvent event) {
        JobApplication application = applicationRepository.findById(event.applicationId()).orElse(null);
        if (application == null) {
            log.warn("SubmittedEmail: application not found id={}", event.applicationId());
            return;
        }
        JobPost jobPost = jobPostRepository.findById(application.getJobPostId()).orElse(null);
        TalentProfile profile = talentProfileRepository.findById(application.getTalentProfileId()).orElse(null);
        if (jobPost == null || profile == null) {
            log.warn("SubmittedEmail: skip — missing jobPost/profile, application={}", event.applicationId());
            return;
        }
        Partner partner = partnerRepository.findById(jobPost.getPartnerId()).orElse(null);
        if (partner == null || partner.getEmail() == null || partner.getEmail().isBlank()) {
            log.warn("SubmittedEmail: skip — partner has no email, jobPost={}", jobPost.getId());
            return;
        }

        String kanbanUrl = adminUrl + "/recruitment/" + jobPost.getId();
        String subject = "New application — " + jobPost.getTitle();
        String body = EmailLayout.p("<strong>" + esc(profile.getFullName()) + "</strong> applied for "
                        + "<strong>" + esc(jobPost.getTitle()) + "</strong>.")
                + EmailLayout.table(
                        "Position", esc(jobPost.getTitle()),
                        "Candidate", esc(profile.getFullName()),
                        "Email", esc(profile.getEmail()),
                        "Phone", profile.getPhone() != null && !profile.getPhone().isBlank()
                                ? esc(profile.getPhone()) : "—")
                + EmailLayout.button(kanbanUrl, "View the application");

        emailService.sendEmail(partner.getEmail(), subject,
                EmailLayout.wrap("New application received", body));
        log.info("SubmittedEmail sent: application={}, jobPost={}, to={}",
                event.applicationId(), jobPost.getId(), partner.getEmail());
    }

    /** Escape tối thiểu để chèn vào HTML email an toàn (mirror JobInterviewServiceImpl). */
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
