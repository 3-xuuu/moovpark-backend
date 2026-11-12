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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

/**
 * Ghi tin WhatsApp Cloud API đến vào hồ sơ khách và Hộp thư.
 *
 * <p>Khớp khách theo {@code whatsapp_user_id}. Người lạ: tạo khách mới (email giả {@code whatsapp-<id>@whatsapp.invalid} vì cột
 * email bắt buộc; không thể nhận thư và không đủ điều kiện vào chiến dịch), gắn thẻ "chưa xác minh" và đi qua chia vùng như
 * mọi khách mới. Sales gắn số WhatsApp vào khách đã có bằng API liên kết.</p>
 *
 * <p>Chỉ xử lý tin chữ (và câu trả lời nút). Ảnh/tệp/vị trí bị bỏ qua cho tới khi có kho tệp của CRM. Sự kiện trạng thái
 * {@code sent/delivered/read/failed} cập nhật đúng tin đã gửi, không tạo dòng mới.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmWhatsAppInboundService {

    public static final String UNVERIFIED_TAG = "whatsapp-chua-xac-minh";
    public static final String SENDER = "whatsapp-inbound";
    private static final int TEXT_MAX = 20_000;

    public enum Outcome { APPLIED, IGNORED, DUPLICATE }

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmEventRepository eventRepository;
    private final CrmInboxService inboxService;
    private final CrmScoreService scoreService;
    private final CrmSequenceService sequenceService;

    @Value("${app.crm.whatsapp.phone-number-id:}")
    private String configuredPhoneNumberId;

    /** Một lần gọi webhook có thể chứa nhiều entry/change/message. Trả APPLIED nếu ít nhất một tin được ghi. */
    @Transactional
    public Outcome handle(JsonNode payload) {
        boolean applied = false;
        boolean duplicate = false;
        for (JsonNode entry : payload.path("entry")) {
            for (JsonNode change : entry.path("changes")) {
                JsonNode value = change.path("value");
                if (!samePhoneNumber(value)) continue;
                for (JsonNode message : value.path("messages")) {
                    Outcome one = handleMessage(value, message);
                    applied |= one == Outcome.APPLIED;
                    duplicate |= one == Outcome.DUPLICATE;
                }
                for (JsonNode status : value.path("statuses")) {
                    handleStatus(status);
                }
            }
        }
        return applied ? Outcome.APPLIED : duplicate ? Outcome.DUPLICATE : Outcome.IGNORED;
    }

    private boolean samePhoneNumber(JsonNode value) {
        String id = value.path("metadata").path("phone_number_id").asText("").trim();
        return configuredPhoneNumberId == null || configuredPhoneNumberId.isBlank() || id.equals(configuredPhoneNumberId);
    }

    private Outcome handleMessage(JsonNode value, JsonNode message) {
        String waUserId = message.path("from").asText("").trim();
        String msgId = message.path("id").asText("").trim();
        String text = textOf(message);
        if (waUserId.isEmpty() || msgId.isEmpty() || text.isBlank() || waUserId.length() > 40) {
            return Outcome.IGNORED;
        }
        String eventKey = "whatsapp:" + msgId;
        if (eventRepository.existsBySvixId(eventKey)) {
            return Outcome.DUPLICATE;
        }
        String name = contactName(value, waUserId);
        CrmContact contact = contactRepository.findByWhatsAppUserId(waUserId).orElseGet(() -> createStranger(waUserId, name));
        // Xoá GDPR luôn xoá whatsapp_user_id nên khách đã xoá không khớp được ở trên. Người đã xoá mà nhắn lại sẽ thành khách MỚI.
        if (contact.getErasedAt() != null) {
            return Outcome.IGNORED;
        }
        LocalDateTime at = occurredAt(message);
        LocalDateTime now = LocalDateTime.now();

        CrmMessage saved = messageRepository.save(CrmMessage.builder()
                .contactId(contact.getId()).direction(CrmMessageDirection.IN).status(CrmMessageStatus.RECEIVED).channel("WHATSAPP")
                .fromAddress(SENDER).subject("Tin nhắn WhatsApp").textBody(text.length() > TEXT_MAX ? text.substring(0, TEXT_MAX) : text)
                .providerId(msgId).sentAt(at).build());
        contactRepository.touchReply(contact.getId(), at, now);
        inboxService.onCustomerReply(contact, saved);
        sequenceService.onCustomerReply(contact.getId(), false, at);
        scoreService.recompute(contact.getId());
        eventRepository.save(CrmEvent.builder().svixId(eventKey).type("whatsapp.message").messageId(saved.getId())
                .contactId(contact.getId()).payload("{\"type\":\"whatsapp.message\"}").occurredAt(at).build());
        return Outcome.APPLIED;
    }

    /** Tin chữ thường; nút trả lời nhanh cũng lấy phần chữ để sales đọc được. */
    private static String textOf(JsonNode message) {
        String type = message.path("type").asText("");
        return switch (type) {
            case "text" -> message.path("text").path("body").asText("");
            case "button" -> message.path("button").path("text").asText("");
            case "interactive" -> message.path("interactive").path("button_reply").path("title").asText("");
            default -> "";
        };
    }

    private static String contactName(JsonNode value, String waUserId) {
        for (JsonNode c : value.path("contacts")) {
            if (waUserId.equals(c.path("wa_id").asText(""))) {
                String name = c.path("profile").path("name").asText("").trim();
                if (!name.isEmpty()) return name;
            }
        }
        return "Người dùng WhatsApp";
    }

    /**
     * Cập nhật trạng thái gửi của tin đã xếp hàng. {@code read} gộp về DELIVERED vì CRM chưa có cột riêng cho đã đọc; trạng
     * thái thấp hơn không kéo lùi trạng thái cao hơn. Tin lạ (không phải do CRM gửi) bị bỏ qua.
     */
    private void handleStatus(JsonNode status) {
        String providerId = status.path("id").asText("").trim();
        String state = status.path("status").asText("").trim().toLowerCase(Locale.ROOT);
        if (providerId.isEmpty() || state.isEmpty()) return;
        messageRepository.findByProviderId(providerId).ifPresent(m -> {
            if (m.getDirection() != CrmMessageDirection.OUT) return;
            switch (state) {
                case "delivered", "read" -> {
                    if (m.getStatus() == CrmMessageStatus.SENT || m.getStatus() == CrmMessageStatus.QUEUED) {
                        m.setStatus(CrmMessageStatus.DELIVERED);
                        messageRepository.save(m);
                    }
                }
                case "failed" -> {
                    if (m.getStatus() == CrmMessageStatus.QUEUED || m.getStatus() == CrmMessageStatus.SENT) {
                        m.setStatus(CrmMessageStatus.FAILED);
                        String reason = status.path("errors").path(0).path("title").asText("");
                        if (!reason.isBlank()) m.setLastError(reason.length() > 200 ? reason.substring(0, 200) : reason);
                        messageRepository.save(m);
                    }
                }
                default -> { }
            }
        });
    }

    private CrmContact createStranger(String waUserId, String name) {
        CrmContact created = contactService.upsert(new UpsertCommand("whatsapp-" + waUserId + "@whatsapp.invalid", null, name,
                null, null, null, CrmSource.INBOUND, null, null, "Tự nhắn WhatsApp, chưa xác minh, chưa đồng ý nhận bản tin")).contact();
        created.setWhatsAppUserId(waUserId);
        created.setEmailKind(com.moovpark.moovparkbackend.models.enums.CrmEmailKind.PLACEHOLDER);
        created.getTags().add(UNVERIFIED_TAG);
        return contactRepository.save(created);
    }

    /** Giờ sự kiện theo {@code timestamp} của Meta (giây); không đọc được thì dùng giờ nhận. */
    private static LocalDateTime occurredAt(JsonNode message) {
        try {
            long seconds = Long.parseLong(message.path("timestamp").asText(""));
            return LocalDateTime.ofInstant(Instant.ofEpochSecond(seconds), ZoneId.systemDefault());
        } catch (NumberFormatException e) {
            return LocalDateTime.now();
        }
    }
}
