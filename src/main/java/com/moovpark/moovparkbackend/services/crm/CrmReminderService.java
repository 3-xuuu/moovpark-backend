package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Summary;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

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
    /** Người dùng muốn nhận email thông báo ngay cả ngoài giờ làm việc (không hoãn vào tóm tắt sáng). */
    static final String ALWAYS_EMAIL = "email:always";

    private final JdbcTemplate jdbc;
    private final CrmNotificationService notificationService;
    private final CrmAgendaService agendaService;
    private final CrmViewerZone viewerZone;
    private final UserRepository userRepository;
    private final CrmUserSettingsRepository settingsRepository;
    private final StaffTerritoryRepository territoryRepository;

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
     * Tạo thông báo tóm tắt cho mỗi sales VÀ mỗi giám đốc nước mà lúc này là giờ nhận tóm tắt (mặc định 08:00, đổi được trong
     * cài đặt) trong cửa sổ {@value #DIGEST_WINDOW_MINUTES} phút, theo giờ địa phương của họ, vào ngày làm việc của nước họ.
     * Email đi kèm do {@code CrmNotificationEmailer} gửi sau commit.
     *
     * <p>Mỗi người nhận ĐÚNG MỘT bản mỗi ngày (khoá chống trùng theo người và ngày), gồm: việc của chính họ, các thông báo
     * bị hoãn vì đến lúc họ ngoài giờ làm việc ({@code email_deferred_at}), và với giám đốc là bức tranh của nước mình quản
     * (khách quá SLA, lead đang chờ nhận). Không có gì để báo thì bỏ qua.</p>
     *
     * @return số bản tóm tắt mới
     */
    @Transactional
    public int sendDigests(Instant now) {
        int created = 0;
        // Mốc cắt lấy MỘT lần: chỉ các thông báo hoãn trước mốc này được đếm và đánh dấu "đã gộp". Một thông báo bị hoãn giữa
        // lúc đếm và lúc đánh dấu (transaction khác) sẽ ở lại cho bản tóm tắt sau, không bị đánh dấu mà chưa từng được báo.
        LocalDateTime cutoff = LocalDateTime.now();
        Map<Integer, User> recipients = new LinkedHashMap<>();
        Map<Integer, Set<String>> managed = managedCountries();
        userRepository.findByRole(UserRole.SYSTEM_SALES).forEach(u -> recipients.put(u.getId(), u));
        if (!managed.isEmpty()) userRepository.findAllById(managed.keySet()).forEach(u -> recipients.putIfAbsent(u.getId(), u));

        // Một truy vấn cho cài đặt của mọi người nhận thay vì mỗi người một lần.
        Map<Integer, CrmUserSettings> settingsById = new java.util.HashMap<>();
        settingsRepository.findAllById(recipients.keySet()).forEach(s -> settingsById.put(s.getUserId(), s));

        for (User user : recipients.values()) {
            if (!user.isEnabled()) continue;
            ZoneId zone = viewerZone.zoneOf(user);
            ZonedDateTime local = now.atZone(zone);
            LocalTime t = local.toLocalTime();
            CrmUserSettings settings = settingsById.get(user.getId());
            LocalTime configured = settings != null && settings.getDigestAt() != null ? settings.getDigestAt() : DIGEST_AT;
            // Không gửi trước giờ bắt đầu làm việc của nước họ: thông báo đến trong khoảng (giờ nhận, giờ bắt đầu) bị hoãn vì
            // chưa phải giờ làm việc, và khoá chống trùng chỉ cho một bản mỗi ngày. Nếu bản tóm tắt đi sớm hơn giờ bắt đầu,
            // chúng phải đợi tới sáng hôm sau.
            LocalTime workStart = viewerZone.calendarOf(user.getId()).workStart();
            LocalTime at = configured.isBefore(workStart) ? workStart : configured;
            if (t.isBefore(at) || !t.isBefore(at.plusMinutes(DIGEST_WINDOW_MINUTES))) continue;
            if (settings != null && hasToken(settings.getNotificationPrefs(), DIGEST_OFF)) continue;
            LocalDate day = local.toLocalDate();
            if (!viewerZone.calendarOf(user.getId()).isWorkday(day)) continue;

            Summary s = agendaService.summary(user);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("overdue", s.overdue());
            payload.put("dueToday", s.dueToday());
            payload.put("leadsPending", s.leadsPending());
            payload.put("inboxUnread", s.inboxUnread());
            long total = s.overdue() + s.dueToday() + s.leadsPending() + s.inboxUnread();

            Map<String, Long> deferred = deferredCounts(user.getId(), cutoff);
            deferred.forEach(payload::put);
            total += deferred.values().stream().mapToLong(Long::longValue).sum();

            Set<String> countries = managed.get(user.getId());
            if (countries != null && !countries.isEmpty()) {
                long[] team = teamCounts(countries);
                payload.put("teamBreached", team[0]);
                payload.put("teamPending", team[1]);
                total += team[0] + team[1];
            }
            if (total == 0) continue;

            if (notificationService.notify(user.getId(), CrmNotificationService.DAILY_DIGEST, null, payload,
                    "digest:" + user.getId() + ":" + day) != null) {
                created++;
                // Chỉ đánh dấu "đã gộp" khi bản tóm tắt thật sự được tạo: nếu khoá chống trùng chặn (đã có bản hôm nay) thì
                // các thông báo hoãn vẫn chờ bản sau, không bị mất.
                markDigested(user.getId(), cutoff);
            }
        }
        return created;
    }

    /** Nước mà mỗi người là giám đốc (chỉ người có ít nhất một nước). */
    private Map<Integer, Set<String>> managedCountries() {
        Map<Integer, Set<String>> out = new LinkedHashMap<>();
        territoryRepository.findByManagerTrue().forEach(t -> out
                .computeIfAbsent(Math.toIntExact(t.getUserId()), k -> new LinkedHashSet<>()).add(t.getCountry()));
        return out;
    }

    /**
     * Số thông báo đã hoãn của một người, nhóm theo loại, dưới tên khoá của payload tóm tắt (chỉ khoá có giá trị > 0).
     */
    private Map<String, Long> deferredCounts(Integer userId, LocalDateTime cutoff) {
        Map<String, Long> out = new LinkedHashMap<>();
        jdbc.query("SELECT type, count(*) AS n FROM crm_notifications WHERE user_id = ? AND email_deferred_at IS NOT NULL "
                + "AND email_digested_at IS NULL AND email_deferred_at <= ? GROUP BY type", rs -> {
            String key = switch (rs.getString("type")) {
                case CrmNotificationService.LEAD_ASSIGNED -> "deferredLeads";
                case CrmNotificationService.SLA_WARNING, CrmNotificationService.SLA_BREACHED -> "deferredSla";
                case CrmNotificationService.QUOTE_APPROVAL_NEEDED -> "deferredQuotes";
                case CrmNotificationService.CUSTOMER_REPLIED -> "deferredReplies";
                default -> null;
            };
            if (key != null) out.merge(key, rs.getLong("n"), Long::sum);
        }, userId, Timestamp.valueOf(cutoff));
        return out;
    }

    /** Chỉ các loại {@link #deferredCounts} biết đếm: loại khác không bao giờ bị hoãn, nhưng đánh dấu hẹp vẫn an toàn hơn. */
    private void markDigested(Integer userId, LocalDateTime cutoff) {
        jdbc.update("UPDATE crm_notifications SET email_digested_at = ? WHERE user_id = ? AND email_deferred_at IS NOT NULL "
                + "AND email_digested_at IS NULL AND email_deferred_at <= ? AND type IN ('LEAD_ASSIGNED', 'SLA_WARNING', "
                + "'SLA_BREACHED', 'QUOTE_APPROVAL_NEEDED', 'CUSTOMER_REPLIED')",
                Timestamp.valueOf(LocalDateTime.now()), userId, Timestamp.valueOf(cutoff));
    }

    /** {@code [khách quá SLA, lead chờ nhận]} ở các nước, trong MỘT truy vấn (FILTER thay vì hai lần quét). */
    private long[] teamCounts(Set<String> countries) {
        String in = String.join(",", java.util.Collections.nCopies(countries.size(), "?"));
        return jdbc.queryForObject("SELECT count(*) FILTER (WHERE sla_status = 'BREACHED'), "
                + "count(*) FILTER (WHERE assignment_status = 'PENDING') FROM crm_contacts WHERE erased_at IS NULL AND country IN ("
                + in + ")", (rs, i) -> new long[]{rs.getLong(1), rs.getLong(2)}, countries.toArray());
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
        return withToken(prefs, DIGEST_OFF, !enabled);
    }

    /** Thêm ({@code present}) hoặc bỏ một token khỏi danh sách, giữ nguyên các token khác. Trả null khi không còn token nào. */
    static String withToken(String prefs, String token, boolean present) {
        java.util.LinkedHashSet<String> tokens = new java.util.LinkedHashSet<>();
        if (prefs != null) {
            for (String t : prefs.split(",")) {
                if (!t.isBlank() && !t.trim().equals(token)) tokens.add(t.trim());
            }
        }
        if (present) tokens.add(token);
        return tokens.isEmpty() ? null : String.join(",", tokens);
    }
}
