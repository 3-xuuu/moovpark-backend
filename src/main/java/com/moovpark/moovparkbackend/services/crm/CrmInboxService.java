package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hộp thư của sales: thư khách gửi tới, "cần xử lý" hay "đã xong", đã đọc hay chưa.
 *
 * <p>Khi khách trả lời, người phụ trách nhận một việc "Trả lời khách" và một thông báo CUSTOMER_REPLIED. Việc đó xong khi
 * thư được đánh dấu xong hoặc khi sales gửi thư trả lời.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmInboxService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int SNIPPET_MAX = 160;

    public record InboxRow(String channel, Integer messageId, Integer contactId, String centerName, String contactName, String subject, String snippet,
                           LocalDateTime receivedAt, LocalDateTime readAt, LocalDateTime doneAt, Integer ownerUserId, boolean unverified,
                           /** Phase C: SLA phản hồi của khách. */
                           String slaStatus, LocalDateTime slaDueAt) {
    }

    private final JdbcTemplate jdbc;
    private final CrmContactService contactService;
    private final CrmNotificationService notificationService;
    private final CrmSlaService slaService;

    // ------------------------------------------------------------------ khi khách trả lời

    /**
     * Gọi trong transaction ghi thư đến. Tạo việc EMAIL nguồn REPLY cho người phụ trách (nếu có) và thông báo cho họ.
     *
     * <p>WHY chèn bằng {@code ON CONFLICT DO NOTHING}: webhook có thể chạy lại cùng một thư; chỉ mục duy nhất theo thư gốc
     * bảo đảm một thư chỉ sinh một việc và một thông báo.</p>
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void onCustomerReply(CrmContact contact, CrmMessage message) {
        Integer owner = contact.getOwnerUserId();
        if (owner == null) {
            return;
        }
        boolean zalo = "ZALO".equals(message.getChannel());
        boolean whatsapp = "WHATSAPP".equals(message.getChannel());
        String title = whatsapp ? "Trả lời khách (WhatsApp)" : zalo ? "Trả lời khách (Zalo)" : "Trả lời khách";
        String type = whatsapp ? "WHATSAPP" : zalo ? "ZALO" : "EMAIL";
        jdbc.update("INSERT INTO crm_tasks (contact_id, title, due_at, assignee_user_id, created_by_user_id, type, source, source_message_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, 'REPLY', ?) ON CONFLICT DO NOTHING",
                contact.getId(), title, Timestamp.valueOf(LocalDateTime.now()), owner, owner,
                type, message.getId());
        notificationService.notify(owner, CrmNotificationService.CUSTOMER_REPLIED, contact.getId(),
                Map.of("messageId", message.getId()), "replied:" + message.getId());
        // Phase C: khách gửi thư/tin mới = mở lần đo SLA mới cho người phụ trách. Trả lời tự động không đi vào đây.
        LocalDateTime at = message.getSentAt() != null ? message.getSentAt() : LocalDateTime.now();
        slaService.onCustomerMessage(contact.getId(), contact.getCountry(), owner, at);
    }

    // ------------------------------------------------------------------ danh sách

    /**
     * @param scopeParam {@code mine} (khách tôi phụ trách, mặc định) hoặc {@code country} (khách trong nước tôi quản)
     * @param status     {@code open} (chưa xong, mặc định), {@code done} hoặc {@code all}
     */
    @Transactional(readOnly = true)
    public PageResult<InboxRow> list(User viewer, CrmScope scope, String scopeParam, String country, String status, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE m.direction = 'IN' AND c.erased_at IS NULL");
        if ("country".equalsIgnoreCase(scopeParam)) {
            Set<String> countries = CrmLeadBoardService.managedCountries(scope, country);
            if (countries != null) {
                if (countries.isEmpty()) return new PageResult<>(List.of(), safePage, safeSize, 0);
                where.append(" AND c.country IN (").append(String.join(",", Collections.nCopies(countries.size(), "?"))).append(')');
                args.addAll(countries.stream().sorted().toList());
            }
        } else {
            where.append(" AND c.owner_user_id = ?");
            args.add(viewer.getId());
        }
        String st = status == null ? "open" : status.toLowerCase();
        if ("open".equals(st)) {
            where.append(" AND m.done_at IS NULL");
        } else if ("done".equals(st)) {
            where.append(" AND m.done_at IS NOT NULL");
        } else if (!"all".equals(st)) {
            throw new BusinessException("CRM_INBOX_STATUS_INVALID", "status chỉ nhận open, done hoặc all");
        }
        String from = " FROM crm_messages m JOIN crm_contacts c ON c.id = m.contact_id";
        Long total = jdbc.queryForObject("SELECT count(*)" + from + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(safeSize);
        pageArgs.add((long) safePage * safeSize);
        List<InboxRow> items = jdbc.query("SELECT m.channel, m.id, m.contact_id, c.center_name, c.contact_name, m.subject, "
                        + "left(regexp_replace(COALESCE(m.text_body, ''), '\\s+', ' ', 'g'), " + SNIPPET_MAX + ") AS snippet, "
                        + "COALESCE(m.sent_at, m.created_at) AS received_at, m.read_at, m.done_at, c.owner_user_id, "
                        + "c.sla_status, c.sla_due_at, "
                        + "EXISTS (SELECT 1 FROM crm_contact_tags g WHERE g.contact_id = c.id AND g.tag IN ('" + CrmInboundService.UNVERIFIED_TAG + "', '" + CrmZaloInboundService.UNVERIFIED_TAG + "', '" + CrmWhatsAppInboundService.UNVERIFIED_TAG + "')) AS unverified"
                        + from + where + " ORDER BY COALESCE(m.sent_at, m.created_at) DESC, m.id DESC LIMIT ? OFFSET ?",
                (rs, i) -> new InboxRow(rs.getString("channel"), rs.getInt("id"), rs.getInt("contact_id"), rs.getString("center_name"), rs.getString("contact_name"),
                        rs.getString("subject"), rs.getString("snippet"), rs.getTimestamp("received_at").toLocalDateTime(),
                        rs.getTimestamp("read_at") == null ? null : rs.getTimestamp("read_at").toLocalDateTime(),
                        rs.getTimestamp("done_at") == null ? null : rs.getTimestamp("done_at").toLocalDateTime(),
                        (Integer) rs.getObject("owner_user_id"), rs.getBoolean("unverified"), rs.getString("sla_status"),
                        rs.getTimestamp("sla_due_at") == null ? null : rs.getTimestamp("sla_due_at").toLocalDateTime()),
                pageArgs.toArray());
        return new PageResult<>(items, safePage, safeSize, total == null ? 0 : total);
    }

    // ------------------------------------------------------------------ đọc / xong / mở lại

    /** Mở xem. Idempotent: lần hai không đổi mốc đã đọc. */
    @Transactional
    public void markRead(Integer messageId, User actor) {
        requireInbound(messageId);
        jdbc.update("UPDATE crm_messages SET read_at = ?, read_by = ? WHERE id = ? AND read_at IS NULL",
                Timestamp.valueOf(LocalDateTime.now()), actor.getId(), messageId);
    }

    /** Đã xử lý: đánh dấu xong (và đã đọc) và đóng việc "Trả lời khách" sinh ra từ thư này. */
    @Transactional
    public void markDone(Integer messageId, User actor) {
        requireInbound(messageId);
        completeReplyArtifacts(messageId, actor.getId());
    }

    /** Hoàn tác "xong": thư về lại "cần xử lý" và việc trả lời được mở lại. */
    @Transactional
    public void reopen(Integer messageId, User actor) {
        requireInbound(messageId);
        jdbc.update("UPDATE crm_messages SET done_at = NULL, done_by = NULL WHERE id = ?", messageId);
        jdbc.update("UPDATE crm_tasks SET done_at = NULL, completed_by_user_id = NULL, updated_at = now() "
                + "WHERE source = 'REPLY' AND source_message_id = ? AND done_at IS NOT NULL", messageId);
    }

    /** Dùng khi sales gửi thư trả lời: thư gốc coi như đã xong. Không làm gì nếu {@code messageId} không phải thư đến. */
    @Transactional
    public void completeReplyArtifacts(Integer messageId, Integer actorUserId) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        jdbc.update("UPDATE crm_messages SET done_at = COALESCE(done_at, ?), done_by = COALESCE(done_by, ?), "
                + "read_at = COALESCE(read_at, ?), read_by = COALESCE(read_by, ?) WHERE id = ? AND direction = 'IN'",
                now, actorUserId, now, actorUserId, messageId);
        jdbc.update("UPDATE crm_tasks SET done_at = ?, completed_by_user_id = ?, updated_at = now() "
                + "WHERE source = 'REPLY' AND source_message_id = ? AND done_at IS NULL", now, actorUserId, messageId);
    }

    private void requireInbound(Integer messageId) {
        Boolean inbound = jdbc.query("SELECT direction FROM crm_messages WHERE id = ?",
                rs -> rs.next() ? CrmMessageDirection.IN.name().equals(rs.getString(1)) : null, messageId);
        if (inbound == null) {
            throw new ResourceNotFoundException("Không tìm thấy thư " + messageId);
        }
        if (!inbound) {
            throw new BusinessException("CRM_INBOX_NOT_INBOUND", "Chỉ thư khách gửi tới mới có trạng thái đã đọc / đã xong");
        }
    }
}
