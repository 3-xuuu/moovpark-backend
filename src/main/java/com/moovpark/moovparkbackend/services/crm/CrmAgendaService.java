package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Agenda;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.AgendaItem;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.PendingLead;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Summary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * "Hôm nay" của sales: việc và lịch hẹn quá hạn / hôm nay / sắp tới, lead chờ nhận, và các con số của badge.
 *
 * <p>Ngày tính theo múi giờ của NGƯỜI XEM ({@link CrmViewerZone}). Việc hạn 23:59 giờ Hà Nội thuộc "hôm nay" của sales ở
 * Hà Nội dù máy chủ đang ở múi giờ khác; việc hạn nửa đêm đúng thì thuộc ngày mới.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmAgendaService {

    static final int GROUP_LIMIT = 200;
    static final int MAX_DAYS = 30;

    private final JdbcTemplate jdbc;
    private final CrmViewerZone viewerZone;

    /** Nhóm của một mốc: -1 quá hạn, 0 hôm nay, 1 sắp tới. Tách ra thành hàm thuần để test đúng ranh giới nửa đêm. */
    static int bucket(LocalDateTime due, LocalDateTime todayStart, LocalDateTime tomorrowStart) {
        if (due.isBefore(todayStart)) return -1;
        return due.isBefore(tomorrowStart) ? 0 : 1;
    }

    @Transactional(readOnly = true)
    public Agenda agenda(User viewer, CrmScope scope, String scopeParam, String country, int days) {
        if (days < 1 || days > MAX_DAYS) {
            throw new BusinessException("CRM_AGENDA_DAYS_INVALID", "days từ 1 đến " + MAX_DAYS);
        }
        ZoneId zone = viewerZone.zoneOf(viewer);
        LocalDate today = LocalDate.now(zone);
        LocalDateTime todayStart = CrmViewerZone.startOfDay(today, zone);
        LocalDateTime tomorrowStart = CrmViewerZone.startOfDay(today.plusDays(1), zone);
        LocalDateTime end = CrmViewerZone.startOfDay(today.plusDays(1L + days), zone);

        boolean team = "country".equalsIgnoreCase(scopeParam);
        List<Object> args = new ArrayList<>();
        String taskWho;
        String followWho;
        if (team) {
            Set<String> countries = CrmLeadBoardService.managedCountries(scope, country);
            if (countries != null && countries.isEmpty()) {
                return new Agenda(zone.getId(), today, List.of(), List.of(), List.of(), List.of(), false);
            }
            String in = countries == null ? "" : " AND c.country IN (" + String.join(",", Collections.nCopies(countries.size(), "?")) + ")";
            taskWho = in;
            followWho = in + " AND c.owner_user_id IS NOT NULL";
            if (countries != null) args.addAll(countries.stream().sorted().toList());
        } else {
            taskWho = " AND t.assignee_user_id = ?";
            followWho = " AND c.owner_user_id = ?";
            args.add(viewer.getId());
        }
        Timestamp endTs = Timestamp.valueOf(end);

        List<Object> taskArgs = new ArrayList<>(args);
        taskArgs.add(endTs);
        taskArgs.add(GROUP_LIMIT * 3 + 1);
        List<AgendaItem> items = new ArrayList<>(jdbc.query("SELECT t.id, t.contact_id, c.center_name, c.contact_name, t.title, t.due_at, t.type, t.assignee_user_id "
                        + "FROM crm_tasks t JOIN crm_contacts c ON c.id = t.contact_id WHERE t.done_at IS NULL AND c.erased_at IS NULL"
                        + taskWho + " AND t.due_at < ? ORDER BY t.due_at, t.id LIMIT ?",
                (rs, i) -> new AgendaItem("TASK", rs.getInt("id"), rs.getInt("contact_id"), rs.getString("center_name"),
                        rs.getString("contact_name"), rs.getString("title"), rs.getTimestamp("due_at").toLocalDateTime(),
                        CrmTaskType.valueOf(rs.getString("type")), rs.getInt("assignee_user_id")),
                taskArgs.toArray()));

        // Lịch hẹn liên hệ lại của khách CHƯA có việc nào mở. Khách có việc mở thì việc đã là lời nhắc; hiện cả hai là trùng.
        List<Object> followArgs = new ArrayList<>(args);
        followArgs.add(endTs);
        followArgs.add(GROUP_LIMIT * 3 + 1);
        items.addAll(jdbc.query("SELECT c.id, c.center_name, c.contact_name, c.next_follow_up_at, c.owner_user_id FROM crm_contacts c "
                        + "WHERE c.next_follow_up_at IS NOT NULL AND c.erased_at IS NULL AND c.stage NOT IN ('WON', 'LOST')"
                        + followWho + " AND c.next_follow_up_at < ? "
                        + "AND NOT EXISTS (SELECT 1 FROM crm_tasks o WHERE o.contact_id = c.id AND o.done_at IS NULL) "
                        + "ORDER BY c.next_follow_up_at, c.id LIMIT ?",
                (rs, i) -> new AgendaItem("FOLLOW_UP", rs.getInt("id"), rs.getInt("id"), rs.getString("center_name"),
                        rs.getString("contact_name"), null, rs.getTimestamp("next_follow_up_at").toLocalDateTime(),
                        CrmTaskType.OTHER, rs.getInt("owner_user_id")),
                followArgs.toArray()));
        items.sort((a, b) -> a.dueAt().compareTo(b.dueAt()));

        List<AgendaItem> overdue = new ArrayList<>();
        List<AgendaItem> dueToday = new ArrayList<>();
        List<AgendaItem> upcoming = new ArrayList<>();
        boolean truncated = false;
        for (AgendaItem it : items) {
            int b = bucket(it.dueAt(), todayStart, tomorrowStart);
            List<AgendaItem> target = b < 0 ? overdue : b == 0 ? dueToday : upcoming;
            if (target.size() < GROUP_LIMIT) target.add(it);
            else truncated = true;
        }

        // Lead chờ nhận: chỉ của chính người xem (Phase L). Nhóm riêng vì có đồng hồ và phải xử lý trước.
        List<PendingLead> pending = jdbc.query("SELECT c.id, c.center_name, c.country, c.accept_expires_at FROM crm_contacts c "
                        + "WHERE c.owner_user_id = ? AND c.assignment_status = 'PENDING' AND c.erased_at IS NULL "
                        + "ORDER BY c.accept_expires_at NULLS LAST, c.id LIMIT 50",
                (rs, i) -> new PendingLead(rs.getInt("id"), rs.getString("center_name"), rs.getString("country"),
                        rs.getTimestamp("accept_expires_at") == null ? null : rs.getTimestamp("accept_expires_at").toLocalDateTime()),
                viewer.getId());
        return new Agenda(zone.getId(), today, overdue, dueToday, upcoming, pending, truncated);
    }

    /**
     * Số liệu của thanh đầu trang và badge menu bằng MỘT câu SQL (nhiều truy vấn con): web gọi mỗi phút nên không được tốn
     * sáu round trip. Hộp thư chỉ đếm thư của khách mình phụ trách.
     */
    @Transactional(readOnly = true)
    public Summary summary(User viewer) {
        ZoneId zone = viewerZone.zoneOf(viewer);
        LocalDate today = LocalDate.now(zone);
        Timestamp todayStart = Timestamp.valueOf(CrmViewerZone.startOfDay(today, zone));
        Timestamp tomorrowStart = Timestamp.valueOf(CrmViewerZone.startOfDay(today.plusDays(1), zone));
        Integer me = viewer.getId();
        return jdbc.queryForObject("""
                SELECT
                  (SELECT count(*) FROM crm_tasks t JOIN crm_contacts c ON c.id = t.contact_id
                     WHERE t.assignee_user_id = ? AND t.done_at IS NULL AND c.erased_at IS NULL AND t.due_at < ?) AS overdue,
                  (SELECT count(*) FROM crm_tasks t JOIN crm_contacts c ON c.id = t.contact_id
                     WHERE t.assignee_user_id = ? AND t.done_at IS NULL AND c.erased_at IS NULL AND t.due_at >= ? AND t.due_at < ?) AS due_today,
                  (SELECT count(*) FROM crm_contacts c WHERE c.owner_user_id = ? AND c.assignment_status = 'PENDING' AND c.erased_at IS NULL) AS leads_pending,
                  (SELECT count(*) FROM crm_messages m JOIN crm_contacts c ON c.id = m.contact_id
                     WHERE m.direction = 'IN' AND m.done_at IS NULL AND c.owner_user_id = ? AND c.erased_at IS NULL) AS inbox_open,
                  (SELECT count(*) FROM crm_messages m JOIN crm_contacts c ON c.id = m.contact_id
                     WHERE m.direction = 'IN' AND m.read_at IS NULL AND c.owner_user_id = ? AND c.erased_at IS NULL) AS inbox_unread,
                  (SELECT count(*) FROM crm_notifications n WHERE n.user_id = ? AND n.read_at IS NULL) AS notifications_unread
                """,
                (rs, i) -> new Summary(rs.getLong("overdue"), rs.getLong("due_today"), rs.getLong("leads_pending"),
                        rs.getLong("inbox_open"), rs.getLong("inbox_unread"), rs.getLong("notifications_unread")),
                me, todayStart, me, todayStart, tomorrowStart, me, me, me, me);
    }
}
