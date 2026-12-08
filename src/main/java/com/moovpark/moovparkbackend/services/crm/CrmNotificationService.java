package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.CrmNotification;
import com.moovpark.moovparkbackend.repositories.CrmNotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Thông báo trong app của CRM (nền cho mọi phase sau). Phase L phát các loại {@code LEAD_*}.
 *
 * <p>WHY {@code MANDATORY}: thông báo phải cùng transaction với sự kiện sinh ra nó. Giao dịch rollback thì thông báo cũng
 * rollback, nếu không người dùng nhận tin về một lần gán chưa từng xảy ra.</p>
 *
 * <p>WHY chèn bằng {@code ON CONFLICT DO NOTHING}: chống trùng phải nằm ở DB. Kiểm "đã có chưa" rồi mới chèn thì hai luồng
 * (job chạy hai node, listener chạy lại) cùng qua bước kiểm rồi cùng chèn.</p>
 *
 * <p>{@code payload} KHÔNG được chứa email, SĐT hay tên khách: chỉ id, mã nước và nhãn không nhạy cảm.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmNotificationService {

    /** Lead mới chưa chia được cho ai: báo marketing/giám đốc để xử lý. */
    public static final String LEAD_CREATED = "LEAD_CREATED";
    /** Có người điền form CRM: báo người phụ trách khách và những người được chọn trong cài đặt form. */
    public static final String FORM_SUBMITTED = "FORM_SUBMITTED";
    public static final String LEAD_ASSIGNED = "LEAD_ASSIGNED";
    public static final String LEAD_DECLINED = "LEAD_DECLINED";
    public static final String LEAD_EXPIRED = "LEAD_EXPIRED";
    public static final String LEAD_ESCALATED = "LEAD_ESCALATED";
    public static final String LEAD_TRANSFERRED = "LEAD_TRANSFERRED";
    public static final String LEAD_STALE = "LEAD_STALE";
    // Phase 2
    public static final String CUSTOMER_REPLIED = "CUSTOMER_REPLIED";
    public static final String FOLLOW_UP_DUE = "FOLLOW_UP_DUE";
    public static final String TASK_OVERDUE = "TASK_OVERDUE";
    public static final String DAILY_DIGEST = "DAILY_DIGEST";
    /** Giám đốc nước vừa tạo tài khoản sales (màn Đội của tôi): báo mọi admin để HQ biết và khoá kịp nếu bất thường. */
    public static final String TEAM_MEMBER_CREATED = "TEAM_MEMBER_CREATED";
    // Phase C
    public static final String SLA_WARNING = "SLA_WARNING";
    public static final String SLA_BREACHED = "SLA_BREACHED";
    // Phase D
    /** Báo giá vừa vào bước chờ duyệt: gửi cho giám đốc nước (L1) hoặc HQ (L2). */
    public static final String QUOTE_APPROVAL_NEEDED = "QUOTE_APPROVAL_NEEDED";

    /** Phát sau khi thông báo mới được ghi: listener AFTER_COMMIT gửi email nếu loại đó cần email. */
    public record Created(Long notificationId, Integer userId, String type) {
    }

    public record Page(List<NotificationView> items, long unread, boolean hasMore) {
    }

    public record NotificationView(Long id, String type, Integer contactId, String payload, LocalDateTime createdAt,
                                   LocalDateTime readAt) {
    }

    private final CrmNotificationRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher events;

    /**
     * @return id thông báo mới, hoặc null nếu {@code dedupeKey} đã có (không tạo trùng)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Long notify(Integer userId, String type, Integer contactId, Map<String, ?> payload, String dedupeKey) {
        List<Long> ids = jdbcTemplate.queryForList(
                "INSERT INTO crm_notifications (user_id, type, contact_id, payload, dedupe_key) VALUES (?, ?, ?, ?, ?) "
                        + "ON CONFLICT (dedupe_key) DO NOTHING RETURNING id",
                Long.class, userId, type, contactId, toJson(payload), dedupeKey);
        if (ids.isEmpty()) {
            return null;
        }
        events.publishEvent(new Created(ids.get(0), userId, type));
        return ids.get(0);
    }

    /** Gửi cho nhiều người, mỗi người một thông báo (khoá chống trùng có thêm id người nhận). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void notifyAll(Collection<Integer> userIds, String type, Integer contactId, Map<String, ?> payload, String dedupeKey) {
        for (Integer userId : userIds) {
            notify(userId, type, contactId, payload, dedupeKey + ":u" + userId);
        }
    }

    @Transactional(readOnly = true)
    public Page list(Integer userId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        var result = repository.findByUserIdOrderByCreatedAtDescIdDesc(userId, PageRequest.of(Math.max(page, 0), safeSize));
        List<NotificationView> items = result.getContent().stream().map(CrmNotificationService::view).toList();
        return new Page(items, repository.countByUserIdAndReadAtIsNull(userId), result.hasNext());
    }

    @Transactional(readOnly = true)
    public long unread(Integer userId) {
        return repository.countByUserIdAndReadAtIsNull(userId);
    }

    /** Đánh dấu đã đọc. {@code ids} rỗng hoặc null = đọc hết. Chỉ đụng thông báo của chính người gọi. */
    @Transactional
    public int markRead(Integer userId, Collection<Long> ids) {
        LocalDateTime now = LocalDateTime.now();
        if (ids == null || ids.isEmpty()) {
            return repository.markAllRead(userId, now);
        }
        return repository.markRead(userId, ids, now);
    }

    private static NotificationView view(CrmNotification n) {
        return new NotificationView(n.getId(), n.getType(), n.getContactId(), n.getPayload(), n.getCreatedAt(), n.getReadAt());
    }

    private String toJson(Map<String, ?> payload) {
        if (payload == null || payload.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được nội dung thông báo CRM", e);
        }
    }
}
