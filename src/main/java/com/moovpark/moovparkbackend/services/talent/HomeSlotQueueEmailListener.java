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

import java.time.format.DateTimeFormatter;

/**
 * Báo tổ chức khi mục trong hàng chờ suất trang chủ có kết quả: được cấp suất, hoặc bị bỏ khỏi hàng (thiếu Credits / tin
 * không còn đăng). Cùng khuôn {@link JobPostRejectedEmailListener}: AFTER_COMMIT + @Async để chỉ gửi khi việc cấp suất / trừ
 * Credits đã commit, và không làm chậm job xếp hàng.
 *
 * <p>Emails are English only (the Talent audience is global and orgs have no stored language). Dropping from the queue must be reported too: Credits are only charged when the turn comes, so a waiting org would never know it lost its place without an email.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HomeSlotQueueEmailListener {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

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
    public void onQueueResult(HomeSlotQueueEvent event) {
        JobPost post = jobPosts.findById(event.jobPostId()).orElse(null);
        if (post == null) return;
        Partner org = partners.findById(post.getPartnerId()).orElse(null);
        if (org == null || org.getEmail() == null || org.getEmail().isBlank()) {
            log.warn("HomeSlotQueueEmail: skip, organisation has no email, jobPost={}", post.getId());
            return;
        }
        // Lite employers use the Talent dashboard; MoovOS customers use the admin Recruitment page.
        String manageUrl = posterAccess.usesLiteRules(org) ? talentUrl + "/employer/dashboard" : adminUrl + "/recruitment";
        String title = esc(post.getTitle());
        String subject;
        String heading;
        String body;
        switch (event.outcome()) {
            case ACTIVATED -> {
                subject = "Your job post is now on the Moov Talent homepage — " + post.getTitle();
                heading = "Your job post is on the homepage";
                body = EmailLayout.p("It is your turn: <strong>" + title + "</strong> is now shown in the featured jobs block on the "
                                + "Moov Talent homepage until <strong>" + event.endsAt().format(DATE) + "</strong>. "
                                + "The slot includes a 7-day boost.")
                        + EmailLayout.button(manageUrl, "View job post");
            }
            case DROPPED_NO_CREDITS -> {
                subject = "Homepage slot not granted: not enough Points — " + post.getTitle();
                heading = "Homepage slot not granted";
                body = EmailLayout.p("It was the turn of <strong>" + title + "</strong>, but your Points balance was too low, so it was removed "
                                + "from the queue. Nothing was charged.")
                        + EmailLayout.p("Top up your Points and request the slot again; the post will join the end of the queue.")
                        + EmailLayout.button(manageUrl, "Open dashboard");
            }
            default -> {
                subject = "Homepage slot cancelled: the job post is no longer live — " + post.getTitle();
                heading = "Homepage slot cancelled";
                body = EmailLayout.p("<strong>" + title + "</strong> is no longer live (closed, expired or about to expire), so its "
                                + "place in the homepage queue was cancelled. Nothing was charged.")
                        + EmailLayout.p("Extend or republish the post, then request a slot again if you still want to be on the homepage.")
                        + EmailLayout.button(manageUrl, "Open dashboard");
            }
        }
        emailService.sendEmail(org.getEmail(), subject, EmailLayout.wrap(heading, body));
        log.info("HomeSlotQueueEmail sent: jobPost={}, partner={}, outcome={}", post.getId(), org.getId(), event.outcome());
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
