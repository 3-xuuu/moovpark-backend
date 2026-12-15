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
 * <p>Bỏ khỏi hàng cũng phải báo: Credits chỉ trừ lúc tới lượt nên người chờ không biết mình đã mất chỗ nếu không có thư.</p>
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
        // Lite xem ở dashboard Talent, MoovOS xem ở trang Tuyển dụng của admin.
        String manageUrl = posterAccess.usesLiteRules(org) ? talentUrl + "/employer/dashboard" : adminUrl + "/recruitment";
        String title = esc(post.getTitle());
        String subject;
        String heading;
        String body;
        switch (event.outcome()) {
            case ACTIVATED -> {
                subject = "Tin của bạn đã lên trang chủ Moov Talent — " + post.getTitle();
                heading = "Tin đã lên trang chủ";
                body = EmailLayout.p("Đã tới lượt: tin <strong>" + title + "</strong> đang hiển thị trong khu việc làm nổi bật trên "
                                + "trang chủ Moov Talent đến hết ngày <strong>" + event.endsAt().format(DATE) + "</strong>. "
                                + "Gói đã gồm Đẩy top trong 7 ngày.")
                        + EmailLayout.button(manageUrl, "Xem tin");
            }
            case DROPPED_NO_CREDITS -> {
                subject = "Suất trang chủ chưa được cấp vì thiếu Credits — " + post.getTitle();
                heading = "Chưa cấp được suất trang chủ";
                body = EmailLayout.p("Tới lượt tin <strong>" + title + "</strong> nhưng số dư Credits không đủ nên tin đã bị bỏ khỏi "
                                + "hàng chờ. Chưa có khoản nào bị trừ.")
                        + EmailLayout.p("Nạp thêm Credits rồi đăng ký lại; tin sẽ xếp vào cuối hàng.")
                        + EmailLayout.button(manageUrl, "Mở trang quản lý");
            }
            default -> {
                subject = "Suất trang chủ bị huỷ vì tin không còn hiển thị — " + post.getTitle();
                heading = "Suất trang chủ đã bị huỷ";
                body = EmailLayout.p("Tin <strong>" + title + "</strong> đã đóng, hết hạn hoặc sắp hết hạn khi tới lượt nên suất "
                                + "trang chủ bị huỷ. Chưa có khoản nào bị trừ.")
                        + EmailLayout.p("Gia hạn hoặc đăng lại tin rồi đăng ký suất nếu bạn vẫn muốn lên trang chủ.")
                        + EmailLayout.button(manageUrl, "Mở trang quản lý");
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
