package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmEvent;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmMessageClick;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageClickRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.utils.SqlConstraints;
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
 *       thư đó, nên sự kiện nào không khớp một {@code crm_messages.provider_id} thì BỎ QUA và không lưu.
 *       Sự kiện khớp cũng chỉ lưu bản rút gọn (loại, id thư, chi tiết bounce): payload gốc chứa địa chỉ email người
 *       nhận, là dữ liệu cá nhân không có lý do giữ ở dạng rõ.</li>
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

    private static final String UNSUBSCRIBE_PATH = "/api/public/crm/unsubscribe";
    private static final int URL_MAX = 500;
    private static final String UQ_EVENTS_SVIX_ID = "uq_crm_events_svix_id";
    private static final String UQ_MESSAGES_PROVIDER_ID = "uq_crm_messages_provider_id";
    private static final String UQ_CONTACTS_EMAIL_HASH = "uq_crm_contacts_email_hash";

    private final CrmMessageRepository messageRepository;
    private final CrmContactRepository contactRepository;
    private final CrmEventRepository eventRepository;
    private final CrmMessageClickRepository clickRepository;
    private final CrmScoreService scoreService;
    private final CrmInboundService inboundService;
    private final MailGateway mailGateway;
    private final CrmSequenceService sequenceService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate tx;

    public CrmWebhookService(CrmMessageRepository messageRepository, CrmContactRepository contactRepository,
                             CrmEventRepository eventRepository, CrmMessageClickRepository clickRepository,
                             CrmScoreService scoreService,
                             CrmInboundService inboundService, MailGateway mailGateway,
                             CrmSequenceService sequenceService,
                             ObjectMapper objectMapper, PlatformTransactionManager transactionManager) {
        this.messageRepository = messageRepository;
        this.contactRepository = contactRepository;
        this.eventRepository = eventRepository;
        this.clickRepository = clickRepository;
        this.scoreService = scoreService;
        this.inboundService = inboundService;
        this.mailGateway = mailGateway;
        this.sequenceService = sequenceService;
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
        if ("email.received".equals(root.path("type").asText(""))) {
            return handleReceived(svixId, root);
        }
        try {
            return tx.execute(status -> apply(svixId, root));
        } catch (DataIntegrityViolationException ex) {
            // Hai lần giao đồng thời cùng svix-id: lần thua đụng UNIQUE. Lần thắng đã xử lý xong.
            if (isDuplicateDelivery(ex)) return Outcome.DUPLICATE;
            throw ex; // lỗi DB khác: trả 5xx để Resend gửi lại, đừng nuốt thành "trùng"
        }
    }

    /**
     * WHY phân biệt theo tên constraint: trước đây mọi lỗi toàn vẹn dữ liệu đều bị coi là "gửi trùng" và trả 200. Một
     * lỗi khác (FK, NOT NULL, hay hai thư trả lời cùng lúc của một người lạ) làm sự kiện bị Resend coi là đã nhận và
     * mất vĩnh viễn mà không ai biết.
     */
    private static boolean isDuplicateDelivery(DataIntegrityViolationException ex) {
        String constraint = SqlConstraints.constraintName(ex);
        return SqlConstraints.isUniqueViolation(ex)
                && (UQ_EVENTS_SVIX_ID.equals(constraint) || UQ_MESSAGES_PROVIDER_ID.equals(constraint));
    }

    /**
     * Thư khách gửi tới. Webhook chỉ báo metadata nên phải gọi API lấy nội dung — việc gọi mạng làm TRƯỚC khi mở
     * transaction. Lấy lỗi tạm thì ném lỗi ra để trả 5xx: Resend sẽ gửi lại webhook (cùng svix-id nên không bị xử lý hai lần).
     */
    private Outcome handleReceived(String svixId, JsonNode root) {
        if (eventRepository.existsBySvixId(svixId)) return Outcome.DUPLICATE;
        CrmInboundService.Candidate candidate = inboundService.candidate(root.path("data"));
        if (candidate == null) return Outcome.IGNORED; // gửi tới địa chỉ khác của tài khoản Resend, không phải thư của CRM

        MailGateway.ReceivedMail mail = mailGateway.fetchReceived(candidate.emailId());
        LocalDateTime occurredAt = parseTime(root.path("created_at").asText(null));
        try {
            return toOutcome(inboundService.record(svixId, candidate, mail, occurredAt));
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateDelivery(ex)) return Outcome.DUPLICATE;
            if (SqlConstraints.isUniqueViolation(ex) && UQ_CONTACTS_EMAIL_HASH.equals(SqlConstraints.constraintName(ex))) {
                // Hai thư của CÙNG một người lạ đến cùng lúc: cả hai thấy "chưa có khách" rồi cùng tạo, lần thua đụng
                // UNIQUE(email_hash). Khách giờ đã có (lần thắng đã commit), nên ghi lại một lần là ghép được vào đó.
                // Không retry vô hạn: lần hai vẫn lỗi thì để 5xx cho Resend gửi lại sau.
                try {
                    return toOutcome(inboundService.record(svixId, candidate, mail, occurredAt));
                } catch (DataIntegrityViolationException again) {
                    if (isDuplicateDelivery(again)) return Outcome.DUPLICATE;
                    throw again;
                }
            }
            throw ex;
        }
    }

    private static Outcome toOutcome(CrmInboundService.Outcome result) {
        return switch (result) {
            case APPLIED -> Outcome.APPLIED;
            case IGNORED -> Outcome.IGNORED;
            case DUPLICATE -> Outcome.DUPLICATE;
        };
    }

    private Outcome apply(String svixId, JsonNode root) {
        if (eventRepository.existsBySvixId(svixId)) return Outcome.DUPLICATE;

        String type = root.path("type").asText("");
        JsonNode data = root.path("data");
        String emailId = data.path("email_id").asText(null);
        if (emailId == null) return Outcome.IGNORED;

        CrmMessage message = messageRepository.findByProviderId(emailId).orElse(null);
        if (message == null) return Outcome.IGNORED; // thư của app, không phải của CRM

        LocalDateTime occurredAt = parseTime(root.path("created_at").asText(null));
        Integer messageId = message.getId();
        Integer contactId = message.getContactId();
        // Message-ID do máy chủ gửi cấp, chỉ biết sau khi gửi. Lưu lại để ghép In-Reply-To khi khách trả lời.
        String messageIdHeader = data.path("message_id").asText(null);
        if (message.getMessageId() == null && messageIdHeader != null && !messageIdHeader.isBlank()) {
            messageRepository.adoptMessageId(messageId, messageIdHeader);
        }

        // WHY UPDATE có mục tiêu thay vì sửa entity rồi save: outbox và sales có thể đang ghi cùng thư/khách; lưu cả
        // entity sẽ ghi đè kết quả của họ bằng bản đọc cũ. Mỗi nhánh chỉ đổi đúng cột của sự kiện này.
        switch (type) {
            case "email.delivered" -> messageRepository.markDelivered(messageId, occurredAt);
            case "email.delivery_delayed" -> messageRepository.markDelayed(messageId, occurredAt);
            case "email.bounced" -> {
                // Loại bounce được lưu lại: cầu dao chỉ đếm bounce vĩnh viễn, hộp thư đầy tạm thời không làm hỏng uy tín.
                JsonNode bounce = data.path("bounce");
                String bounceType = normalizeBounceType(bounce.path("type").asText(""));
                String subType = limit(bounce.path("subType").asText(null), SUBTYPE_MAX);
                // Lý do chi tiết để báo cáo chiến dịch nói được "vì sao chưa nhận" (hộp thư không tồn tại, đầy, bị chặn...).
                String detail = bounceDetail(bounce);
                String reason = CrmDeliveryReasonClassifier.forBounce(bounceType, subType, detail);
                messageRepository.markBounced(messageId, bounceType, subType, reason, detail, occurredAt);
                // Chỉ bounce vĩnh viễn (hộp thư không tồn tại) mới chặn khách; hộp thư đầy tạm thời thì không.
                if (BOUNCE_PERMANENT.equals(bounceType)) {
                    contactRepository.markBounced(contactId, occurredAt);
                    sequenceService.stopOpenForContact(contactId, CrmSequenceCloseReason.BOUNCED, occurredAt);
                }
            }
            case "email.suppressed" -> {
                // Resend từ chối gửi vì địa chỉ nằm trong danh sách chặn của chính họ (thư chưa tới nhà cung cấp hộp
                // thư nên không tính vào tỷ lệ bounce vĩnh viễn, nhưng khách vẫn bị chặn).
                messageRepository.markBounced(messageId, "Suppressed", null, CrmDeliveryReasonClassifier.SUPPRESSED,
                        "Địa chỉ nằm trong danh sách chặn của nhà cung cấp gửi thư", occurredAt);
                contactRepository.markBounced(contactId, occurredAt);
                sequenceService.stopOpenForContact(contactId, CrmSequenceCloseReason.BOUNCED, occurredAt);
            }
            case "email.complained" -> {
                messageRepository.markComplained(messageId, occurredAt);
                contactRepository.markComplained(contactId, occurredAt);
                sequenceService.stopOpenForContact(contactId, CrmSequenceCloseReason.COMPLAINED, occurredAt);
            }
            case "email.failed" -> {
                // Trước đây thư lỗi mất luôn lý do. Resend báo lý do ở data.failed.reason (ví dụ reached_daily_quota).
                String failedReason = data.path("failed").path("reason").asText(null);
                messageRepository.markFailed(messageId, occurredAt, CrmDeliveryReasonClassifier.forFailed(failedReason),
                        limit(redactEmails(failedReason), DETAIL_MAX));
            }
            case "email.opened" -> messageRepository.markOpened(messageId, occurredAt);
            case "email.clicked" -> recordClick(messageId, data.path("click").path("link").asText(null), occurredAt);
            default -> {
                // sent, scheduled, delivery_delayed...: không đổi gì, vẫn ghi lại bên dưới để có vết.
            }
        }
        // Chỉ mở/bấm làm đổi điểm; tính lại từ dữ liệu nên webhook lặp hay sai thứ tự cũng không làm lệch.
        if (type.equals("email.opened") || type.equals("email.clicked")) {
            scoreService.recompute(contactId);
        }

        eventRepository.save(CrmEvent.builder()
                .svixId(svixId).type(type).messageId(messageId).contactId(contactId)
                .payload(redact(type, emailId, data)).occurredAt(occurredAt).build());
        return Outcome.APPLIED;
    }

    private static final String BOUNCE_PERMANENT = "Permanent";
    private static final int SUBTYPE_MAX = 40;
    private static final int DETAIL_MAX = 500;
    /** Địa chỉ email trong chữ của nhà cung cấp hộp thư (họ hay nhắc lại địa chỉ bị từ chối). */
    private static final java.util.regex.Pattern EMAIL_IN_TEXT = java.util.regex.Pattern.compile("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+");

    /**
     * Chữ chẩn đoán của bounce: câu {@code message} cộng các đoạn {@code diagnosticCode} (Resend có thể trả mảng chuỗi SMTP).
     * Che địa chỉ email: chữ này hiện cho người vận hành và không được làm lộ email đã mã hoá ở nơi khác.
     */
    static String bounceDetail(JsonNode bounce) {
        StringBuilder sb = new StringBuilder();
        String message = bounce.path("message").asText(null);
        if (message != null && !message.isBlank()) sb.append(message.trim());
        JsonNode diagnostic = bounce.path("diagnosticCode");
        if (diagnostic.isArray()) {
            for (JsonNode part : diagnostic) {
                String text = part.asText("").trim();
                if (!text.isEmpty()) sb.append(sb.length() > 0 ? " | " : "").append(text);
            }
        } else if (diagnostic.isTextual() && !diagnostic.asText().isBlank()) {
            sb.append(sb.length() > 0 ? " | " : "").append(diagnostic.asText().trim());
        }
        return sb.length() == 0 ? null : limit(redactEmails(sb.toString()), DETAIL_MAX);
    }

    static String redactEmails(String text) {
        return text == null ? null : EMAIL_IN_TEXT.matcher(text).replaceAll("***@***");
    }

    private static String limit(String text, int max) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String normalizeBounceType(String raw) {
        if ("permanent".equalsIgnoreCase(raw)) return BOUNCE_PERMANENT;
        if ("transient".equalsIgnoreCase(raw)) return "Transient";
        return "Undetermined";
    }

    /**
     * Ghi một lượt bấm link. WHY bỏ query string và fragment: token, email người nhận hay mã theo dõi nằm ở đó; chỉ
     * giữ phần đủ để biết khách bấm link nào.
     *
     * <p>Lượt bấm link huỷ đăng ký được ghi nhưng KHÔNG đặt {@code clicked_at}: không phải dấu hiệu quan tâm, nên
     * không được cộng điểm; và nhiều phần mềm quét thư cũng tự bấm mọi link.</p>
     *
     * <p>Bấm link thường (không phải link huỷ) cũng suy ra "đã mở": người bấm chắc chắn đã mở thư, kể cả khi pixel mở bị
     * chặn hoặc domain gửi tắt Open tracking. Nếu không, báo cáo chiến dịch ra "mở 0, bấm 4". Mốc mở thật (nếu đến muộn
     * hơn) vẫn thắng nhờ {@code markOpened} giữ mốc sớm nhất.</p>
     */
    private void recordClick(Integer messageId, String link, LocalDateTime occurredAt) {
        String url = stripQueryAndFragment(link);
        boolean unsubscribe = url != null && url.contains(UNSUBSCRIBE_PATH);
        if (url != null) {
            clickRepository.save(CrmMessageClick.builder()
                    .messageId(messageId).url(url).unsubscribe(unsubscribe).clickedAt(occurredAt).build());
        }
        if (!unsubscribe) {
            messageRepository.markClicked(messageId, occurredAt);
            messageRepository.markOpened(messageId, occurredAt);
        }
    }

    static String stripQueryAndFragment(String link) {
        if (link == null || link.isBlank()) return null;
        String s = link.trim();
        int cut = s.length();
        for (char marker : new char[]{'?', '#'}) {
            int i = s.indexOf(marker);
            if (i >= 0 && i < cut) cut = i;
        }
        s = s.substring(0, cut);
        return s.length() > URL_MAX ? s.substring(0, URL_MAX) : s;
    }

    /** Bản rút gọn để lưu: không có địa chỉ email. Giữ chi tiết bounce vì cần để tra nguyên nhân. */
    private String redact(String type, String emailId, JsonNode data) {
        ObjectNode node = objectMapper.createObjectNode().put("type", type).put("email_id", emailId);
        if (data.has("bounce")) node.set("bounce", data.get("bounce"));
        return node.toString();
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
