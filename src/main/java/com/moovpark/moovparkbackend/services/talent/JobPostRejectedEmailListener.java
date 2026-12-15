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
 * <p>English only: the Talent audience is global and organisations have no stored language. The reason is typed by an admin
 * (and may be in any language), so it is always HTML-escaped.</p>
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
        String body = EmailLayout.p("Your job post <strong>" + esc(jobPost.getTitle())
                        + "</strong> was not approved for publishing on Moov Talent.")
                + EmailLayout.table("Reason", esc(jobPost.getRejectionReason()))
                + EmailLayout.p("You can edit the post to address the reason above and submit it again.")
                + EmailLayout.button(editUrl, "Edit job post")
                + EmailLayout.small("Posts must not contain phone numbers, email addresses, links or Zalo contacts, and must not "
                        + "charge candidates before a class is secured (application fees, training fees, deposits, reservation fees).");
        emailService.sendEmail(org.getEmail(), "Job post not approved — " + jobPost.getTitle(),
                EmailLayout.wrap("Job post not approved", body));
        log.info("JobPostRejectedEmail sent: jobPost={}, partner={}", jobPost.getId(), org.getId());
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
