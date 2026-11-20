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

    private String consentUrl(String rawToken) {
        return talentUrl + "/roster/consent/" + rawToken;
    }

    private static String esc(String s) {
        return EmailLayout.esc(s);
    }
}
