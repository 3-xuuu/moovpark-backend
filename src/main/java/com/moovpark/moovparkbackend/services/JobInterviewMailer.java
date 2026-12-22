package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Thư phỏng vấn gửi ứng viên, dùng chung cho MoovOS và Talent Lite.
 *
 * <p>Giờ hẹn lưu theo UTC. Thư phải in theo giờ của ứng viên và ghi rõ múi giờ: in thẳng giờ UTC thì ứng viên ở Việt Nam
 * vào phòng sớm 7 tiếng. Ngôn ngữ theo cùng luật với thư đổi vòng (JobApplicationEmailListener): Việt Nam nhận tiếng Việt,
 * còn lại tiếng Anh.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobInterviewMailer {

    private static final DateTimeFormatter VI = DateTimeFormatter.ofPattern("HH:mm EEEE, dd/MM/yyyy (O)", Locale.forLanguageTag("vi"));
    private static final DateTimeFormatter EN = DateTimeFormatter.ofPattern("EEE dd MMM yyyy, HH:mm (O)", Locale.ENGLISH);

    private final TalentProfileRepository profiles;
    private final PartnerRepository partners;
    private final EmailService emailService;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    public void invited(JobInterview interview, JobPost post, JobApplication application) {
        send(interview, post, application, new Text(
                "Mời phỏng vấn", "Interview invitation",
                "%s mời bạn phỏng vấn video cho vị trí này.", "%s would like to interview you by video for this position."),
                true);
    }

    public void rescheduled(JobInterview interview, JobPost post, JobApplication application) {
        send(interview, post, application, new Text(
                "Đổi giờ phỏng vấn", "Interview time changed",
                "%s đã đổi giờ phỏng vấn. Giờ mới ở bên dưới, giờ cũ không còn dùng.",
                "%s has changed your interview time. The new time is below; please ignore the old one."),
                true);
    }

    public void cancelled(JobInterview interview, JobPost post, JobApplication application) {
        send(interview, post, application, new Text(
                "Hủy buổi phỏng vấn", "Interview cancelled",
                "%s đã hủy buổi phỏng vấn dưới đây. Hồ sơ của bạn vẫn còn, trừ khi bạn nhận thư báo khác.",
                "%s has cancelled the interview below. Your application is still active unless you hear otherwise."),
                false);
    }

    /**
     * Thư lúc phòng mở là BẮT BUỘC (không chỉ dựa vào trang lịch): buổi phỏng vấn hẹn từ nhiều ngày trước, đến giờ ứng viên
     * thường không đang mở web.
     */
    public void roomOpened(JobInterview interview, JobPost post, JobApplication application) {
        Recipient to = recipient(post, application);
        if (to == null) return;
        boolean vi = to.vietnamese();
        String code = esc(interview.getHybeliveCode());
        String title = vi ? "Phòng phỏng vấn đã mở" : "The interview room is open";
        String body = greeting(to)
                + EmailLayout.p((vi ? "%s đang chờ bạn trong phòng phỏng vấn cho vị trí <strong>%s</strong>."
                        : "%s is ready to interview you for the <strong>%s</strong> position.")
                        .formatted("<strong>" + esc(to.center()) + "</strong>", esc(post.getTitle())))
                + EmailLayout.button(talentUrl + "/me/interviews?code=" + code, vi ? "Vào phòng phỏng vấn" : "Join the interview")
                + EmailLayout.table(vi ? "Mã phòng" : "Room code", code)
                + EmailLayout.signature();
        emailService.sendEmail(to.profile().getEmail(),
                (vi ? "Phòng phỏng vấn đã mở — " : "Interview room is open — ") + post.getTitle(),
                EmailLayout.wrap(title, body), to.replyTo());
    }

    // ───────────────────────────── private ─────────────────────────────

    /** Câu dẫn có đúng một %s = tên bên tuyển. */
    private record Text(String titleVi, String titleEn, String leadVi, String leadEn) {}

    private record Recipient(TalentProfile profile, String center, String replyTo, String country) {
        boolean vietnamese() {
            return "VN".equalsIgnoreCase(country == null ? "" : country.trim());
        }
    }

    private void send(JobInterview interview, JobPost post, JobApplication application, Text text, boolean upcoming) {
        Recipient to = recipient(post, application);
        if (to == null) return;
        boolean vi = to.vietnamese();
        String title = vi ? text.titleVi() : text.titleEn();
        String note = interview.getNote() == null || interview.getNote().isBlank()
                ? "—" : esc(interview.getNote()).replace("\n", "<br>");
        String body = greeting(to)
                + EmailLayout.p((vi ? text.leadVi() : text.leadEn()).formatted("<strong>" + esc(to.center()) + "</strong>"))
                + EmailLayout.table(
                        vi ? "Vị trí" : "Position", esc(post.getTitle()),
                        vi ? "Đơn vị tuyển" : "Center", esc(to.center()),
                        vi ? "Thời gian" : "Scheduled", localTime(interview, to),
                        vi ? "Thời lượng" : "Duration", interview.getDurationMinutes() + (vi ? " phút" : " minutes"),
                        vi ? "Lời nhắn" : "Note", note)
                + (upcoming ? EmailLayout.p(vi
                        ? "Tới giờ, mở trang Lịch phỏng vấn để vào phòng. Chúng tôi cũng gửi email ngay khi phòng mở."
                        : "When it is time, open the Interviews page to join the room. We will also email you as soon as the room opens.")
                        : "")
                + EmailLayout.button(talentUrl + "/me/interviews", vi ? "Xem lịch phỏng vấn" : "View my interviews")
                + EmailLayout.signature();
        // Reply-To = email bên tuyển: ứng viên trả lời thì tới đúng nơi tuyển, không tới hộp thư MoovPark.
        emailService.sendEmail(to.profile().getEmail(), title + " — " + post.getTitle(), EmailLayout.wrap(title, body), to.replyTo());
    }

    private static String greeting(Recipient to) {
        return EmailLayout.p((to.vietnamese() ? "Chào " : "Hi ") + esc(to.profile().getFullName()) + ",");
    }

    private static String localTime(JobInterview interview, Recipient to) {
        ZonedDateTime local = interview.getScheduledAt().atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(TimeZoneResolver.fromCountry(to.country()));
        return local.format(to.vietnamese() ? VI : EN);
    }

    /** null = hồ sơ đã xoá hoặc không còn email (ứng viên xoá tài khoản): không có ai để gửi, không chặn thao tác của bên tuyển. */
    private Recipient recipient(JobPost post, JobApplication application) {
        TalentProfile profile = profiles.findById(application.getTalentProfileId()).orElse(null);
        if (profile == null || profile.getEmail() == null || profile.getEmail().isBlank()) {
            log.warn("Interview email skipped, no recipient: application={}", application.getId());
            return null;
        }
        Partner center = partners.findById(post.getPartnerId()).orElse(null);
        String country = profile.getCountry() != null && !profile.getCountry().isBlank() ? profile.getCountry() : post.getCountry();
        return new Recipient(profile, center == null ? "MoovPark" : center.getName(), center == null ? null : center.getEmail(), country);
    }

    /** Escape tối thiểu để chèn vào HTML email an toàn (mirror MeetingBookingService). */
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
