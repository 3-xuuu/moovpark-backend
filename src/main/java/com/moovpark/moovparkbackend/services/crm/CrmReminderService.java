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
        // Việc "Trả lời khách" (REPLY) không nhắc FOLLOW_UP_DUE: người phụ trách đã nhận CUSTOMER_REPLIED cho đúng thư đó.
        created += notifyTasks(now, now.minus(DUE_LOOKBACK), CrmNotificationService.FOLLOW_UP_DUE, "due:", " AND t.source <> 'REPLY'");
        created += notifyTasks(now.minus(OVERDUE_AFTER), now.minus(OVERDUE_LOOKBACK), CrmNotificationService.TASK_OVERDUE, "overdue:", "");
        return created;
    }

    /**
     * WHY chỉ chọn việc CHƯA có thông báo (NOT EXISTS theo khoá chống trùng) và sắp theo hạn: lô 1.000 dòng lần sau là các việc
     * mới, không phải 1.000 việc cũ đã báo rồi; nếu không, tồn đọng lớn làm các việc sau lô đầu không bao giờ được nhắc.
     * Khách đã xoá dữ liệu (GDPR) bị bỏ.
     */
    private int notifyTasks(LocalDateTime upper, LocalDateTime lower, String type, String keyPrefix, String extra) {
        int created = 0;
        var rows = jdbc.queryForList("SELECT t.id, t.assignee_user_id, t.contact_id FROM crm_tasks t JOIN crm_contacts c ON c.id = t.contact_id "
                + "WHERE t.done_at IS NULL AND c.erased_at IS NULL AND t.due_at <= ? AND t.due_at > ?" + extra
                + " AND NOT EXISTS (SELECT 1 FROM crm_notifications n WHERE n.dedupe_key = '" + keyPrefix + "' || t.id) "
                + "ORDER BY t.due_at, t.id LIMIT " + BATCH, Timestamp.valueOf(upper), Timestamp.valueOf(lower));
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
            if (!user.isEnabled()) continue;
            ZoneId zone = viewerZone.zoneOf(user);
            ZonedDateTime local = now.atZone(zone);
            LocalTime t = local.toLocalTime();
            if (t.isBefore(DIGEST_AT) || !t.isBefore(DIGEST_AT.plusMinutes(DIGEST_WINDOW_MINUTES))) continue;
            // Kiểm tắt tóm tắt SAU cửa sổ giờ: phần lớn lần chạy trong ngày không rơi vào cửa sổ nên khỏi tra cài đặt từng người.
            if (digestOff(user.getId())) continue;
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
                .map(p -> hasToken(p, DIGEST_OFF)).orElse(false);
    }

    /** {@code notification_prefs} là danh sách token cách nhau dấu phẩy (ví dụ {@code digest:off}); so khớp đúng token, không tìm chuỗi con. */
    static boolean hasToken(String prefs, String token) {
        if (prefs == null) return false;
        for (String t : prefs.split(",")) {
            if (t.trim().equals(token)) return true;
        }
        return false;
    }

    /** Bật/tắt token tóm tắt mà giữ nguyên các token khác của người dùng. Trả null khi không còn token nào. */
    static String withDigest(String prefs, boolean enabled) {
        java.util.LinkedHashSet<String> tokens = new java.util.LinkedHashSet<>();
        if (prefs != null) {
            for (String t : prefs.split(",")) {
                if (!t.isBlank() && !t.trim().equals(DIGEST_OFF)) tokens.add(t.trim());
            }
        }
        if (!enabled) tokens.add(DIGEST_OFF);
        return tokens.isEmpty() ? null : String.join(",", tokens);
    }
}
