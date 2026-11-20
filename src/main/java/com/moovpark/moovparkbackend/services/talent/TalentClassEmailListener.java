package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.TalentClassTake;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakerType;
import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassTakeRepository;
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
 * Thư của lớp phụ huynh (AFTER_COMMIT + @Async, mirror {@code TalentParentRequestEmailListener}): link quản lý cho phụ huynh khi
 * đăng lớp và khi có người nhận, kết quả duyệt, và liên hệ phụ huynh cho ĐÚNG người được chọn. Tiếng Việt, mọi chữ người dùng gõ
 * đều escape.
 *
 * <p>Thư báo có người nhận chỉ chứa tên hiển thị rút gọn + huy hiệu của bên nhận, không chứa liên hệ của họ.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentClassEmailListener {

    private final TalentClassRepository classes;
    private final TalentClassTakeRepository takes;
    private final TalentClassTakerDirectory takerDirectory;
    private final EmailService emailService;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentUrl;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onSubmitted(TalentClassEvents.Submitted event) {
        TalentClass c = classes.findById(event.classId()).orElse(null);
        if (c == null) return;
        boolean live = c.getStatus() == TalentClassStatus.PUBLISHED;
        String body = EmailLayout.p("Cảm ơn bạn đã đăng lớp <strong>" + esc(TalentClassLabels.subject(c.getSubject())) + "</strong> trên MoovPark Talent.")
                + EmailLayout.p(live
                        ? "Lớp của bạn đã hiện trên bảng tin. Khi có trung tâm hoặc gia sư nhận lớp, chúng tôi sẽ gửi thư cho bạn."
                        : "Lớp của bạn đang chờ nhân viên duyệt (thường trong 4–8 giờ làm việc). Chúng tôi sẽ gửi thư khi lớp được duyệt.")
                + EmailLayout.p("Dùng liên kết dưới đây để chọn người dạy, đóng lớp hoặc xoá lớp cùng dữ liệu của bạn. "
                        + "Số điện thoại của bạn chỉ được gửi cho người mà bạn chọn.")
                + EmailLayout.button(manageUrl(event.rawToken()), "Quản lý lớp");
        emailService.sendEmail(c.getParentEmail(), "Lớp của bạn trên MoovPark Talent", EmailLayout.wrap("Lớp đã được ghi nhận", body));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onApproved(TalentClassEvents.Approved event) {
        TalentClass c = classes.findById(event.classId()).orElse(null);
        if (c == null) return;
        String body = EmailLayout.p("Lớp <strong>" + esc(TalentClassLabels.subject(c.getSubject()))
                + "</strong> của bạn đã được duyệt và đang hiện trên bảng tin MoovPark Talent.")
                + EmailLayout.button(talentUrl + "/classes/" + c.getSlug(), "Xem lớp");
        emailService.sendEmail(c.getParentEmail(), "Lớp của bạn đã được duyệt", EmailLayout.wrap("Lớp đã được duyệt", body));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onRejected(TalentClassEvents.Rejected event) {
        TalentClass c = classes.findById(event.classId()).orElse(null);
        if (c == null) return;
        String body = EmailLayout.p("Lớp <strong>" + esc(TalentClassLabels.subject(c.getSubject()))
                        + "</strong> của bạn chưa được đăng trên MoovPark Talent.")
                + EmailLayout.table("Lý do", esc(c.getRejectionReason()))
                + EmailLayout.p("Bạn có thể đăng lại lớp với nội dung đã chỉnh sửa.");
        emailService.sendEmail(c.getParentEmail(), "Lớp của bạn chưa được đăng", EmailLayout.wrap("Lớp chưa được đăng", body));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onTaken(TalentClassEvents.Taken event) {
        TalentClassTake take = takes.findById(event.takeId()).orElse(null);
        TalentClass c = take == null ? null : classes.findById(take.getClassId()).orElse(null);
        if (c == null) return;
        var taker = takerDirectory.describe(take);
        String kind = take.getTakerType() == TalentClassTakerType.EMPLOYER ? "Trung tâm" : "Gia sư";
        String badge = taker.verified()
                ? (take.getTakerType() == TalentClassTakerType.EMPLOYER ? "Đã xác minh" : "Đã xác minh danh tính") : "Chưa xác minh";
        String body = EmailLayout.p(kind + " <strong>" + esc(taker.displayName()) + "</strong> muốn nhận lớp <strong>"
                        + esc(TalentClassLabels.subject(c.getSubject())) + "</strong> của bạn.")
                + EmailLayout.table("Người nhận lớp", esc(taker.displayName()), "Xác minh", badge)
                + EmailLayout.p("Mở liên kết để chọn người này hoặc bấm \"Không phù hợp\". Số điện thoại của bạn chỉ được gửi cho người bạn chọn.")
                + EmailLayout.button(manageUrl(event.rawToken()), "Xem và chọn");
        emailService.sendEmail(c.getParentEmail(), "Có người nhận lớp của bạn — " + taker.displayName(),
                EmailLayout.wrap("Có người nhận lớp", body));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onChosen(TalentClassEvents.Chosen event) {
        TalentClassTake take = takes.findById(event.takeId()).orElse(null);
        TalentClass c = take == null ? null : classes.findById(take.getClassId()).orElse(null);
        if (c == null) return;
        var taker = takerDirectory.describe(take);
        if (taker.email() == null || taker.email().isBlank()) {
            log.warn("TalentClassEmail: chosen taker has no email, take={}", take.getId());
            return;
        }
        String body = EmailLayout.p("Phụ huynh đã chọn bạn cho lớp <strong>" + esc(TalentClassLabels.subject(c.getSubject()))
                        + "</strong> (" + esc(TalentClassLabels.grades(c.getGradeLevels())) + ").")
                + EmailLayout.table("Phụ huynh", esc(c.getParentName()), "Điện thoại", esc(c.getParentPhone()),
                        "Email", esc(c.getParentEmail()))
                + EmailLayout.p("Hãy liên hệ phụ huynh sớm. Thông tin này chỉ dành cho bạn, vui lòng không chia sẻ.");
        emailService.sendEmail(taker.email(), "Bạn đã được phụ huynh chọn nhận lớp", EmailLayout.wrap("Bạn được chọn nhận lớp", body));
    }

    /**
     * Báo người nhận lớp nhưng chưa được chọn: lớp đã có người nhận / đã đóng / đã hết hạn. Thư lịch sự, song ngữ, chỉ nhắc môn và
     * khối (thông tin đã công khai trên bảng tin) + link về /classes; KHÔNG chứa tên, SĐT, email phụ huynh hay ai được chọn.
     * Mỗi lượt đúng một thư vì chỉ lượt vừa chuyển PENDING → NOT_SELECTED nằm trong sự kiện.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onReleased(TalentClassEvents.Released event) {
        TalentClass c = classes.findById(event.classId()).orElse(null);
        if (c == null) return;
        String subject = TalentClassLabels.subject(c.getSubject());
        String grades = TalentClassLabels.grades(c.getGradeLevels());
        boolean filled = event.reason() == TalentClassEvents.ReleaseReason.FILLED;
        String vi = filled
                ? "Lớp <strong>" + esc(subject) + "</strong> (" + esc(grades) + ") mà bạn đã nhận nay đã có người nhận. Cảm ơn bạn đã quan tâm."
                : "Lớp <strong>" + esc(subject) + "</strong> (" + esc(grades) + ") mà bạn đã nhận nay đã đóng và không còn nhận thêm người dạy. Cảm ơn bạn đã quan tâm.";
        String en = filled
                ? "The <strong>" + esc(subject) + "</strong> class (" + esc(grades) + ") you applied for has now been filled. Thank you for your interest."
                : "The <strong>" + esc(subject) + "</strong> class (" + esc(grades) + ") you applied for has now closed and is no longer accepting tutors. Thank you for your interest.";
        String link = talentUrl + "/classes";
        String body = EmailLayout.p(vi) + EmailLayout.p("Còn nhiều lớp khác đang tìm người dạy trên bảng tin.")
                + EmailLayout.button(link, "Xem các lớp khác")
                + EmailLayout.p(en) + EmailLayout.p("More classes are open on the board.")
                + EmailLayout.button(link, "Browse other classes");
        for (Integer takeId : event.takeIds()) {
            TalentClassTake take = takes.findById(takeId).orElse(null);
            if (take == null) continue;
            var taker = takerDirectory.describe(take);
            if (taker.email() == null || taker.email().isBlank()) continue;
            try {
                emailService.sendEmail(taker.email(), filled ? "Lớp đã có người nhận / Class filled" : "Lớp đã đóng / Class closed",
                        EmailLayout.wrap("Cập nhật lớp / Class update", body));
            } catch (RuntimeException ex) {
                log.warn("TalentClassEmail: release notice failed for take {}: {}", takeId, ex.getClass().getSimpleName());
            }
        }
    }

    private String manageUrl(String rawToken) {
        return talentUrl + "/classes/respond/" + rawToken;
    }

    private static String esc(String s) {
        return EmailLayout.esc(s);
    }
}
