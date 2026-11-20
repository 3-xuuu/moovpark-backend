package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EmailService;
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
 * Báo tổ chức khi admin từ chối tin (docs/TALENT_PLAN.md Phase 1b). AFTER_COMMIT + @Async, mirror
 * TalentParentRequestEmailListener: chỉ gửi khi việc từ chối đã commit, và không làm chậm thao tác của admin.
 *
 * <p>Tiếng Việt vì khách Lite là tổ chức giáo dục trong nước. Lý do do admin gõ tay nên luôn escape HTML.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobPostRejectedEmailListener {

    private final JobPostRepository jobPosts;
    private final PartnerRepository partners;
    private final EmailService emailService;
    private final TalentPosterAccess posterAccess;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    @Value("${app.admin.url:https://admin.moovpark.com}")
    private String adminUrl;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onRejected(JobPostRejectedEvent event) {
        JobPost jobPost = jobPosts.findById(event.jobPostId()).orElse(null);
        if (jobPost == null) {
            log.warn("JobPostRejectedEmail: job post not found id={}", event.jobPostId());
            return;
        }
        Partner org = partners.findById(jobPost.getPartnerId()).orElse(null);
        if (org == null || org.getEmail() == null || org.getEmail().isBlank()) {
            log.warn("JobPostRejectedEmail: skip — organisation has no email, jobPost={}", jobPost.getId());
            return;
        }
        String editUrl = posterAccess.usesLiteRules(org)
                ? talentUrl + "/employer/jobs/" + jobPost.getId()
                : adminUrl + "/recruitment";
        String body = EmailLayout.p("Tin tuyển dụng <strong>" + esc(jobPost.getTitle())
                        + "</strong> của bạn chưa được duyệt đăng trên MoovPark Talent.")
                + EmailLayout.table("Lý do", esc(jobPost.getRejectionReason()))
                + EmailLayout.p("Bạn có thể sửa tin theo lý do trên rồi gửi duyệt lại.")
                + EmailLayout.button(editUrl, "Sửa tin")
                + EmailLayout.small("Tin không được chứa số điện thoại, email, đường dẫn hay Zalo, và không được thu tiền "
                        + "ứng viên trước khi có lớp (phí hồ sơ, phí đào tạo, tiền cọc, phí giữ chỗ).");
        emailService.sendEmail(org.getEmail(), "Tin tuyển dụng chưa được duyệt — " + jobPost.getTitle(),
                EmailLayout.wrap("Tin chưa được duyệt", body));
        log.info("JobPostRejectedEmail sent: jobPost={}, partner={}", jobPost.getId(), org.getId());
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
