package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentParentRequest;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentParentRequestRepository;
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
 * Báo trung tâm khi có yêu cầu phụ huynh mới (TALENT_PLAN B12). AFTER_COMMIT + @Async, mirror JobApplicationEmailListener:
 * yêu cầu chỉ có thật khi transaction gửi form commit, và gửi thư không được làm chậm form công khai.
 *
 * <p>Thư không chứa tên, SĐT hay email phụ huynh: dữ liệu cá nhân chỉ xem trong màn tuyển dụng (đã đăng nhập), không rải ra
 * hộp thư. Tiếng Anh như các thư khác gửi trung tâm ở luồng Talent.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentParentRequestEmailListener {

    private final TalentParentRequestRepository requests;
    private final PartnerRepository partners;
    private final EmailService emailService;

    @Value("${app.admin.url:https://admin.moovpark.com}")
    private String adminUrl;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onSubmitted(TalentParentRequestSubmittedEvent event) {
        TalentParentRequest request = requests.findById(event.requestId()).orElse(null);
        if (request == null) {
            log.warn("ParentRequestEmail: request not found id={}", event.requestId());
            return;
        }
        Partner center = partners.findById(request.getPartnerId()).orElse(null);
        if (center == null || center.getEmail() == null || center.getEmail().isBlank()) {
            log.warn("ParentRequestEmail: skip — center has no email, request={}", request.getId());
            return;
        }
        String body = EmailLayout.p("A parent has sent your center a tutoring request on Moov Talent.")
                + EmailLayout.table(
                        "Subject", esc(request.getSubject()),
                        "Grade", esc(request.getGradeLevel()),
                        "Schedule", esc(request.getSchedule()),
                        "Location", esc(request.getLocation()),
                        "Budget", esc(request.getBudget()))
                + EmailLayout.p("Open Recruitment to review the request. The parent's phone and email are shown after you accept it as a draft job post.")
                + EmailLayout.button(adminUrl + "/recruitment", "View the request");
        emailService.sendEmail(center.getEmail(), "New tutoring request — " + request.getSubject(),
                EmailLayout.wrap("New parent request", body));
        log.info("ParentRequestEmail sent: request={}, center={}", request.getId(), center.getId());
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
