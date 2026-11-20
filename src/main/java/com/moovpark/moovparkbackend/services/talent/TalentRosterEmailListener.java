package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentRoster;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentRosterRepository;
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
 * Thư đăng hộ cho gia sư (AFTER_COMMIT + @Async như {@link TalentInviteEmailListener}): lời mời kèm link đồng ý, và thư xác nhận
 * sau khi đồng ý kèm link rút. Song ngữ Việt / Anh (hồ sơ chưa lưu ngôn ngữ). Thư gửi tới email của hồ sơ (chính là email trung
 * tâm đã gõ); thư KHÔNG chứa liên hệ của trung tâm và trung tâm không bao giờ nhận email nào của gia sư từ hệ thống.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentRosterEmailListener {

    private final TalentRosterRepository roster;
    private final TalentProfileRepository profiles;
    private final PartnerRepository partners;
    private final EmailService emailService;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    @Value("${app.talent.roster-token-days:14}")
    private int inviteDays;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onInvited(TalentRosterEvents.Invited event) {
        TalentRoster row = roster.findById(event.rosterId()).orElse(null);
        if (row == null) return;
        TalentProfile profile = profiles.findById(row.getTalentProfileId()).orElse(null);
        Partner org = partners.findById(row.getPartnerId()).orElse(null);
        if (profile == null || org == null || profile.getEmail() == null || profile.getEmail().isBlank()) {
            log.warn("TalentRosterEmail: skip invite, missing data roster={}", row.getId());
            return;
        }
        String link = consentUrl(event.rawToken());
        String body = EmailLayout.p("<strong>" + esc(org.getName()) + "</strong> muốn đăng hồ sơ gia sư của bạn lên MoovPark Talent "
                        + "(\"đăng hộ\"). Nếu bạn đồng ý, trung tâm sẽ đăng hồ sơ của bạn công khai với dòng \"Đại diện bởi: "
                        + esc(org.getName()) + "\" và mọi liên hệ đi qua trung tâm. Bạn có thể rút bất cứ lúc nào.")
                + EmailLayout.p("Chưa có gì được công khai cho tới khi bạn bấm đồng ý. Liên kết hết hạn sau " + inviteDays + " ngày.")
                + EmailLayout.button(link, "Xem lời mời và quyết định")
                + EmailLayout.p("<strong>" + esc(org.getName()) + "</strong> wants to publish your tutor profile on MoovPark Talent "
                        + "(\"representation\"). If you agree, your profile is shown publicly as \"Represented by: "
                        + esc(org.getName()) + "\" and all contact goes through the centre. You can withdraw at any time.")
                + EmailLayout.p("Nothing is public until you agree. The link expires in " + inviteDays + " days.")
                + EmailLayout.button(link, "View the invitation")
                + EmailLayout.small("Nếu bạn không biết trung tâm này, hãy bỏ qua thư: không có gì được công khai nếu bạn không đồng ý. "
                        + "/ If you do not know this centre, ignore this email: nothing is published without your consent.");
        emailService.sendEmail(profile.getEmail(), "Lời mời đăng hộ hồ sơ gia sư / Invitation to represent you — " + org.getName(),
                EmailLayout.wrap("Lời mời đăng hộ / Representation invitation", body));
        log.info("TalentRosterEmail invite sent: roster={}", row.getId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onConsented(TalentRosterEvents.Consented event) {
        if (event.rawToken() == null) return; // đồng ý trong /me: đã đăng nhập, không cần link
        TalentRoster row = roster.findById(event.rosterId()).orElse(null);
        if (row == null) return;
        TalentProfile profile = profiles.findById(row.getTalentProfileId()).orElse(null);
        Partner org = partners.findById(row.getPartnerId()).orElse(null);
        if (profile == null || org == null || profile.getEmail() == null || profile.getEmail().isBlank()) return;
        String link = consentUrl(event.rawToken());
        String body = EmailLayout.p("Bạn đã đồng ý để <strong>" + esc(org.getName()) + "</strong> đăng hộ hồ sơ gia sư của bạn. "
                        + "Dùng liên kết dưới đây bất cứ lúc nào để rút: hồ sơ sẽ ẩn ngay.")
                + EmailLayout.button(link, "Quản lý / rút khỏi danh sách")
                + EmailLayout.p("You agreed to let <strong>" + esc(org.getName()) + "</strong> represent your tutor profile. "
                        + "Use the link below at any time to withdraw: your profile is hidden immediately.")
                + EmailLayout.button(link, "Manage / withdraw")
                + EmailLayout.small("Không chia sẻ liên kết này. / Do not share this link.");
        emailService.sendEmail(profile.getEmail(), "Bạn đã đồng ý đăng hộ / Representation confirmed — " + org.getName(),
                EmailLayout.wrap("Đã đồng ý / Confirmed", body));
    }

    /**
     * Báo TRUNG TÂM khi gia sư đồng ý / từ chối / rút. Thư tới email tài khoản trung tâm; chỉ có tên gia sư do chính trung tâm đã
     * gõ (không có email / SĐT / tên hồ sơ của gia sư) và link tới /employer/roster. Mỗi chuyển trạng thái đúng một thư: đồng ý lại
     * link cũ không phát sự kiện, từ chối cần dòng INVITED, rút cần dòng CONSENTED; số lần mời đã bị chặn bởi hạn mức mời và thời
     * gian chờ sau từ chối.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onResponded(TalentRosterEvents.Responded event) {
        Partner org = partners.findById(event.partnerId()).orElse(null);
        if (org == null || org.getEmail() == null || org.getEmail().isBlank()) {
            log.warn("TalentRosterEmail: skip centre notice, no centre email partner={}", event.partnerId());
            return;
        }
        String who = event.invitedName() == null || event.invitedName().isBlank() ? null : event.invitedName().trim();
        String viVerb;
        String enVerb;
        String subject;
        switch (event.outcome()) {
            case CONSENTED -> {
                viVerb = "đã đồng ý để trung tâm đăng hộ hồ sơ. Hồ sơ hiện công khai với dòng \"Đại diện bởi: " + org.getName() + "\".";
                enVerb = "agreed to let your centre represent their profile. The profile is now public with \"Represented by: " + org.getName() + "\".";
                subject = "Gia sư đã đồng ý đăng hộ / Tutor accepted";
            }
            case DECLINED -> {
                viVerb = "đã từ chối lời mời đăng hộ. Hồ sơ không được đăng; bạn có thể mời lại sau một thời gian chờ.";
                enVerb = "declined the representation invitation. Nothing is published; you may invite again after a waiting period.";
                subject = "Gia sư đã từ chối đăng hộ / Tutor declined";
            }
            default -> {
                viVerb = "đã rút khỏi danh sách đăng hộ của trung tâm. Hồ sơ đã ẩn khỏi trang công khai.";
                enVerb = "withdrew from your centre's roster. The profile is now hidden from the public pages.";
                subject = "Gia sư đã rút khỏi danh sách / Tutor withdrew";
            }
        }
        String viWho = who == null ? "Một gia sư bạn đã mời" : "Gia sư <strong>" + esc(who) + "</strong>";
        String enWho = who == null ? "A tutor you invited" : "Tutor <strong>" + esc(who) + "</strong>";
        String link = talentUrl + "/employer/roster";
        String body = EmailLayout.p(viWho + " " + esc(viVerb))
                + EmailLayout.button(link, "Xem danh sách đăng hộ")
                + EmailLayout.p(enWho + " " + esc(enVerb))
                + EmailLayout.button(link, "View the roster")
                + EmailLayout.small("MoovPark không gửi email hay số điện thoại của gia sư cho trung tâm. / "
                        + "MoovPark never shares a tutor's email or phone with the centre.");
        emailService.sendEmail(org.getEmail(), subject, EmailLayout.wrap("Cập nhật đăng hộ / Roster update", body));
        log.info("TalentRosterEmail centre notice sent: partner={}, outcome={}", org.getId(), event.outcome());
    }

    private String consentUrl(String rawToken) {
        return talentUrl + "/roster/consent/" + rawToken;
    }

    private static String esc(String s) {
        return EmailLayout.esc(s);
    }
}
