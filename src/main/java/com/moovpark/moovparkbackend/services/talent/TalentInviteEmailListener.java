package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentInvite;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentInviteRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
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
 * Gửi gia sư thư mời ứng tuyển. AFTER_COMMIT + @Async như {@link JobPostRejectedEmailListener}: lời mời chỉ có thật khi
 * transaction commit, và gửi thư không làm chậm người mời. Thư song ngữ Việt / Anh (hồ sơ chưa lưu ngôn ngữ) và KHÔNG chứa liên
 * hệ của tổ chức hay tổ chức biết email gia sư: gia sư bấm link để xem tin rồi tự quyết định ứng tuyển.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentInviteEmailListener {

    private final TalentInviteRepository invites;
    private final TalentProfileRepository profiles;
    private final PartnerRepository partners;
    private final JobPostRepository jobPosts;
    private final EmailService emailService;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onInvite(TalentInviteSentEvent event) {
        TalentInvite invite = invites.findById(event.inviteId()).orElse(null);
        if (invite == null) return;
        TalentProfile profile = profiles.findById(invite.getTalentProfileId()).orElse(null);
        JobPost job = jobPosts.findById(invite.getJobPostId()).orElse(null);
        Partner org = partners.findById(invite.getPartnerId()).orElse(null);
        if (profile == null || job == null || org == null || profile.getEmail() == null || profile.getEmail().isBlank()) {
            log.warn("TalentInviteEmail: skip, missing data invite={}", invite.getId());
            return;
        }
        String link = talentUrl + TalentUrls.jobPath(job.getSlug(), job.getId());
        String body = EmailLayout.p("<strong>" + esc(org.getName()) + "</strong> mời bạn ứng tuyển vị trí <strong>"
                        + esc(job.getTitle()) + "</strong> trên Moov Network.")
                + EmailLayout.button(link, "Xem tin tuyển dụng")
                + EmailLayout.p("<strong>" + esc(org.getName()) + "</strong> invited you to apply for <strong>"
                        + esc(job.getTitle()) + "</strong> on Moov Network.")
                + EmailLayout.button(link, "View the job post")
                + EmailLayout.small("Bạn nhận thư này vì hồ sơ gia sư của bạn đang công khai. Tổ chức chưa biết email hay số điện "
                        + "thoại của bạn. Tắt công khai trong Hồ sơ để không nhận thêm lời mời. / You received this because your "
                        + "tutor profile is public. The organisation does not know your email or phone. Turn off public "
                        + "visibility in your profile to stop invitations.");
        emailService.sendEmail(profile.getEmail(), "Lời mời ứng tuyển / Invitation to apply — " + job.getTitle(),
                EmailLayout.wrap("Lời mời ứng tuyển / Invitation to apply", body));
        log.info("TalentInviteEmail sent: invite={}", invite.getId());
    }

    private static String esc(String s) {
        return EmailLayout.esc(s);
    }
}
