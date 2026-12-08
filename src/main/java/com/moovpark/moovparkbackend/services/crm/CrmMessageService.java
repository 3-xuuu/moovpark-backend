package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessagePreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessageQueued;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TestSent;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceThreadMode;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.services.crm.CrmTemplateRenderer.Rendered;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Soạn và xếp hàng thư 1-1 từ CRM.
 *
 * <p>{@link #queueOneToOne} chỉ GHI một hàng QUEUED (trong transaction của người dùng, nhanh, không gọi mạng).
 * Việc gọi Resend nằm ở {@link CrmOutboxService}, chạy định kỳ bởi {@code CrmOutboxJob}. Tách hai bước để Resend chậm
 * hay sập không làm treo màn hình của nhân viên, và để thư lỗi được thử lại.</p>
 */
@Service
public class CrmMessageService {

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmTemplateService templateService;
    private final CrmTemplateRenderer renderer;
    private final CrmUserNames userNames;
    private final TransactionTemplate tx;
    private final MailGateway mailGateway;
    private final CrmAuditService auditService;
    private final CrmAuditEventRepository auditRepository;
    private final CrmDeliverabilityGuard guard;
    private final CrmMarkets markets;
    private final CrmViewerZone viewerZone;
    private final CrmInboxService inboxService;
    private final UnsubscribeTokenService unsubscribeTokens;

    private final String oneToOneFrom;
    private final String senderIdentity;
    private final int undoWindowSeconds;
    private final int dailyCap;
    private final int zaloWindowHours;
    private final int whatsAppWindowHours;
    private final String mailProvider;

    /** Số thư thử tối đa mỗi người mỗi ngày: đủ để soát mẫu, không biến nút "Gửi thử" thành đường gửi hàng loạt. */
    static final int TEST_SENDS_PER_DAY = 20;

    public CrmMessageService(CrmContactService contactService, CrmContactRepository contactRepository,
                             CrmMessageRepository messageRepository, CrmTemplateService templateService,
                             CrmTemplateRenderer renderer, CrmUserNames userNames, PlatformTransactionManager transactionManager,
                             MailGateway mailGateway, CrmAuditService auditService, CrmAuditEventRepository auditRepository,
                             CrmDeliverabilityGuard guard, CrmMarkets markets, CrmViewerZone viewerZone,
                             CrmInboxService inboxService,
                             UnsubscribeTokenService unsubscribeTokens,
                             @Value("${app.crm.mail.one-to-one-from}") String oneToOneFrom,
                             @Value("${app.crm.mail.sender-identity:}") String senderIdentity,
                             @Value("${app.crm.mail.provider:log}") String mailProvider,
                             @Value("${app.crm.mail.undo-window-seconds:10}") int undoWindowSeconds,
                             @Value("${app.crm.mail.one-to-one-daily-cap:150}") int dailyCap,
                             @Value("${app.crm.zalo.window-hours:48}") int zaloWindowHours,
                             @Value("${app.crm.whatsapp.window-hours:24}") int whatsAppWindowHours) {
        this.contactService = contactService;
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.templateService = templateService;
        this.renderer = renderer;
        this.userNames = userNames;
        this.tx = new TransactionTemplate(transactionManager);
        this.mailGateway = mailGateway;
        this.auditService = auditService;
        this.auditRepository = auditRepository;
        this.guard = guard;
        this.markets = markets;
        this.viewerZone = viewerZone;
        this.inboxService = inboxService;
        this.unsubscribeTokens = unsubscribeTokens;
        this.oneToOneFrom = oneToOneFrom;
        this.senderIdentity = senderIdentity;
        this.mailProvider = mailProvider;
        this.undoWindowSeconds = undoWindowSeconds;
        this.dailyCap = dailyCap;
        this.zaloWindowHours = zaloWindowHours;
        this.whatsAppWindowHours = whatsAppWindowHours;
    }

    // ───────────────────────── xem trước và gửi thử ─────────────────────────

    /**
     * Dựng thư đúng như khi gửi (cùng khung, cùng biến) cho khách này nhưng không ghi gì. {@code missing} liệt kê biến
     * không có giá trị và không có chữ dự phòng: màn gửi dùng nó để chặn gửi thư có chỗ trống.
     */
    public MessagePreview preview(Integer contactId, SendMessage request, Integer actorUserId) {
        CrmContact contact = contactService.require(contactId);
        Rendered mail = compose(request, contact, actorUserId);
        return new MessagePreview(mail.subject(), mail.html(), mail.missing());
    }

    /**
     * Gửi bản thử tới CHÍNH email của người bấm, để xem thư thật trong hộp thư. Không tạo dòng thư, không vào dòng thời
     * gian của khách, không kiểm tra đồng ý (người nhận là nhân viên). Ghi nhật ký TEST_SEND và giới hạn mỗi ngày.
     */
    public TestSent sendTest(Integer contactId, SendMessage request, Integer actorUserId, String actorEmail) {
        if (actorEmail == null || actorEmail.isBlank()) {
            throw new BusinessException("CRM_TEST_NO_EMAIL", "Tài khoản của bạn chưa có email để nhận thư thử");
        }
        CrmContact contact = contactService.require(contactId);
        Rendered mail = compose(request, contact, actorUserId);

        // Đếm và ghi nhật ký trong một transaction trước khi gửi: bấm liên tục cũng không vượt trần.
        tx.executeWithoutResult(status -> {
            long today = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                    actorUserId, CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());
            if (today >= TEST_SENDS_PER_DAY) {
                throw new BusinessException("CRM_TEST_LIMIT", "Hôm nay bạn đã gửi thử " + TEST_SENDS_PER_DAY + " thư, hãy thử lại vào ngày mai");
            }
            auditService.record(CrmAuditService.TEST_SEND, actorUserId, contactId, null,
                    Map.of("templateId", request.templateId() == null ? "custom" : request.templateId()));
        });

        mailGateway.send(new MailGateway.OutboundMail("test-" + UUID.randomUUID(), oneToOneFrom, actorEmail.trim(), null,
                "[TEST] " + mail.subject(), mail.html(), mail.text(), Map.of(), Map.of()));
        // Chế độ log chỉ ghi dòng log, không có thư thật nào đi ra: nói thẳng để người dùng không chờ thư vô ích.
        return new TestSent(CrmContactService.maskEmail(actorEmail), !"log".equalsIgnoreCase(mailProvider));
    }

    // ───────────────────────── xếp hàng ─────────────────────────

    /** Yêu cầu dựng một thư cho bước AUTO_EMAIL của chuỗi. */
    public record SequenceDraft(Integer contactId, Long enrollmentId, Integer templateId, int stepNo,
                                CrmSequenceThreadMode threadMode, Integer senderUserId) {
        /** Dạng không cần số bước (dùng ngoài runner, nơi không có run để chống trùng). */
        public SequenceDraft(Integer contactId, Long enrollmentId, Integer templateId,
                             CrmSequenceThreadMode threadMode, Integer senderUserId) {
            this(contactId, enrollmentId, templateId, 0, threadMode, senderUserId);
        }
    }

    /**
     * Xếp hàng thư tự động của chuỗi (Phase 7b). Thư đi qua CÙNG outbox với thư 1-1 nhưng mang
     * {@code sequence_enrollment_id} để làn gửi, veto và thống kê tách khỏi thư nhân viên.
     *
     * <p>Thư được dựng đầy đủ ngay lúc xếp hàng (mẫu, chân huỷ đăng ký v3, chữ ký của owner) để outbox chỉ còn việc gửi.
     * Biến thiếu ném lỗi trước khi ghi hàng QUEUED: runner biến lỗi đó thành PAUSED chứ không gửi thư có chỗ trống.</p>
     */
    public Integer enqueueSequence(SequenceDraft draft) {
        return enqueueSequence(draft, LocalDateTime.now());
    }

    public Integer enqueueSequence(SequenceDraft draft, LocalDateTime now) {
        CrmContact contact = contactRepository.findById(draft.contactId())
                .orElseThrow(() -> new BusinessException("CRM_CONTACT_NOT_FOUND", "Không tìm thấy khách " + draft.contactId()));
        if (contact.getErasedAt() != null) {
            throw new BusinessException("CRM_CONTACT_ERASED", "Khách đã xoá dữ liệu theo yêu cầu GDPR");
        }
        // Mirror queueOneToOne: email giả của khách chỉ có Zalo/Meta (hoặc email rỗng) không được vào outbox. Nếu lọt,
        // Resend sẽ bounce ngay và làm bẩn uy tín domain gửi của mọi thư khác.
        if (!hasDeliverableEmail(contact)) {
            throw new BusinessException("CRM_CONTACT_NO_EMAIL",
                    "Khách này chỉ có email giữ chỗ từ Zalo/Meta hoặc chưa có email thật. Hãy cập nhật email trước khi chạy chuỗi tự động");
        }
        CrmTemplate template = templateService.requireUsable(draft.templateId());
        if (template.getKind() != CrmTemplateKind.ONE_TO_ONE) {
            throw new BusinessException("CRM_TEMPLATE_NOT_ONE_TO_ONE",
                    "Bước tự động của chuỗi chỉ dùng mẫu 1-1; mẫu chiến dịch không có đúng chân thư");
        }
        Integer sender = draft.senderUserId() == null ? contact.getOwnerUserId() : draft.senderUserId();
        if (sender == null) {
            throw new BusinessException("CRM_SEQUENCE_NO_SENDER", "Không xác định được người gửi thư tự động");
        }
        var names = userNames.namesOf(java.util.Arrays.asList(sender, contact.getOwnerUserId()));
        CrmTemplateRenderer.Context context = CrmUserNames.context(names, sender, contact.getOwnerUserId())
                .withSigner(userNames.signerOf(sender));
        String unsubscribeUrl = unsubscribeTokens.urlSequence(contact.getId(), draft.enrollmentId());
        Rendered mail = renderer.render(template, contact, unsubscribeUrl, senderIdentity, context);
        if (!mail.missing().isEmpty()) {
            throw new BusinessException("CRM_MESSAGE_MISSING_VARIABLES",
                    "Thư còn chỗ trống vì khách thiếu dữ liệu cho: " + String.join(", ", mail.missing()));
        }

        String subject = mail.subject();
        String inReplyTo = null;
        String references = null;
        if (draft.threadMode() == CrmSequenceThreadMode.REPLY) {
            CrmMessage original = messageRepository
                    .findLatestOutboundWithMessageId(contact.getId(), PageRequest.of(0, 1))
                    .stream().findFirst().orElse(null);
            if (original != null) {
                inReplyTo = bracket(original.getMessageId());
                references = references(contact.getId(), original);
                subject = rePrefixed(subject, original.getSubject());
            }
        }
        CrmMessage message = messageRepository.save(CrmMessage.builder()
                .contactId(contact.getId())
                .sequenceEnrollmentId(draft.enrollmentId())
                .templateId(template.getId())
                .direction(CrmMessageDirection.OUT)
                .status(CrmMessageStatus.QUEUED)
                .fromAddress(fromFor(contact, sender))
                .subject(subject)
                .html(mail.html())
                .textBody(mail.text())
                .recipientDomain(CrmContactService.domainOf(contact.getEmail()))
                .replyToken(CrmTokens.newReplyToken())
                .sentByUserId(sender)
                // Không dùng clientRequestId của thư 1-1: bước có thể được chạy lại sau khi mẫu/dữ liệu được sửa, và
                // UNIQUE(sent_by, client_request_id) sẽ chặn lần gửi lại đó. Unique (enrollment, step) của run mới là
                // lớp chống trùng của chuỗi.
                .inReplyTo(inReplyTo)
                .referencesHeader(references)
                .nextAttemptAt(now)
                .build());
        return message.getId();
    }

    static final Duration MIN_SCHEDULE = Duration.ofMinutes(1);
    static final Duration MAX_SCHEDULE = Duration.ofDays(30);
    /** Số id gần nhất đưa vào header References: đủ để Gmail/Outlook gom luồng, không làm header phình ra. */
    static final int REFERENCES_MAX = 10;

    /**
     * Soạn (từ template hoặc tự gõ) rồi xếp hàng một thư 1-1. Chưa gửi: job outbox gửi sau khi hết cửa sổ Hoàn tác
     * ({@code undo-window-seconds}) hoặc tới giờ hẹn.
     *
     * <p>WHY không gửi ngay trong request: "Hoàn tác 10 giây" chỉ có nghĩa nếu thư chưa rời máy chủ. Outbox giành thư bằng
     * một câu UPDATE có điều kiện, và {@link CrmMessageRepository#cancelIfQueued} dùng cùng điều kiện, nên một thư hoặc đã
     * bị huỷ hoặc đã đi, không có trường hợp cả hai.</p>
     */
    public MessageQueued queueOneToOne(Integer contactId, SendMessage request, Integer actorUserId) {
        return tx.execute(status -> {
            // Gửi lại cùng yêu cầu: trả đúng thư đã có, không xếp thêm.
            if (request.clientRequestId() != null) {
                var existing = messageRepository.findBySentByUserIdAndClientRequestId(actorUserId, request.clientRequestId());
                if (existing.isPresent()) {
                    var m = existing.get();
                    if (!m.getContactId().equals(contactId)) {
                        throw new BusinessException("CRM_CLIENT_REQUEST_REUSED", "Khoá yêu cầu này đã dùng cho khách khác");
                    }
                    return new MessageQueued(m.getId(), m.getStatus(), m.getNextAttemptAt(), true);
                }
            }
            CrmContact contact = contactService.require(contactId);
            // Địa chỉ đã bounce/complaint: gửi tiếp chỉ làm hỏng uy tín domain. Huỷ đăng ký marketing thì KHÔNG chặn:
            // thư 1-1 do nhân viên chủ động viết không phải thư marketing.
            if (contact.getErasedAt() != null) {
                throw new BusinessException("CRM_CONTACT_ERASED", "Khách này đã xoá dữ liệu theo yêu cầu GDPR, không gửi thư được");
            }
            if (contact.getBouncedAt() != null || contact.getComplainedAt() != null) {
                throw new BusinessException("CRM_CONTACT_BLOCKED", "Địa chỉ email này đã bị trả về hoặc báo spam, không gửi được");
            }
            if (!hasDeliverableEmail(contact)) {
                throw new BusinessException("CRM_CONTACT_NO_EMAIL",
                        "Khách này chỉ có email giữ chỗ từ Zalo/Meta, chưa có email thật. Hãy cập nhật email trước khi gửi");
            }
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime sendAfter = sendAfter(request.scheduledAt(), now);
            checkDailyCap(actorUserId);
            // Cầu dao đang dừng vì tỷ lệ bounce: vẫn trả lời khách đang trao đổi, nhưng không bắn thư tới địa chỉ chưa từng
            // nhận thư thành công của ta (nhiều khả năng là địa chỉ xấu, làm tỷ lệ bounce xấu thêm).
            if (!guard.campaignSendingAllowed() && !messageRepository.hasDeliveredTo(contactId)) {
                throw new BusinessException("CRM_GUARD_PAUSED_NEW_RECIPIENT",
                        "Gửi thư đang tạm dừng do tỷ lệ thư trả về cao; chỉ trả lời được khách đã từng nhận thư của Moov");
            }

            Rendered mail = compose(request, contact, actorUserId);
            // Chặn ở server, không chỉ ở nút Gửi trên web: gọi API trực tiếp hoặc xem trước lỗi thì web không chặn được.
            if (!mail.missing().isEmpty()) {
                throw new BusinessException("CRM_MESSAGE_MISSING_VARIABLES",
                        "Thư còn chỗ trống vì khách thiếu dữ liệu cho: " + String.join(", ", mail.missing())
                                + ". Điền dữ liệu cho khách hoặc thêm chữ dự phòng dạng {{biến|chữ dự phòng}}");
            }
            String subject = mail.subject();
            String inReplyTo = null;
            String references = null;
            if (request.replyToMessageId() != null) {
                CrmMessage original = messageRepository.findById(request.replyToMessageId())
                        .filter(o -> o.getContactId().equals(contactId))
                        .orElseThrow(() -> new BusinessException("CRM_REPLY_TARGET_INVALID", "Thư được trả lời không thuộc khách này"));
                inReplyTo = bracket(original.getMessageId());
                references = references(contactId, original);
                subject = rePrefixed(subject, original.getSubject());
            }

            CrmMessage message = messageRepository.save(CrmMessage.builder()
                    .contactId(contactId)
                    .templateId(request.templateId())
                    .direction(CrmMessageDirection.OUT)
                    .status(CrmMessageStatus.QUEUED)
                    .fromAddress(fromFor(contact, actorUserId))
                    .subject(subject)
                    .html(mail.html())
                    .textBody(mail.text())
                    .replyToken(CrmTokens.newReplyToken())
                    .sentByUserId(actorUserId)
                    .clientRequestId(request.clientRequestId())
                    .scheduledAt(request.scheduledAt())
                    .inReplyTo(inReplyTo)
                    .referencesHeader(references)
                    .replyToMessageId(request.replyToMessageId())
                    .nextAttemptAt(sendAfter)
                    .build());

            // Hệ quả (mốc liên hệ, đóng thư gốc, giai đoạn) áp lúc thư được gửi, xem CrmOneToOneEffects: Hoàn tác và hẹn giờ
            // không để lại dấu vết.
            return new MessageQueued(message.getId(), message.getStatus(), sendAfter, false);
        });
    }

    static final int ZALO_TEXT_MAX = 2000;
    static final int WHATSAPP_TEXT_MAX = 4096;

    /**
     * Xếp hàng một tin WhatsApp trả lời khách. Cùng cửa sổ Hoàn tác, trần ngày và khoá chống gửi trùng như thư 1-1, thêm:
     * khách phải có số WhatsApp và còn trong cửa sổ 24 giờ sau tin cuối của họ (Cloud API chặn tin tư vấn ngoài cửa sổ).
     */
    public MessageQueued queueWhatsApp(Integer contactId, String text, String clientRequestId, Integer replyToMessageId, Integer actorUserId) {
        return tx.execute(status -> {
            if (clientRequestId != null) {
                var existing = messageRepository.findBySentByUserIdAndClientRequestId(actorUserId, clientRequestId);
                if (existing.isPresent()) {
                    var m = existing.get();
                    if (!m.getContactId().equals(contactId)) {
                        throw new BusinessException("CRM_CLIENT_REQUEST_REUSED", "Khoá yêu cầu này đã dùng cho khách khác");
                    }
                    return new MessageQueued(m.getId(), m.getStatus(), m.getNextAttemptAt(), true);
                }
            }
            CrmContact contact = contactService.require(contactId);
            if (contact.getErasedAt() != null) {
                throw new BusinessException("CRM_CONTACT_ERASED", "Khách này đã xoá dữ liệu theo yêu cầu GDPR, không nhắn được");
            }
            if (contact.getWhatsAppUserId() == null) {
                throw new BusinessException("CRM_WHATSAPP_NOT_LINKED", "Khách này chưa liên kết WhatsApp (chưa có số WhatsApp)");
            }
            String clean = text == null ? "" : text.trim();
            if (clean.isEmpty() || clean.length() > WHATSAPP_TEXT_MAX) {
                throw new BusinessException("CRM_WHATSAPP_TEXT_INVALID", "Tin WhatsApp từ 1 đến " + WHATSAPP_TEXT_MAX + " ký tự");
            }
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime lastIn = messageRepository.lastInboundAt(contactId, "WHATSAPP");
            if (lastIn == null || lastIn.isBefore(now.minusHours(whatsAppWindowHours))) {
                throw new BusinessException("CRM_WHATSAPP_WINDOW_CLOSED",
                        "Đã quá " + whatsAppWindowHours + " giờ kể từ tin WhatsApp cuối của khách, không nhắn tư vấn được. Hãy chờ khách nhắn lại hoặc gọi/gửi email");
            }
            if (replyToMessageId != null && messageRepository.findById(replyToMessageId)
                    .filter(o -> o.getContactId().equals(contactId)).isEmpty()) {
                throw new BusinessException("CRM_REPLY_TARGET_INVALID", "Tin được trả lời không thuộc khách này");
            }
            checkDailyCap(actorUserId);
            CrmMessage message = messageRepository.save(CrmMessage.builder().contactId(contactId).direction(CrmMessageDirection.OUT)
                    .status(CrmMessageStatus.QUEUED).channel("WHATSAPP").fromAddress("whatsapp-cloud").subject("Tin nhắn WhatsApp").textBody(clean)
                    .sentByUserId(actorUserId).clientRequestId(clientRequestId).replyToMessageId(replyToMessageId)
                    .nextAttemptAt(sendAfter(null, now)).build());
            return new MessageQueued(message.getId(), message.getStatus(), message.getNextAttemptAt(), false);
        });
    }

    /**
     * Xếp hàng một tin Zalo trả lời khách. Cùng cửa sổ Hoàn tác, trần ngày và khoá chống gửi trùng như thư 1-1, thêm: khách phải
     * có id Zalo và còn trong cửa sổ trả lời sau tin Zalo cuối của họ (hết cửa sổ thì Zalo từ chối tin tư vấn).
     */
    public MessageQueued queueZalo(Integer contactId, String text, String clientRequestId, Integer replyToMessageId, Integer actorUserId) {
        return tx.execute(status -> {
            if (clientRequestId != null) {
                var existing = messageRepository.findBySentByUserIdAndClientRequestId(actorUserId, clientRequestId);
                if (existing.isPresent()) {
                    var m = existing.get();
                    if (!m.getContactId().equals(contactId)) {
                        throw new BusinessException("CRM_CLIENT_REQUEST_REUSED", "Khoá yêu cầu này đã dùng cho khách khác");
                    }
                    return new MessageQueued(m.getId(), m.getStatus(), m.getNextAttemptAt(), true);
                }
            }
            CrmContact contact = contactService.require(contactId);
            if (contact.getErasedAt() != null) {
                throw new BusinessException("CRM_CONTACT_ERASED", "Khách này đã xoá dữ liệu theo yêu cầu GDPR, không nhắn được");
            }
            if (contact.getZaloUserId() == null) {
                throw new BusinessException("CRM_ZALO_NOT_LINKED", "Khách này chưa liên kết Zalo (chưa có id Zalo)");
            }
            String clean = text == null ? "" : text.trim();
            if (clean.isEmpty() || clean.length() > ZALO_TEXT_MAX) {
                throw new BusinessException("CRM_ZALO_TEXT_INVALID", "Tin Zalo từ 1 đến " + ZALO_TEXT_MAX + " ký tự");
            }
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime lastIn = messageRepository.lastInboundAt(contactId, "ZALO");
            if (lastIn == null || lastIn.isBefore(now.minusHours(zaloWindowHours))) {
                throw new BusinessException("CRM_ZALO_WINDOW_CLOSED",
                        "Đã quá " + zaloWindowHours + " giờ kể từ tin Zalo cuối của khách, không nhắn tư vấn được. Hãy chờ khách nhắn lại hoặc gọi/gửi email");
            }
            if (replyToMessageId != null && messageRepository.findById(replyToMessageId)
                    .filter(o -> o.getContactId().equals(contactId)).isEmpty()) {
                throw new BusinessException("CRM_REPLY_TARGET_INVALID", "Tin được trả lời không thuộc khách này");
            }
            checkDailyCap(actorUserId);
            CrmMessage message = messageRepository.save(CrmMessage.builder().contactId(contactId).direction(CrmMessageDirection.OUT)
                    .status(CrmMessageStatus.QUEUED).channel("ZALO").fromAddress("zalo-oa").subject("Tin nhắn Zalo").textBody(clean)
                    .sentByUserId(actorUserId).clientRequestId(clientRequestId).replyToMessageId(replyToMessageId)
                    .nextAttemptAt(sendAfter(null, now)).build());
            return new MessageQueued(message.getId(), message.getStatus(), message.getNextAttemptAt(), false);
        });
    }

    /** Thư 1-1 của người này còn đang chờ gửi (kể cả hẹn giờ), gần giờ gửi nhất trước: danh sách "Thư đã hẹn" có nút Huỷ. */
    public java.util.List<ScheduledMail> scheduled(Integer userId) {
        return tx.execute(status -> messageRepository.findPending(userId, PageRequest.of(0, 100)).stream()
                .map(m -> new ScheduledMail(m.getId(), m.getContactId(), m.getSubject(), m.getNextAttemptAt(), m.getScheduledAt() != null))
                .toList());
    }

    public record ScheduledMail(Integer messageId, Integer contactId, String subject, LocalDateTime sendAfter, boolean scheduled) {
    }

    /** Huỷ thư còn đang chờ (Hoàn tác hoặc thư hẹn giờ). 409 nếu outbox đã giành thư: nó đang đi hoặc đã đi. */
    public void cancel(Integer messageId, Integer actorUserId) {
        Boolean cancelled = tx.execute(status -> messageRepository.cancelIfQueued(messageId, actorUserId) == 1);
        if (!Boolean.TRUE.equals(cancelled)) {
            throw new ConflictException("CRM_MESSAGE_NOT_CANCELLABLE", "Thư đã được gửi đi hoặc không phải thư của bạn, không huỷ được");
        }
    }

    private LocalDateTime sendAfter(LocalDateTime scheduledAt, LocalDateTime now) {
        if (scheduledAt == null) {
            return undoWindowSeconds > 0 ? now.plusSeconds(undoWindowSeconds) : null;
        }
        if (scheduledAt.isBefore(now.plus(MIN_SCHEDULE)) || scheduledAt.isAfter(now.plus(MAX_SCHEDULE))) {
            throw new BusinessException("CRM_SCHEDULE_INVALID", "Hẹn giờ gửi từ 1 phút đến 30 ngày kể từ bây giờ");
        }
        return scheduledAt;
    }

    private void checkDailyCap(Integer actorUserId) {
        if (dailyCap <= 0) return;
        ZoneId zone = viewerZone.zoneOf(actorUserId);
        LocalDateTime dayStart = CrmViewerZone.startOfDay(LocalDate.now(zone), zone);
        if (messageRepository.countOneToOneSince(actorUserId, dayStart) >= dailyCap) {
            throw new BusinessException("CRM_DAILY_LIMIT", "Hôm nay bạn đã gửi tối đa " + dailyCap + " thư 1-1. Thử lại vào ngày mai");
        }
    }

    /**
     * Người gửi hiển thị: {@code "<tên sales>" <địa chỉ của thị trường>}. Địa chỉ lấy theo nước của khách (thị trường
     * có địa chỉ gửi riêng thì dùng), không thì địa chỉ 1-1 chung. Tên bỏ ký tự phá cú pháp header.
     *
     * <p>WHY không còn hậu tố " | MoovPark": thư 1-1 cần giống thư một người viết cho một người. Hậu tố thương hiệu kèm ký
     * tự "|" là kiểu tên người gửi của thư quảng cáo, và là một trong các tín hiệu đẩy thư vào tab Quảng cáo của Gmail.</p>
     */
    String fromFor(CrmContact contact, Integer actorUserId) {
        String address = markets.forCountry(contact.getCountry()).senderEmail();
        if (address == null || address.isBlank()) {
            Matcher m = Pattern.compile("<([^>]+)>").matcher(oneToOneFrom);
            address = m.find() ? m.group(1) : oneToOneFrom.trim();
        }
        String name = userNames.displayNameOf(actorUserId);
        if (name == null || name.isBlank()) return oneToOneFrom;
        String clean = name.replaceAll("[\"<>\\r\\n]", " ").trim();
        return "\"" + clean + "\" <" + address + ">";
    }

    private static String bracket(String messageId) {
        if (messageId == null || messageId.isBlank()) return null;
        String id = messageId.trim();
        return id.startsWith("<") ? id : "<" + id + ">";
    }

    /** References = các Message-ID gần nhất của luồng, cũ trước mới sau, tối đa {@value #REFERENCES_MAX}, kết thúc bằng thư gốc. */
    private String references(Integer contactId, CrmMessage original) {
        java.util.List<String> ids = new java.util.ArrayList<>(
                messageRepository.recentMessageIds(contactId, PageRequest.of(0, REFERENCES_MAX)));
        String originalId = bracket(original.getMessageId());
        java.util.Collections.reverse(ids);
        java.util.List<String> bracketed = new java.util.ArrayList<>();
        for (String id : ids) {
            String b = bracket(id);
            if (b != null && !bracketed.contains(b)) bracketed.add(b);
        }
        if (originalId != null) {
            bracketed.remove(originalId);
            bracketed.add(originalId);
        }
        int from = Math.max(0, bracketed.size() - REFERENCES_MAX);
        return bracketed.isEmpty() ? null : String.join(" ", bracketed.subList(from, bracketed.size()));
    }

    /** Thêm "Re: " một lần: tiêu đề đã bắt đầu bằng Re:/RE:/Trả lời: thì giữ nguyên. */
    static String rePrefixed(String composedSubject, String originalSubject) {
        String base = composedSubject == null || composedSubject.isBlank() ? originalSubject : composedSubject;
        if (base == null) return "Re:";
        return base.matches("(?i)^\\s*(re|fw|fwd)\\s*:.*") ? base : "Re: " + base;
    }

    private Rendered compose(SendMessage request, CrmContact contact, Integer actorUserId) {
        var names = userNames.namesOf(java.util.Arrays.asList(actorUserId, contact.getOwnerUserId()));
        // Chữ ký đi cùng context nên xem trước, gửi thử và gửi thật cho ra đúng một thư.
        var context = CrmUserNames.context(names, actorUserId, contact.getOwnerUserId()).withSigner(userNames.signerOf(actorUserId));
        if (request.templateId() != null) {
            return renderer.render(templateService.requireUsable(request.templateId()), contact, null, null, context);
        }
        if (isBlank(request.subject()) || isBlank(request.bodyMarkdown())) {
            throw new BusinessException("CRM_MESSAGE_EMPTY", "Cần chọn template hoặc nhập cả tiêu đề lẫn nội dung");
        }
        return renderer.render(request.subject(), request.bodyMarkdown(), contact, null, context);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /**
     * Địa chỉ thật để gửi thư: không rỗng và không phải email giả {@code @zalo.invalid} do luồng Zalo tạo. Dùng chung cho
     * 1-1, thư tự động và outbox để ba đường không lệch quy tắc.
     */
    static boolean hasDeliverableEmail(CrmContact contact) {
        if (contact == null || contact.getEmailKind() == CrmEmailKind.PLACEHOLDER) return false;
        String email = contact.getEmail();
        if (email == null || email.isBlank()) return false;
        String lower = email.trim().toLowerCase(Locale.ROOT);
        // Địa chỉ giữ chỗ của các kênh khác (Zalo/Meta/WhatsApp) không phải hộp thư thật.
        return !lower.endsWith("@zalo.invalid") && !lower.endsWith("@meta.invalid") && !lower.endsWith("@whatsapp.invalid") && !lower.endsWith("@form.invalid");
    }
}
