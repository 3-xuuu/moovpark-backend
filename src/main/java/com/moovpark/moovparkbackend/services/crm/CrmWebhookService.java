package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmEvent;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Áp sự kiện webhook Resend (đã xác thực chữ ký) vào thư và khách trong CRM.
 *
 * <p>Ba điểm cần nhớ:</p>
 * <ul>
 *   <li><b>Tài khoản Resend dùng chung</b> với mail tự động của app (mã đăng nhập Talent...). Webhook báo cả những
 *       thư đó, nên sự kiện nào không khớp một {@code crm_messages.provider_id} thì BỎ QUA và không lưu —
 *       payload chứa địa chỉ người nhận, không có lý do giữ.</li>
 *   <li><b>Chống xử lý hai lần:</b> Resend gửi lại cùng {@code svix-id} khi retry. {@code crm_events.svix_id} UNIQUE
 *       là chốt cuối; kiểm tra {@code existsBySvixId} chỉ để bỏ qua sớm.</li>
 *   <li><b>Thứ tự không đảm bảo:</b> {@code delivered} có thể tới sau {@code bounced}. Trạng thái xấu không bao giờ bị
 *       ghi đè bởi trạng thái tốt.</li>
 * </ul>
 */
@Slf4j
@Service
public class CrmWebhookService {

    public enum Outcome { APPLIED, IGNORED, DUPLICATE }

    private final CrmMessageRepository messageRepository;
    private final CrmContactRepository contactRepository;
    private final CrmEventRepository eventRepository;
    private final CrmScoreService scoreService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;

    public CrmWebhookService(CrmMessageRepository messageRepository, CrmContactRepository contactRepository,
                             CrmEventRepository eventRepository, CrmScoreService scoreService,
                             ObjectMapper objectMapper, PlatformTransactionManager transactionManager) {
        this.messageRepository = messageRepository;
        this.contactRepository = contactRepository;
        this.eventRepository = eventRepository;
        this.scoreService = scoreService;
        this.objectMapper = objectMapper;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public Outcome handle(String svixId, String rawBody) {
        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception e) {
            throw new BusinessException("CRM_WEBHOOK_BAD_JSON", "Webhook body không phải JSON hợp lệ");
        }
        try {
            return tx.execute(status -> apply(svixId, rawBody, root));
        } catch (DataIntegrityViolationException duplicate) {
            // Hai lần giao đồng thời cùng svix-id: lần thua đụng UNIQUE. Lần thắng đã xử lý xong.
            return Outcome.DUPLICATE;
        }
    }

    private Outcome apply(String svixId, String rawBody, JsonNode root) {
        if (eventRepository.existsBySvixId(svixId)) return Outcome.DUPLICATE;

        String type = root.path("type").asText("");
        JsonNode data = root.path("data");
        String emailId = data.path("email_id").asText(null);
        if (emailId == null) return Outcome.IGNORED;

        CrmMessage message = messageRepository.findByProviderId(emailId).orElse(null);
        if (message == null) return Outcome.IGNORED; // thư của app, không phải của CRM

        LocalDateTime occurredAt = parseTime(root.path("created_at").asText(null));
        CrmContact contact = contactRepository.findById(message.getContactId()).orElseThrow();

        switch (type) {
            case "email.delivered" -> {
                if (message.getStatus() == CrmMessageStatus.SENT) message.setStatus(CrmMessageStatus.DELIVERED);
            }
            case "email.bounced" -> {
                message.setStatus(CrmMessageStatus.BOUNCED);
                // Chỉ bounce vĩnh viễn (hộp thư không tồn tại) mới chặn khách; hộp thư đầy tạm thời thì không.
                if ("Permanent".equalsIgnoreCase(data.path("bounce").path("type").asText(""))) {
                    contact.setBouncedAt(occurredAt);
                }
            }
            case "email.suppressed" -> {
                // Resend từ chối gửi vì địa chỉ nằm trong danh sách chặn của chính họ.
                message.setStatus(CrmMessageStatus.BOUNCED);
                contact.setBouncedAt(occurredAt);
            }
            case "email.complained" -> {
                message.setStatus(CrmMessageStatus.COMPLAINED);
                contact.setComplainedAt(occurredAt);
            }
            case "email.failed" -> message.setStatus(CrmMessageStatus.FAILED);
            case "email.opened" -> {
                if (message.getOpenedAt() == null) message.setOpenedAt(occurredAt);
            }
            case "email.clicked" -> {
                if (message.getClickedAt() == null) message.setClickedAt(occurredAt);
            }
            default -> {
                // sent, scheduled, delivery_delayed...: không đổi gì, vẫn ghi lại bên dưới để có vết.
            }
        }
        messageRepository.save(message);
        contactRepository.save(contact);
        // Chỉ mở/bấm làm đổi điểm; tính lại từ dữ liệu nên webhook lặp hay sai thứ tự cũng không làm lệch.
        if (type.equals("email.opened") || type.equals("email.clicked")) {
            scoreService.recompute(contact);
        }

        eventRepository.save(CrmEvent.builder()
                .svixId(svixId).type(type).messageId(message.getId()).contactId(contact.getId())
                .payload(rawBody).occurredAt(occurredAt).build());
        return Outcome.APPLIED;
    }

    private LocalDateTime parseTime(String iso) {
        if (iso == null) return LocalDateTime.now();
        try {
            return OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        } catch (RuntimeException e) {
            return LocalDateTime.now();
        }
    }
}
