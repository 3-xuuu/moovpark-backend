package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmEvent;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Ghi tin Zalo OA đến vào hồ sơ khách và Hộp thư.
 *
 * <p>Khớp khách theo {@code zalo_user_id}. Người lạ: tạo khách mới (email giả {@code zalo-<id>@zalo.invalid} vì cột email bắt
 * buộc; không thể nhận thư và không đủ điều kiện vào chiến dịch), gắn thẻ "chưa xác minh" và đi qua chia vùng như mọi khách
 * mới. Sales gắn id Zalo vào khách đã có bằng API liên kết.</p>
 *
 * <p>CHƯA kiểm với Zalo thật: tên sự kiện ({@code user_send_text}) và dạng body ({@code sender.id}, {@code message.msg_id},
 * {@code message.text}, {@code timestamp}) lấy từ mã nguồn cộng đồng. Các sự kiện khác (ảnh, theo dõi, bỏ theo dõi) bị bỏ qua.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmZaloInboundService {

    public static final String UNVERIFIED_TAG = "zalo-chua-xac-minh";
    public static final String SENDER = "zalo-inbound";
    static final String EVENT_TEXT = "user_send_text";
    private static final int TEXT_MAX = 20_000;

    public enum Outcome { APPLIED, IGNORED, DUPLICATE }

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmEventRepository eventRepository;
    private final CrmInboxService inboxService;
    private final CrmScoreService scoreService;
    private final CrmSequenceService sequenceService;

    @Transactional
    public Outcome handle(JsonNode event) {
        if (!EVENT_TEXT.equals(event.path("event_name").asText(""))) {
            return Outcome.IGNORED;
        }
        String zaloUserId = event.path("sender").path("id").asText("").trim();
        String msgId = event.path("message").path("msg_id").asText("").trim();
        String text = event.path("message").path("text").asText("");
        if (zaloUserId.isEmpty() || msgId.isEmpty() || text.isBlank() || zaloUserId.length() > 40) {
            return Outcome.IGNORED;
        }
        String eventKey = "zalo:" + msgId;
        if (eventRepository.existsBySvixId(eventKey)) {
            return Outcome.DUPLICATE;
        }
        CrmContact contact = contactRepository.findByZaloUserId(zaloUserId).orElseGet(() -> createStranger(zaloUserId));
        // Phòng thủ: xoá GDPR luôn xoá zalo_user_id nên khách đã xoá không khớp được ở trên. Người đã xoá mà nhắn lại sẽ thành khách
        // MỚI (họ chủ động liên hệ lại); cố ý không giữ mã băm id Zalo để chặn, vì đó vẫn là định danh của người đã yêu cầu xoá.
        if (contact.getErasedAt() != null) {
            return Outcome.IGNORED;
        }
        LocalDateTime at = occurredAt(event);
        LocalDateTime now = LocalDateTime.now();

        CrmMessage saved = messageRepository.save(CrmMessage.builder()
                .contactId(contact.getId()).direction(CrmMessageDirection.IN).status(CrmMessageStatus.RECEIVED).channel("ZALO")
                .fromAddress(SENDER).subject("Tin nhắn Zalo").textBody(text.length() > TEXT_MAX ? text.substring(0, TEXT_MAX) : text)
                .providerId(msgId).sentAt(at).build());
        contactRepository.touchReply(contact.getId(), at, now);
        inboxService.onCustomerReply(contact, saved);
        // Tin Zalo cũng là khách trả lời: dừng mọi chuỗi đang mở (ưu tiên account nếu có).
        sequenceService.onCustomerReply(contact.getId(), false, at);
        scoreService.recompute(contact.getId());
        // Chỉ ghi dấu vết tối thiểu: không lưu nội dung tin hay id người dùng.
        eventRepository.save(CrmEvent.builder().svixId(eventKey).type("zalo.user_send_text").messageId(saved.getId())
                .contactId(contact.getId()).payload("{\"type\":\"zalo.user_send_text\"}").occurredAt(at).build());
        return Outcome.APPLIED;
    }

    private CrmContact createStranger(String zaloUserId) {
        CrmContact created = contactService.upsert(new UpsertCommand("zalo-" + zaloUserId + "@zalo.invalid", null, "Người dùng Zalo",
                null, null, null, CrmSource.INBOUND, null, null, "Tự nhắn Zalo OA, chưa xác minh, chưa đồng ý nhận bản tin")).contact();
        created.setZaloUserId(zaloUserId);
        created.getTags().add(UNVERIFIED_TAG);
        return contactRepository.save(created);
    }

    /** Giờ sự kiện theo {@code timestamp} của Zalo (mili giây); không đọc được thì dùng giờ nhận. */
    private static LocalDateTime occurredAt(JsonNode event) {
        try {
            long ms = Long.parseLong(event.path("timestamp").asText(""));
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault());
        } catch (NumberFormatException e) {
            return LocalDateTime.now();
        }
    }
}
