package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Quyền của chủ dữ liệu theo GDPR: xoá (Điều 17) và xuất toàn bộ dữ liệu (Điều 15, 20).
 *
 * <p>WHY xoá bằng SQL trực tiếp thay vì sửa entity: {@code CrmContact} tự tính lại {@code email_hash} từ email mỗi lần
 * lưu, trong khi sau khi xoá ta phải GIỮ NGUYÊN hash cũ. Hash là cách duy nhất để nhận ra địa chỉ đã xoá khi nó xuất hiện
 * lại (import, thư đến) mà không phải giữ email. Giữ hash không giữ được danh tính: nó là HMAC có khoá bí mật.</p>
 *
 * <p>Xoá KHÔNG xoá dòng: dòng ẩn danh còn lại giữ số liệu tổng hợp (giai đoạn, nước, mốc thời gian) và khoá chặn nhập lại.
 * Thư cũ giữ metadata (thời điểm, trạng thái, chiến dịch) nhưng mất nội dung.</p>
 *
 * <p>Ngoài phạm vi CRM: bản ghi gốc ở {@code partners}/{@code employer_inquiries} (nguồn đồng bộ) là dữ liệu của nghiệp vụ khác
 * và phải xử lý riêng theo yêu cầu của chủ dữ liệu.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmGdprService {

    static final int MIN_REASON = 10;
    static final String ERASED_TEXT = "[đã xoá]";

    private final CrmContactRepository contactRepository;
    private final JdbcTemplate jdbc;
    private final CrmAuditService auditService;
    private final com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository formSubmissions;
    private final CrmFormEventService formEvents;
    private final CrmContactService contactService;
    private final CrmSequenceService sequenceService;

    /** Kết quả của việc xoá: số dòng liên quan đã bị xoá nội dung ở từng bảng (để trả lời chủ dữ liệu). */
    public record ErasureResult(Integer contactId, LocalDateTime erasedAt, int notes, int tasks, int messages, int events) {
    }

    /**
     * Ẩn danh một khách. Idempotent: xoá lại khách đã xoá không làm gì và trả về mốc xoá cũ.
     *
     * @param reason lý do (ví dụ "Yêu cầu của chủ dữ liệu qua email ngày ..."), bắt buộc để nhật ký truy ra được
     */
    @Transactional
    public ErasureResult erase(Integer contactId, String reason, Integer actorUserId) {
        String why = reason == null ? "" : reason.trim();
        if (why.length() < MIN_REASON) {
            throw new BusinessException("CRM_ERASE_REASON_REQUIRED", "Cần ghi lý do xoá dữ liệu, ít nhất " + MIN_REASON + " ký tự");
        }
        if (!contactRepository.existsById(contactId)) {
            throw new ResourceNotFoundException("Không tìm thấy khách CRM " + contactId);
        }
        LocalDateTime already = jdbc.queryForObject("SELECT erased_at FROM crm_contacts WHERE id = ?", LocalDateTime.class, contactId);
        if (already != null) {
            return new ErasureResult(contactId, already, 0, 0, 0, 0);
        }
        // Cắt về micro giây như cột timestamp của Postgres: gọi xoá lần hai phải trả đúng mốc đã lưu.
        LocalDateTime now = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);

        // email_hash KHÔNG đụng tới. Email thay bằng chuỗi giả: cột bắt buộc có giá trị và converter đọc được cả plaintext.
        jdbc.update("""
                UPDATE crm_contacts SET
                    email = ?, phone = NULL, contact_name = NULL, center_name = NULL, consent_note = NULL, lost_reason = NULL,
                    source_note = NULL,
                    consent_basis = NULL, marketing_consent = 'WITHDRAWN', consent_at = ?, unsubscribed_at = COALESCE(unsubscribed_at, ?),
                    next_follow_up_at = NULL, erased_at = ?, updated_at = ?,
                    sla_status = 'NONE', sla_started_at = NULL, sla_due_at = NULL, first_response_at = NULL, sla_breached_at = NULL
                WHERE id = ?
                """, "erased-" + contactId + "@erased.invalid", now, now, now, now, contactId);
        jdbc.update("DELETE FROM crm_contact_tags WHERE contact_id = ?", contactId);

        int notes = jdbc.update("UPDATE crm_notes SET content = ? WHERE contact_id = ?", ERASED_TEXT, contactId);
        int tasks = jdbc.update("UPDATE crm_tasks SET title = ? WHERE contact_id = ?", ERASED_TEXT, contactId);
        // Thư giữ metadata; mất chủ đề, nội dung và địa chỉ người gửi của khách (thư đến). recipient_domain là một phần địa chỉ.
        int messages = jdbc.update("""
                UPDATE crm_messages SET subject = ?, html = NULL, text_body = NULL, recipient_domain = NULL, last_error = NULL,
                    provider_detail = NULL,
                    from_address = CASE WHEN direction = 'IN' THEN 'erased@erased.invalid' ELSE from_address END
                WHERE contact_id = ?
                """, ERASED_TEXT, contactId);
        // Payload webhook chứa địa chỉ người nhận.
        int events = jdbc.update("UPDATE crm_events SET payload = '{}' WHERE contact_id = ?", contactId);
        jdbc.update("UPDATE crm_campaign_exclusions SET recipient_domain = NULL WHERE contact_id = ?", contactId);
        // Phase L: ghi chú từ chối/chuyển lead là chữ tự do, có thể chứa thông tin khách; lần gán đang chờ nhận bị huỷ để job
        // quá hạn không chia lại và không bắn thông báo cho khách đã xoá.
        jdbc.update("UPDATE crm_lead_assignments SET reason_text = NULL WHERE contact_id = ?", contactId);
        jdbc.update("UPDATE crm_lead_assignments SET status = 'CANCELLED', decided_at = ? WHERE contact_id = ? AND status = 'PENDING'",
                now, contactId);
        jdbc.update("UPDATE crm_contacts SET accept_expires_at = NULL, phone_hash = NULL, zalo_user_id = NULL, whatsapp_user_id = NULL WHERE id = ?", contactId);
        // Phase 2: thư 1-1 đang chờ hoặc hẹn giờ của khách này không được gửi nữa (nội dung đã xoá, địa chỉ đã thay bằng chuỗi giả).
        jdbc.update("UPDATE crm_messages SET status = 'CANCELLED' WHERE contact_id = ? AND direction = 'OUT' AND status = 'QUEUED' "
                + "AND claimed_at IS NULL AND campaign_id IS NULL", contactId);

        // Xoá dữ liệu là chặn cứng: không để chuỗi tạo thêm việc cho khách đã ẩn danh.
        sequenceService.stopOpenForContact(contactId, CrmSequenceCloseReason.CONTACT_ERASED, now);

        // Phase B: tên trung tâm và lý do mất deal là bản sao của dữ liệu khách. Deal chỉ mang chữ tự do (lost_note); account
        // chỉ bị ẩn danh khi không còn người liên hệ nào khác (tên trung tâm của một tổ chức nhiều người không phải dữ liệu
        // của riêng người vừa xoá). Account không có tên trung tâm lấy tên người liên hệ nên luôn là dữ liệu cá nhân.
        jdbc.update("UPDATE crm_deals SET lost_note = NULL WHERE primary_contact_id = ?", contactId);
        jdbc.update("""
                UPDATE crm_accounts a SET name = ?, name_key = ?
                WHERE a.id = (SELECT account_id FROM crm_contacts WHERE id = ?)
                  AND NOT EXISTS (SELECT 1 FROM crm_contacts o WHERE o.account_id = a.id AND o.id <> ? AND o.erased_at IS NULL)
                """, ERASED_TEXT, "#c" + contactId, contactId, contactId);
        // Báo giá đã gửi giữ snapshot tên khách để PDF không đổi sau khi gửi. Khi chủ dữ liệu yêu cầu xoá, bỏ phần khách
        // khỏi snapshot; PDF sẽ đọc lại dữ liệu đã ẩn danh thay vì in tên cũ.
        jdbc.update("""
                UPDATE crm_quotes SET document_snapshot = jsonb_set(document_snapshot, '{customer}', '{}'::jsonb, true)
                WHERE deal_id IN (SELECT id FROM crm_deals WHERE primary_contact_id = ?)
                  AND document_snapshot IS NOT NULL
                """, contactId);

        // Phase F: câu trả lời form chứa chính email/SĐT/chữ tự do của khách. Dòng giữ lại để đếm số lượt, nội dung bị xoá.
        java.util.List<Integer> seatedForms = formSubmissions.seatedFormIds(contactId);
        formSubmissions.eraseForContact(contactId);
        // Vé sự kiện bị huỷ nhả chỗ: đôn người chờ lên (bước này tự bỏ qua khi chế độ sự kiện tắt).
        formEvents.promoteForms(seatedForms);

        // Nhật ký chỉ ghi lý do (do admin nhập) và số lượng, không có dữ liệu cá nhân của khách.
        auditService.record(CrmAuditService.ERASED, actorUserId, contactId, null,
                Map.of("reason", why, "notes", notes, "tasks", tasks, "messages", messages));
        return new ErasureResult(contactId, now, notes, tasks, messages, events);
    }

    /** Toàn bộ dữ liệu của một khách, dạng đọc được bằng máy (Điều 20). Email và SĐT ĐẦY ĐỦ: đây là dữ liệu của chính họ. */
    @Transactional
    public Map<String, Object> export(Integer contactId, Integer actorUserId) {
        CrmContact c = contactService.require(contactId);
        Map<String, Object> out = new LinkedHashMap<>();
        Map<String, Object> contact = new LinkedHashMap<>();
        contact.put("id", c.getId());
        contact.put("email", c.getEmail());
        contact.put("phone", c.getPhone());
        contact.put("contactName", c.getContactName());
        contact.put("centerName", c.getCenterName());
        contact.put("province", c.getProvince());
        contact.put("country", c.getCountry());
        contact.put("source", c.getSource());
        // Nội dung form Lead Ads (đã lược câu hỏi nhạy cảm lúc nhận) là dữ liệu của chủ dữ liệu.
        contact.put("sourceNote", c.getSourceNote());
        contact.put("stage", c.getStage());
        contact.put("ownerUserId", c.getOwnerUserId());
        contact.put("createdAt", c.getCreatedAt());
        contact.put("erasedAt", c.getErasedAt());
        contact.put("tags", c.getTags());
        out.put("contact", contact);
        out.put("consent", Map.of("status", String.valueOf(c.getMarketingConsent()),
                "basis", c.getConsentBasis() == null ? "" : c.getConsentBasis(),
                "at", c.getConsentAt() == null ? "" : c.getConsentAt().toString(),
                "unsubscribedAt", c.getUnsubscribedAt() == null ? "" : c.getUnsubscribedAt().toString()));
        out.put("notes", rows("SELECT type, content, occurred_at FROM crm_notes WHERE contact_id = ? ORDER BY occurred_at", contactId));
        out.put("tasks", rows("SELECT title, due_at, done_at FROM crm_tasks WHERE contact_id = ? ORDER BY due_at", contactId));
        out.put("messages", rows("""
                SELECT direction, status, subject, text_body, sent_at, delivered_at, opened_at, clicked_at
                FROM crm_messages WHERE contact_id = ? ORDER BY created_at
                """, contactId));
        // Phase F: câu trả lời form (giải mã khi đọc) — dữ liệu của chính họ.
        out.put("formSubmissions", formSubmissions.findByContactIdOrderBySubmittedAt(contactId).stream().map(s -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("formId", s.getFormId());
            row.put("submittedAt", s.getSubmittedAt().toString());
            row.put("answers", s.getAnswers());
            return row;
        }).toList());
        out.put("stageHistory", rows("SELECT from_stage, to_stage, created_at FROM crm_stage_events WHERE contact_id = ? ORDER BY created_at", contactId));
        auditService.record(CrmAuditService.DATA_EXPORTED, actorUserId, contactId, null, Map.of("sections", out.keySet().size()));
        return out;
    }

    private List<Map<String, Object>> rows(String sql, Integer contactId) {
        return jdbc.queryForList(sql, contactId);
    }
}
