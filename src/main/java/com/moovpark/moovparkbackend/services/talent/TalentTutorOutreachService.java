package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.ContactStatus;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.ContactView;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.InviteResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentContactUnlock;
import com.moovpark.moovparkbackend.models.TalentInvite;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentContactUnlockRepository;
import com.moovpark.moovparkbackend.repositories.TalentInviteRepository;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Tổ chức Talent Lite làm việc với gia sư công khai: mở liên hệ (20 Credits, một lần cho mỗi cặp) và mời ứng tuyển (miễn phí).
 *
 * <p>Chỉ tổ chức đang áp luật Lite ({@link TalentPosterAccess#usesLiteRules}). Khách MoovOS giữ luật cũ: liên hệ hiện từ
 * vòng Đề nghị, nên ở đây họ nhận {@code TALENT_UNLOCK_LITE_ONLY}.</p>
 *
 * <p>Mở liên hệ: đã có dòng {@code talent_contact_unlocks} thì trả lại, KHÔNG trừ. Gia sư đã tự ứng tuyển vào tin của tổ chức thì
 * miễn phí (ghi dòng 0 Credits để mở vĩnh viễn). Còn lại cần {@code confirmCharge}, trừ qua {@link TalentWalletService#charge}
 * với khoá idempotency theo (tổ chức, gia sư), cùng transaction với dòng mở khoá nên lỗi thì cả hai rollback.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentTutorOutreachService {

    public static final String UNLOCK_CONFIRM = "TALENT_UNLOCK_CONFIRM";
    public static final String UNLOCK_LITE_ONLY = "TALENT_UNLOCK_LITE_ONLY";
    public static final String INVITE_RATE_LIMIT = "TALENT_INVITE_RATE_LIMIT";
    public static final String INVITE_TUTOR_LIMIT = "TALENT_INVITE_TUTOR_LIMIT";
    public static final String INVITE_JOB_NOT_PUBLISHED = "TALENT_INVITE_JOB_NOT_PUBLISHED";
    public static final String INVITE_ALREADY_APPLIED = "TALENT_INVITE_ALREADY_APPLIED";
    /** Gia sư đang được trung tâm đăng hộ: liên hệ đi qua trung tâm, không mở / không thu Credits / không mời trực tiếp. */
    public static final String TUTOR_REPRESENTED = "TALENT_TUTOR_REPRESENTED";

    /** Số lời mời tối đa một tổ chức gửi mỗi 24 giờ. */
    static final int MAX_INVITES_PER_ORG_PER_DAY = 20;
    /** Số lời mời tối đa MỘT gia sư nhận mỗi 24 giờ, từ mọi tổ chức: chặn spam hộp thư gia sư. */
    static final int MAX_INVITES_PER_TUTOR_PER_DAY = 10;

    private final TalentPublicTutorService tutors;
    private final TalentPosterAccess posterAccess;
    private final PartnerRepository partners;
    private final JobPostRepository jobPosts;
    private final JobApplicationRepository applications;
    private final TalentContactUnlockRepository unlocks;
    private final TalentInviteRepository invites;
    private final TalentWalletService wallets;
    private final TalentWalletPolicy policy;
    private final ApplicationEventPublisher events;
    private final TalentRosterDirectory rosterDirectory;
    private final com.moovpark.moovparkbackend.repositories.TalentProfileRepository profileRepository;

    /**
     * Lời mời tổ chức đã gửi, mới nhất trước: tên rút gọn, tin, ngày gửi và gia sư đã ứng tuyển tin đó chưa. Không có liên hệ.
     * Gia sư không còn công khai thì không có slug (không lộ trang đã tắt).
     */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.SentInvite> sentInvites(
            Integer partnerId, org.springframework.data.domain.Pageable pageable) {
        var page = invites.findByPartnerIdOrderByCreatedAtDesc(partnerId, pageable);
        var profileById = profileRepository.findAllById(page.getContent().stream().map(i -> i.getTalentProfileId()).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(p -> p.getId(), p -> p));
        var postById = jobPosts.findAllById(page.getContent().stream().map(i -> i.getJobPostId()).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(p -> p.getId(), p -> p));
        var visible = tutors.visibleIds(profileById.keySet());
        return page.map(i -> {
            var profile = profileById.get(i.getTalentProfileId());
            var post = postById.get(i.getJobPostId());
            boolean listed = profile != null && visible.contains(profile.getId());
            return new com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.SentInvite(
                    i.getId(), profile == null ? "" : TalentTutorNames.display(profile.getFullName()),
                    listed ? profile.getPublicSlug() : null, i.getJobPostId(), post == null ? null : post.getTitle(),
                    i.getCreatedAt(), applications.existsByJobPostIdAndTalentProfileId(i.getJobPostId(), i.getTalentProfileId()));
        });
    }

    static String unlockKey(Integer partnerId, Integer profileId) {
        return "unlock-contact:" + partnerId + ":" + profileId;
    }

    @Transactional(readOnly = true)
    public ContactStatus status(Integer partnerId, String slug) {
        Partner org = partners.findById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        TalentProfile profile = tutors.findVisible(slug);
        boolean lite = posterAccess.usesLiteRules(org);
        boolean applied = lite && applications.existsApplicationToPartner(profile.getId(), org.getId());
        boolean unlocked = lite && (applied || unlocks.findByPartnerIdAndTalentProfileId(org.getId(), profile.getId()).isPresent());
        return new ContactStatus(unlocked, applied, policy.isEnabled(), lite, policy.priceUnlockContactCredits(),
                unlocked ? contactOf(profile) : null, rosterDirectory.isRepresented(profile.getId()));
    }

    @Transactional
    public ContactView unlock(Integer partnerId, String slug, boolean confirmCharge) {
        // Khoá tổ chức trước (cùng thứ tự với đăng tin / đẩy tin): hai lần bấm đồng thời không cùng lọt qua phép kiểm.
        Partner org = partners.lockById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        if (!posterAccess.usesLiteRules(org)) {
            throw new BusinessException(UNLOCK_LITE_ONLY,
                    "Contact details are visible from the Offer stage for MoovOS centers.");
        }
        TalentProfile profile = tutors.findVisible(slug);
        if (unlocks.findByPartnerIdAndTalentProfileId(org.getId(), profile.getId()).isPresent()) {
            return contactOf(profile);
        }
        if (applications.existsApplicationToPartner(profile.getId(), org.getId())) {
            unlocks.save(TalentContactUnlock.builder().partnerId(org.getId()).talentProfileId(profile.getId()).creditsCharged(0).build());
            return contactOf(profile);
        }
        // Gia sư đăng hộ: không trừ Credits, không lộ SĐT / email gia sư. Liên hệ qua form gửi trung tâm đại diện.
        assertNotRepresented(profile);
        // Ví tắt (cờ pháp lý): từ chối bằng đúng mã của ví đang tắt, trước cả bước xác nhận.
        policy.assertSpendAllowed();
        long price = policy.priceUnlockContactCredits();
        if (!confirmCharge) {
            throw new BusinessException(UNLOCK_CONFIRM,
                    "Unlocking this tutor's contact costs " + price + " Moov Credits; confirm to continue.",
                    Map.of("credits", price));
        }
        wallets.charge(org.getId(), TalentWalletEntryType.UNLOCK_CONTACT, price, unlockKey(org.getId(), profile.getId()));
        unlocks.save(TalentContactUnlock.builder().partnerId(org.getId()).talentProfileId(profile.getId()).creditsCharged(price).build());
        log.info("Tutor contact unlocked: partner={}, profile={}, credits={}", org.getId(), profile.getId(), price);
        return contactOf(profile);
    }

    @Transactional
    public InviteResult invite(Integer partnerId, String slug, Integer jobPostId) {
        Partner org = partners.lockById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Partner not found."));
        if (!posterAccess.usesLiteRules(org)) {
            throw new BusinessException(UNLOCK_LITE_ONLY, "Only Talent Lite organisations can invite tutors from this page.");
        }
        TalentProfile profile = tutors.findVisible(slug);
        assertNotRepresented(profile);
        JobPost job = jobPosts.findById(jobPostId)
                .filter(j -> org.getId().equals(j.getPartnerId()))
                .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
        if (job.getStatus() != JobPostStatus.PUBLISHED) {
            throw new BusinessException(INVITE_JOB_NOT_PUBLISHED, "Only published job posts can be used for an invitation.");
        }
        if (invites.findByPartnerIdAndTalentProfileIdAndJobPostId(org.getId(), profile.getId(), job.getId()).isPresent()) {
            return new InviteResult(true);
        }
        if (applications.existsByJobPostIdAndTalentProfileId(job.getId(), profile.getId())) {
            throw new BusinessException(INVITE_ALREADY_APPLIED, "This tutor already applied to this job post.");
        }
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        if (invites.countByPartnerIdAndCreatedAtAfter(org.getId(), since) >= MAX_INVITES_PER_ORG_PER_DAY) {
            throw new BusinessException(INVITE_RATE_LIMIT, "You can send up to " + MAX_INVITES_PER_ORG_PER_DAY
                    + " invitations per day. Try again tomorrow.", Map.of("limit", MAX_INVITES_PER_ORG_PER_DAY));
        }
        if (invites.countByTalentProfileIdAndCreatedAtAfter(profile.getId(), since) >= MAX_INVITES_PER_TUTOR_PER_DAY) {
            throw new BusinessException(INVITE_TUTOR_LIMIT, "This tutor has received many invitations today. Try again tomorrow.");
        }
        TalentInvite saved = invites.save(TalentInvite.builder()
                .partnerId(org.getId()).talentProfileId(profile.getId()).jobPostId(job.getId()).build());
        events.publishEvent(new TalentInviteSentEvent(saved.getId()));
        return new InviteResult(false);
    }

    private void assertNotRepresented(TalentProfile profile) {
        if (rosterDirectory.isRepresented(profile.getId())) {
            throw new BusinessException(TUTOR_REPRESENTED,
                    "This tutor is represented by a tutoring centre. Contact them through the centre.");
        }
    }

    private static ContactView contactOf(TalentProfile p) {
        return new ContactView(p.getPhone(), p.getEmail());
    }
}
