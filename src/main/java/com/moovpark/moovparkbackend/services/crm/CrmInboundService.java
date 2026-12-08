package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway.ReceivedMail;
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
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nhận thư khách trả lời (webhook {@code email.received} của Resend) và đặt vào đúng hồ sơ khách.
 *
 * <p>Địa chỉ nhận là {@code reply.moovpark.com}, MX của subdomain này trỏ Resend — MX của {@code moovpark.com} KHÔNG đổi
 * nên 5 hộp thư Mắt Bão không bị ảnh hưởng. Thư tới địa chỉ KHÔNG thuộc subdomain này bị bỏ qua (Resend dùng chung với mail
 * tự động của app).</p>
 *
 * <p>Ghép thư về khách, theo thứ tự tin cậy giảm dần:</p>
 * <ol>
 *   <li>token trong địa chỉ nhận {@code r+<token>@reply...} — thư chiến dịch và thư 1-1 kiểu cũ;</li>
 *   <li>header {@code In-Reply-To}, rồi {@code References}, khớp {@code Message-ID} thư ta gửi — đường chính của thư 1-1 mới,
 *       vì Reply-To của chúng là alias giống người thật ({@code lan.nguyen@reply...}), không chứa token;</li>
 *   <li>địa chỉ người gửi khớp một khách đã có;</li>
 *   <li>không khớp gì: tạo khách mới nguồn {@code INBOUND}, gắn tag chưa xác minh và chưa đồng ý nhận bản tin — thư của
 *       người thật không được mất, nhưng cũng không được tự động thành người nhận chiến dịch.</li>
 * </ol>
 *
 * <p>Nội dung thư là dữ liệu không tin cậy: HTML luôn qua {@link InboundHtmlSanitizer} trước khi lưu. Cột
 * {@code from_address} chỉ ghi nhãn ("inbound"), không ghi email — email người gửi chỉ nằm trong cột đã mã hoá của khách.</p>
 */
@Slf4j
@Service
public class CrmInboundService {

    /** Thẻ gắn cho khách mà ta chưa từng liên hệ nhưng tự viết thư tới. Marketing xem lại rồi gỡ nếu là khách thật. */
    public static final String UNVERIFIED_TAG = "thu-den-chua-xac-minh";

    private static final Pattern ANGLE_ADDRESS = Pattern.compile("<([^<>]+)>");
    private static final Pattern EMAIL_ID = Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final Pattern REPLY_LOCAL = Pattern.compile("^r\\+([0-9a-f]{32})$");
    private static final int REFERENCES_SCAN_MAX = 20;
    private static final int SUBJECT_MAX = 255;
    private static final int TEXT_MAX = 20_000;

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmEventRepository eventRepository;
    private final CrmScoreService scoreService;
    private final InboundHtmlSanitizer sanitizer;
    private final CrmInboxService inboxService;
    private final CrmSequenceService sequenceService;
    private final String replyDomain;

    public CrmInboundService(CrmContactService contactService, CrmContactRepository contactRepository,
                             CrmMessageRepository messageRepository, CrmEventRepository eventRepository,
                             CrmScoreService scoreService, InboundHtmlSanitizer sanitizer, CrmInboxService inboxService,
                             CrmSequenceService sequenceService,
                             @Value("${app.crm.mail.reply-domain}") String replyDomain) {
        this.contactService = contactService;
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.eventRepository = eventRepository;
        this.scoreService = scoreService;
        this.sanitizer = sanitizer;
        this.inboxService = inboxService;
        this.sequenceService = sequenceService;
        this.replyDomain = replyDomain.toLowerCase(Locale.ROOT);
    }

    /** Thông tin lấy từ webhook (chưa có nội dung thư). */
    public record Candidate(String emailId, String fromAddress, String fromName, String subject, String messageId,
                            String replyToken, List<String> attachmentNames) {}

    public enum Outcome { APPLIED, IGNORED, DUPLICATE }

    /**
     * @return thông tin thư nếu nó gửi tới subdomain nhận của CRM; null nếu không phải thư của CRM (bỏ qua)
     */
    public Candidate candidate(JsonNode data) {
        String emailId = data.path("email_id").asText(null);
        // Id Resend luôn là UUID. Bắt đúng dạng ngay từ đầu: id này được ghép vào URL API và vào JSON lưu vết.
        if (emailId == null || !EMAIL_ID.matcher(emailId).matches()) return null;

        String token = null;
        boolean forCrm = false;
        for (JsonNode to : data.path("to")) {
            String address = addressOf(to.asText(""));
            int at = address.lastIndexOf('@');
            if (at <= 0 || !address.substring(at + 1).equals(replyDomain)) continue;
            forCrm = true;
            Matcher m = REPLY_LOCAL.matcher(address.substring(0, at));
            if (m.matches()) token = m.group(1);
        }
        if (!forCrm) return null;

        String from = data.path("from").asText("");
        List<String> attachments = new ArrayList<>();
        data.path("attachments").forEach(a -> attachments.add(a.path("filename").asText("(unnamed)")));
        return new Candidate(emailId, addressOf(from), displayNameOf(from), data.path("subject").asText(""),
                data.path("message_id").asText(null), token, attachments);
    }

    /** Ghi thư vào hồ sơ khách. {@code mail} là nội dung đã lấy từ nhà cung cấp. */
    @Transactional
    public Outcome record(String svixId, Candidate c, ReceivedMail mail, LocalDateTime occurredAt) {
        if (eventRepository.existsBySvixId(svixId) || messageRepository.findByProviderId(c.emailId()).isPresent()) {
            return Outcome.DUPLICATE;
        }
        // Tra thư gốc đúng một lần: dùng cho cả việc ghép khách lẫn đánh dấu "đã trả lời".
        Optional<CrmMessage> original = originalOf(c, mail);
        CrmContact contact = resolveContact(c, original);
        if (contact == null) {
            log.warn("[CRM-INBOUND] bỏ qua thư {}: không có người gửi hợp lệ và không khớp khách nào", c.emailId());
            return Outcome.IGNORED;
        }

        boolean auto = isAutomatic(mail);
        String html = sanitizer.sanitize(mail.html());
        String text = firstNonBlank(mail.text(), EmailLayout.toPlainText(html));
        if (!c.attachmentNames().isEmpty()) {
            text = text + "\n[Attachments not shown: " + String.join(", ", c.attachmentNames()) + "]";
        }
        LocalDateTime now = LocalDateTime.now();

        CrmMessage saved = messageRepository.save(CrmMessage.builder()
                .contactId(contact.getId())
                .direction(CrmMessageDirection.IN)
                .status(CrmMessageStatus.RECEIVED)
                .fromAddress(auto ? CrmScoreService.AUTO_REPLY_SENDER : CrmScoreService.INBOUND_SENDER)
                .subject(cut(c.subject().isBlank() ? "(không có tiêu đề)" : c.subject(), SUBJECT_MAX))
                .html(html)
                .textBody(cut(text, TEXT_MAX))
                .providerId(c.emailId())
                .messageId(firstNonBlank(mail.messageId(), c.messageId()))
                .inReplyTo(header(mail, "in-reply-to"))
                .sentAt(now)
                // Thư tự động (vắng mặt, danh sách thư) không cần ai xử lý: vào hộp thư đã đọc và đã xong.
                .readAt(auto ? now : null)
                .doneAt(auto ? now : null)
                .build());

        // Ghi "đã trả lời" vào thư gốc để báo cáo chiến dịch đếm được số người trả lời. Thư tự động (vắng mặt) không phải trả lời.
        // Người đã trả lời chắc chắn đã mở thư (pixel mở có thể bị chặn), nên ghi luôn "đã mở" nếu chưa có.
        if (!auto) {
            original.ifPresent(o -> {
                messageRepository.markReplied(o.getId(), now);
                messageRepository.markOpened(o.getId(), now);
            });
        }
        // UPDATE có mục tiêu: lưu cả entity sẽ ghi đè giai đoạn/người phụ trách mà sales vừa đổi.
        // Thư tự động KHÔNG làm mới "lần liên hệ cuối": máy trả lời vắng mặt không phải khách đang quan tâm.
        if (!auto) {
            contactRepository.touchReply(contact.getId(), now, now);
            inboxService.onCustomerReply(contact, saved);
        }
        // Chuỗi: thư thật dừng, thư tự động vắng mặt tạm dừng 5 ngày làm việc (Phase 7a).
        sequenceService.onCustomerReply(contact.getId(), auto, now);
        scoreService.recompute(contact.getId());

        // Chỉ lưu dấu vết tối thiểu: payload gốc chứa địa chỉ email người gửi/nhận (dữ liệu cá nhân).
        eventRepository.save(CrmEvent.builder()
                .svixId(svixId).type("email.received").messageId(saved.getId()).contactId(contact.getId())
                .payload("{\"type\":\"email.received\",\"email_id\":\"" + c.emailId() + "\"}")
                .occurredAt(occurredAt).build());
        return Outcome.APPLIED;
    }

    // ───────────────────────── ghép khách ─────────────────────────

    /**
     * Thư gửi đi mà thư đến này trả lời. Thứ tự tin cậy: token trong địa chỉ ({@code r+<token>}, thư kiểu cũ và chiến dịch),
     * rồi In-Reply-To, rồi từng Message-ID trong References từ mới tới cũ.
     *
     * <p>WHY có References: thư 1-1 giờ dùng địa chỉ trả lời giống người thật (không có token), nên việc ghép dựa vào header.
     * Khi khách trả lời một thư giữa chuỗi, hoặc client của họ chỉ giữ References, In-Reply-To có thể trống.</p>
     */
    private Optional<CrmMessage> originalOf(Candidate c, ReceivedMail mail) {
        if (c.replyToken() != null) {
            Optional<CrmMessage> byToken = messageRepository.findByReplyToken(c.replyToken());
            if (byToken.isPresent()) return byToken;
        }
        String inReplyTo = header(mail, "in-reply-to");
        if (inReplyTo != null) {
            Optional<CrmMessage> byHeader = messageRepository.findFirstByMessageIdAndDirection(inReplyTo.trim(), CrmMessageDirection.OUT);
            if (byHeader.isPresent()) return byHeader;
        }
        return originalByReferences(header(mail, "references"), c.fromAddress());
    }

    /**
     * Một truy vấn cho tối đa {@value #REFERENCES_SCAN_MAX} Message-ID cuối của References; lấy id gần thư này nhất trong số
     * khớp.
     *
     * <p>WHY bắt buộc địa chỉ người gửi trùng khách của thư gốc: References là header người gửi tự điền, không xác thực.
     * Không có kiểm tra này, ai biết một Message-ID của ta (nằm trong mọi thư ta đã gửi họ) có thể gắn thư giả vào hồ sơ
     * khách khác, đánh dấu "đã trả lời", dừng chuỗi và cộng điểm. Cái giá: khách trả lời từ hộp thư khác với hộp ta gửi
     * thì không ghép được bằng References và rơi xuống bước ghép theo email người gửi.</p>
     */
    private Optional<CrmMessage> originalByReferences(String references, String senderAddress) {
        if (references == null) return Optional.empty();
        List<String> ids = new ArrayList<>(List.of(references.trim().split("\\s+")));
        ids.removeIf(String::isBlank);
        if (ids.isEmpty()) return Optional.empty();
        List<String> tail = ids.subList(Math.max(0, ids.size() - REFERENCES_SCAN_MAX), ids.size());
        List<CrmMessage> found = messageRepository.findByMessageIdInAndDirection(tail, CrmMessageDirection.OUT);
        if (found.isEmpty()) return Optional.empty();

        Integer senderContactId;
        try {
            senderContactId = contactRepository.findByEmail(CrmContactService.normalizeEmail(senderAddress))
                    .map(CrmContact::getId).orElse(null);
        } catch (BusinessException invalidAddress) {
            return Optional.empty();
        }
        if (senderContactId == null) return Optional.empty();
        for (int i = tail.size() - 1; i >= 0; i--) {
            for (CrmMessage m : found) {
                if (tail.get(i).equals(m.getMessageId()) && senderContactId.equals(m.getContactId())) return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    private CrmContact resolveContact(Candidate c, Optional<CrmMessage> original) {
        if (original.isPresent()) return contactRepository.findById(original.get().getContactId()).orElse(null);
        // Kiểm tra địa chỉ TRƯỚC khi gọi upsert, không bắt lỗi của nó: upsert chạy trong cùng transaction, một ngoại lệ đi
        // qua nó đánh dấu transaction là rollback-only dù ta có catch — rồi commit vỡ với UnexpectedRollbackException.
        String sender;
        try {
            sender = CrmContactService.normalizeEmail(c.fromAddress());
        } catch (BusinessException invalidAddress) {
            return null;
        }
        Optional<CrmContact> known = contactRepository.findByEmail(sender);
        // Thư từ địa chỉ đã xoá theo GDPR: bỏ, không lưu lại nội dung và không tạo lại khách.
        if (known.isPresent() && known.get().getErasedAt() != null) return null;
        if (known.isPresent()) return known.get();

        CrmContact created = contactService.upsert(new UpsertCommand(sender, null, c.fromName(), null, null, null,
                CrmSource.INBOUND, null, null,
                "Tự viết thư tới Moov — chưa xác minh, chưa đồng ý nhận bản tin")).contact();
        // Đồng ý đã được upsert đặt NOT_GIVEN (nguồn INBOUND); chỉ thêm thẻ "chưa xác minh" để marketing xem lại.
        created.getTags().add(UNVERIFIED_TAG);
        return contactRepository.save(created);
    }

    /** Thư tự động (vắng mặt, bounce, danh sách thư): theo RFC 3834 và các header phổ biến. */
    private boolean isAutomatic(ReceivedMail mail) {
        String autoSubmitted = header(mail, "auto-submitted");
        if (autoSubmitted != null && !autoSubmitted.trim().equalsIgnoreCase("no")) return true;
        String precedence = header(mail, "precedence");
        if (precedence != null && List.of("bulk", "junk", "auto_reply", "list").contains(precedence.trim().toLowerCase(Locale.ROOT))) {
            return true;
        }
        return header(mail, "x-autoreply") != null || header(mail, "x-autorespond") != null;
    }

    // ───────────────────────── tiện ích ─────────────────────────

    private static String header(ReceivedMail mail, String lowerName) {
        if (mail.headers() == null) return null;
        String v = mail.headers().get(lowerName);
        return v == null || v.isBlank() ? null : v;
    }

    /** {@code "Chị Lan <lan@x.vn>"} → {@code lan@x.vn}; địa chỉ trần thì giữ nguyên. Luôn chữ thường. */
    static String addressOf(String raw) {
        Matcher m = ANGLE_ADDRESS.matcher(raw);
        return (m.find() ? m.group(1) : raw).trim().toLowerCase(Locale.ROOT);
    }

    static String displayNameOf(String raw) {
        int lt = raw.indexOf('<');
        if (lt <= 0) return null;
        String name = raw.substring(0, lt).trim().replaceAll("^\"|\"$", "").trim();
        return name.isEmpty() ? null : name;
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : (b == null ? "" : b);
    }

    private static String cut(String s, int max) {
        String v = s == null ? "" : s.trim();
        return v.length() <= max ? v : v.substring(0, max);
    }
}
