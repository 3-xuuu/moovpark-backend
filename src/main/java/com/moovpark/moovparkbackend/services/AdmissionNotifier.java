package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlacementTest;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Email cho LEAD về kiểm tra đầu vào và học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.7). Lead chưa có tài khoản app nên
 * kênh duy nhất là email của lead (nếu có): xác nhận ngay lúc đặt và nhắc trước giờ. Gửi theo ngôn ngữ của trung tâm; thiếu
 * email hoặc gửi lỗi thì bỏ qua — thông báo không bao giờ được làm hỏng việc đặt lịch đã ghi.
 *
 * <p>Giờ học thử là giờ treo tường của trung tâm; giờ kiểm tra đầu vào lưu theo giờ máy chủ (UTC) nên đổi sang giờ trung tâm
 * trước khi hiển thị.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdmissionNotifier {

    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    private final EmailService emailService;
    private final PartnerRepository partnerRepository;
    private final TenantLanguageService tenantLanguageService;
    private final TenantClock clock;

    /** @return true nếu đã gửi (lead có email và không lỗi) */
    public boolean trialBooked(Lead lead, ClassEntity clazz, ClassSchedule schedule) {
        return trial(lead, clazz, schedule, Key.ADMISSION_TRIAL_BOOKED_TITLE, Key.ADMISSION_TRIAL_BOOKED_BODY);
    }

    public boolean trialReminder(Lead lead, ClassEntity clazz, ClassSchedule schedule) {
        return trial(lead, clazz, schedule, Key.ADMISSION_TRIAL_REMINDER_TITLE, Key.ADMISSION_TRIAL_REMINDER_BODY);
    }

    public boolean testBooked(Lead lead, PlacementTest test) {
        return test(lead, test, Key.ADMISSION_TEST_BOOKED_TITLE, Key.ADMISSION_TEST_BOOKED_BODY);
    }

    public boolean testReminder(Lead lead, PlacementTest test) {
        return test(lead, test, Key.ADMISSION_TEST_REMINDER_TITLE, Key.ADMISSION_TEST_REMINDER_BODY);
    }

    private boolean trial(Lead lead, ClassEntity clazz, ClassSchedule schedule, Key title, Key body) {
        if (!hasEmail(lead)) return false;
        try {
            Partner root = rootOf(clazz.getPartnerId());
            String lang = tenantLanguageService.uiLangFor(root.getId());
            return send(lead, lang, root, title, body, clazz.getClassName(), dateOf(schedule.getDate(), lang),
                    schedule.getStartTime() == null ? "" : schedule.getStartTime().format(HOUR_MINUTE),
                    centerName(clazz.getPartnerId(), root));
        } catch (Exception ex) {
            log.warn("Không gửi được email học thử cho lead {}: {}", lead.getId(), ex.getMessage());
            return false;
        }
    }

    private boolean test(Lead lead, PlacementTest test, Key title, Key body) {
        if (!hasEmail(lead)) return false;
        try {
            Partner root = rootOf(test.getPartnerId());
            String lang = tenantLanguageService.uiLangFor(root.getId());
            LocalDateTime local = clock.toLocal(test.getPartnerId(), test.getScheduledAt());
            return send(lead, lang, root, title, body, dateOf(local.toLocalDate(), lang),
                    LocalTime.of(local.getHour(), local.getMinute()).format(HOUR_MINUTE), centerName(test.getPartnerId(), root));
        } catch (Exception ex) {
            log.warn("Không gửi được email kiểm tra đầu vào cho lead {}: {}", lead.getId(), ex.getMessage());
            return false;
        }
    }

    private boolean send(Lead lead, String lang, Partner root, Key title, Key body, Object... args) {
        // Tên lớp / trung tâm do trung tâm nhập: escape trước khi đưa vào HTML.
        Object[] safe = new Object[args.length];
        for (int i = 0; i < args.length; i++) safe[i] = HtmlUtils.htmlEscape(String.valueOf(args[i]));
        String text = ParentNotificationI18n.t(lang, body, safe);
        String html = "<div style=\"font-family:Arial,Helvetica,sans-serif;font-size:15px;line-height:1.6;color:#1b2430\">"
                + "<p>" + text + "</p>"
                + "<p style=\"color:#667085;font-size:13px\">" + HtmlUtils.htmlEscape(root.getName()) + "</p></div>";
        emailService.sendEmail(lead.getParentEmail(), ParentNotificationI18n.t(lang, title), html);
        return true;
    }

    private static boolean hasEmail(Lead lead) {
        return lead != null && lead.getParentEmail() != null && !lead.getParentEmail().isBlank();
    }

    private Partner rootOf(Integer partnerId) {
        Partner node = partnerRepository.findById(partnerId).orElseThrow();
        Integer rootId = node.resolveTenantRootId();
        return rootId.equals(node.getId()) ? node : partnerRepository.findById(rootId).orElse(node);
    }

    /** Tên nơi học: chi nhánh nếu lớp ở chi nhánh, ngược lại tên trung tâm. */
    private String centerName(Integer partnerId, Partner root) {
        if (partnerId.equals(root.getId())) return root.getName();
        return partnerRepository.findById(partnerId).map(Partner::getName).orElse(root.getName());
    }

    private static String dateOf(LocalDate date, String lang) {
        return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}
