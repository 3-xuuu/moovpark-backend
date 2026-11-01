package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Summary;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;

/**
 * Nhắc việc (FOLLOW_UP_DUE, TASK_OVERDUE) và email tóm tắt buổi sáng (DAILY_DIGEST).
 *
 * <p>Mọi thông báo có khoá chống trùng theo việc hoặc theo (người, ngày) nên job chạy lại, hay chạy trên hai node, không
 * nhắc hai lần. Email tóm tắt gửi trong cửa sổ {@value #DIGEST_WINDOW_MINUTES} phút sau 08:00 GIỜ ĐỊA PHƯƠNG của từng người
 * (không phải giờ máy chủ), chỉ vào ngày làm việc của nước họ, và bỏ qua khi không có gì để báo.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmReminderService {

    static final int DIGEST_WINDOW_MINUTES = 30;
    static final LocalTime DIGEST_AT = LocalTime.of(8, 0);
    /** Việc quá hạn quá lâu thì thôi nhắc: nhắc việc hạn từ nhiều tháng trước chỉ là tiếng ồn. */
    private static final Duration DUE_LOOKBACK = Duration.ofDays(2);
    private static final Duration OVERDUE_AFTER = Duration.ofHours(24);
    private static final Duration OVERDUE_LOOKBACK = Duration.ofDays(30);
    private static final int BATCH = 1000;
    static final String DIGEST_OFF = "digest:off";

    private final JdbcTemplate jdbc;
    private final CrmNotificationService notificationService;
    private final CrmAgendaService agendaService;
    private final CrmViewerZone viewerZone;
    private final UserRepository userRepository;
    private final CrmUserSettingsRepository settingsRepository;

    /**
     * Nhắc việc đến hạn (trong {@code DUE_LOOKBACK} qua) và việc quá hạn trên 24 giờ.
     *
     * @return số thông báo mới
     */
    @Transactional
    public int notifyDueAndOverdue(LocalDateTime now) {
        int created = 0;
        created += notifyTasks("SELECT id, assignee_user_id, contact_id FROM crm_tasks WHERE done_at IS NULL AND due_at <= ? AND due_at > ? LIMIT " + BATCH,
                now, now.minus(DUE_LOOKBACK), CrmNotificationService.FOLLOW_UP_DUE, "due:");
        created += notifyTasks("SELECT id, assignee_user_id, contact_id FROM crm_tasks WHERE done_at IS NULL AND due_at <= ? AND due_at > ? LIMIT " + BATCH,
                now.minus(OVERDUE_AFTER), now.minus(OVERDUE_LOOKBACK), CrmNotificationService.TASK_OVERDUE, "overdue:");
        return created;
    }

    private int notifyTasks(String sql, LocalDateTime upper, LocalDateTime lower, String type, String keyPrefix) {
        int created = 0;
        var rows = jdbc.queryForList(sql, Timestamp.valueOf(upper), Timestamp.valueOf(lower));
        for (Map<String, Object> r : rows) {
            Integer taskId = ((Number) r.get("id")).intValue();
            Integer assignee = ((Number) r.get("assignee_user_id")).intValue();
            Integer contactId = ((Number) r.get("contact_id")).intValue();
            if (notificationService.notify(assignee, type, contactId, Map.of("taskId", taskId), keyPrefix + taskId) != null) {
                created++;
            }
        }
        return created;
    }

    /**
     * Tạo thông báo tóm tắt cho mỗi sales mà lúc này là 08:00-08:30 giờ địa phương của họ, trong ngày làm việc, có việc để báo
     * và chưa tắt tóm tắt. Email đi kèm do {@code CrmNotificationEmailer} gửi sau commit.
     *
     * @return số bản tóm tắt mới
     */
    @Transactional
    public int sendDigests(Instant now) {
        int created = 0;
        for (User user : userRepository.findByRole(UserRole.SYSTEM_SALES)) {
            if (!user.isEnabled() || digestOff(user.getId())) continue;
            ZoneId zone = viewerZone.zoneOf(user);
            ZonedDateTime local = now.atZone(zone);
            LocalTime t = local.toLocalTime();
            if (t.isBefore(DIGEST_AT) || !t.isBefore(DIGEST_AT.plusMinutes(DIGEST_WINDOW_MINUTES))) continue;
            LocalDate day = local.toLocalDate();
            if (!viewerZone.calendarOf(user.getId()).isWorkday(day)) continue;
            Summary s = agendaService.summary(user);
            if (s.overdue() + s.dueToday() + s.leadsPending() + s.inboxUnread() == 0) continue;
            Map<String, Object> payload = Map.of("overdue", s.overdue(), "dueToday", s.dueToday(), "leadsPending", s.leadsPending(),
                    "inboxUnread", s.inboxUnread());
            if (notificationService.notify(user.getId(), CrmNotificationService.DAILY_DIGEST, null, payload,
                    "digest:" + user.getId() + ":" + day) != null) {
                created++;
            }
        }
        return created;
    }

    private boolean digestOff(Integer userId) {
        return settingsRepository.findById(userId).map(CrmUserSettings::getNotificationPrefs)
                .map(p -> p != null && p.contains(DIGEST_OFF)).orElse(false);
    }
}
