package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.repositories.CrmNotificationRepository;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;

/**
 * Gửi email ngay cho thông báo LEAD_ASSIGNED, bằng mail hệ thống của app (không phải Resend của chiến dịch), theo ngôn ngữ
 * người nhận.
 *
 * <p>WHY AFTER_COMMIT: chỉ gửi khi lần gán đã chắc chắn được ghi; rollback thì không có thư nào. WHY chiếm
 * {@code emailed_at} trước khi gửi: listener hay job chạy lại vẫn gửi đúng một thư (UPDATE có điều kiện trả 0 cho bên thua).
 * Đổi lại, nếu gửi lỗi sau khi chiếm thì thư đó mất; chuông trong app vẫn còn nên chấp nhận.</p>
 *
 * <p>Thư KHÔNG chứa tên, email hay SĐT khách: chỉ nước và đường dẫn vào hồ sơ.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrmNotificationEmailer {

    private final CrmNotificationRepository notificationRepository;
    private final CrmUserSettingsRepository settingsRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;

    @Value("${app.crm.leads.web-base-url:https://moovpark.com}")
    private String webBaseUrl;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onCreated(CrmNotificationService.Created event) {
        if (!CrmNotificationService.LEAD_ASSIGNED.equals(event.type())) {
            return;
        }
        try {
            var user = userRepository.findById(event.userId()).orElse(null);
            var notification = notificationRepository.findById(event.notificationId()).orElse(null);
            if (user == null || notification == null || user.getEmail() == null || !user.isEnabled()) {
                return;
            }
            if (notificationRepository.claimEmail(event.notificationId(), LocalDateTime.now()) == 0) {
                return;
            }
            boolean vi = settingsRepository.findById(user.getId())
                    .map(s -> s.getLocale() == null || s.getLocale().toLowerCase().startsWith("vi")).orElse(true);
            String link = HtmlUtils.htmlEscape(webBaseUrl + "/admin/crm/contacts/" + notification.getContactId());
            String subject = vi ? "Bạn có lead mới cần nhận" : "A new lead is waiting for you to accept";
            String body = vi
                    ? "<p>Bạn vừa được giao một lead mới. Hãy nhận hoặc từ chối trong thời hạn để lead không bị chia lại.</p>"
                    + "<p><a href=\"" + link + "\">Mở lead</a></p>"
                    : "<p>A new lead was assigned to you. Accept or decline it in time, otherwise it is reassigned.</p>"
                    + "<p><a href=\"" + link + "\">Open the lead</a></p>";
            emailService.sendEmail(user.getEmail(), subject, body);
        } catch (RuntimeException ex) {
            // Không để lỗi mail lan ra: lần gán đã commit, chuông trong app vẫn báo.
            log.warn("CRM lead email failed: {}", ex.getClass().getSimpleName());
        }
    }
}
