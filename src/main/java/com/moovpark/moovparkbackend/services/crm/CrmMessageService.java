package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessageQueued;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGateway.OutboundMail;
import com.moovpark.moovparkbackend.integration.resend.MailGatewayException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import com.moovpark.moovparkbackend.services.crm.CrmTemplateRenderer.Rendered;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Gửi thư 1-1 từ CRM và xử lý hàng đợi gửi (outbox).
 *
 * <p>Luồng: {@link #queueOneToOne} chỉ GHI một hàng QUEUED (trong transaction của người dùng, nhanh, không gọi
 * mạng). {@link #processOutbox} — chạy định kỳ bởi {@code CrmOutboxJob} — mới gọi Resend. Tách hai bước để
 * Resend chậm hay sập không làm treo màn hình của nhân viên, và để thư lỗi được thử lại.</p>
 *
 * <p>Không dùng {@code @Transactional} cho cả {@code processOutbox}: gọi HTTP bên trong một transaction DB sẽ giữ
 * kết nối DB suốt thời gian chờ mạng. Thay vào đó mỗi bước DB dùng {@link TransactionTemplate} riêng và việc gọi
 * Resend nằm ngoài transaction.</p>
 */
@Slf4j
@Service
public class CrmMessageService {

    /** Thời gian "thuê" một thư khi bắt đầu gửi; quá hạn mà chưa xong (tiến trình chết) thì thư được lấy lại. */
    private static final Duration LEASE = Duration.ofMinutes(5);
    private static final Duration BACKOFF_BASE = Duration.ofMinutes(1);
    private static final Duration BACKOFF_MAX = Duration.ofHours(1);
    private static final int ERROR_MAX = 500;

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmTemplateRepository templateRepository;
    private final CrmTemplateRenderer renderer;
    private final MailGateway mailGateway;
    private final UnsubscribeTokenService unsubscribeTokens;
    private final CrmDeliverabilityGuard deliverabilityGuard;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    private final String oneToOneFrom;
    private final String replyDomain;
    private final int batchSize;
    private final int maxAttempts;

    public CrmMessageService(CrmContactService contactService, CrmContactRepository contactRepository,
                             CrmMessageRepository messageRepository, CrmTemplateRepository templateRepository,
                             CrmTemplateRenderer renderer, MailGateway mailGateway,
                             UnsubscribeTokenService unsubscribeTokens, CrmDeliverabilityGuard deliverabilityGuard,
                             PlatformTransactionManager transactionManager,
                             @Value("${app.crm.mail.one-to-one-from}") String oneToOneFrom,
                             @Value("${app.crm.mail.reply-domain}") String replyDomain,
                             @Value("${app.crm.mail.outbox-batch-size:20}") int batchSize,
                             @Value("${app.crm.mail.max-attempts:5}") int maxAttempts) {
        this.contactService = contactService;
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.templateRepository = templateRepository;
        this.renderer = renderer;
        this.mailGateway = mailGateway;
        this.unsubscribeTokens = unsubscribeTokens;
        this.deliverabilityGuard = deliverabilityGuard;
        this.tx = new TransactionTemplate(transactionManager);
        this.oneToOneFrom = oneToOneFrom;
        this.replyDomain = replyDomain;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    // ───────────────────────── xếp hàng ─────────────────────────

    /** Soạn (từ template hoặc tự gõ) rồi xếp hàng một thư 1-1. Chưa gửi — job outbox sẽ gửi. */
    public MessageQueued queueOneToOne(Integer contactId, SendMessage request, Integer actorUserId) {
        return tx.execute(status -> {
            CrmContact contact = contactService.require(contactId);
            // Địa chỉ đã bounce/complaint: gửi tiếp chỉ làm hỏng uy tín domain. Huỷ đăng ký marketing thì KHÔNG chặn:
            // thư 1-1 do nhân viên chủ động viết không phải thư marketing.
            if (contact.getBouncedAt() != null || contact.getComplainedAt() != null) {
                throw new BusinessException("CRM_CONTACT_BLOCKED", "Địa chỉ email này đã bị trả về hoặc báo spam, không gửi được");
            }

            Rendered mail = compose(request, contact);
            CrmMessage message = messageRepository.save(CrmMessage.builder()
                    .contactId(contactId)
                    .templateId(request.templateId())
                    .direction(CrmMessageDirection.OUT)
                    .status(CrmMessageStatus.QUEUED)
                    .fromAddress(oneToOneFrom)
                    .subject(mail.subject())
                    .html(mail.html())
                    .textBody(mail.text())
                    .replyToken(newReplyToken())
                    .sentByUserId(actorUserId)
                    .build());

            LocalDateTime now = LocalDateTime.now();
            contact.setLastActivityAt(now);
            // Gửi thư cho khách là một lần liên hệ: hẹn quá hạn coi như đã xử lý.
            if (contact.getNextFollowUpAt() != null && !contact.getNextFollowUpAt().isAfter(now)) {
                contact.setNextFollowUpAt(null);
            }
            contactService.markContactedIfNew(contact, actorUserId);
            contactRepository.save(contact);
            return new MessageQueued(message.getId(), message.getStatus());
        });
    }

    private Rendered compose(SendMessage request, CrmContact contact) {
        if (request.templateId() != null) {
            CrmTemplate template = templateRepository.findById(request.templateId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy template " + request.templateId()));
            if (template.getArchivedAt() != null) {
                throw new BusinessException("CRM_TEMPLATE_ARCHIVED", "Template này đã được lưu trữ");
            }
            return renderer.render(template, contact, null);
        }
        if (isBlank(request.subject()) || isBlank(request.bodyMarkdown())) {
            throw new BusinessException("CRM_MESSAGE_EMPTY", "Cần chọn template hoặc nhập cả tiêu đề lẫn nội dung");
        }
        return renderer.render(request.subject(), request.bodyMarkdown(), contact, null);
    }

    // ───────────────────────── gửi (outbox) ─────────────────────────

    /** Gửi các thư đến hạn. Trả về số thư gửi thành công. Gọi bởi {@code CrmOutboxJob}; test gọi trực tiếp. */
    public int processOutbox() {
        LocalDateTime now = LocalDateTime.now();
        // Cầu dao: tỷ lệ bounce/khiếu nại cao thì CHỈ thư chiến dịch bị giữ lại; thư 1-1 vẫn đi bình thường.
        List<Integer> due = deliverabilityGuard.campaignSendingAllowed()
                ? messageRepository.findDueIds(now, PageRequest.of(0, batchSize))
                : messageRepository.findDueOneToOneIds(now, PageRequest.of(0, batchSize));
        int sent = 0;
        for (Integer id : due) {
            try {
                if (sendOne(id)) sent++;
            } catch (RuntimeException ex) {
                // Một thư lỗi bất ngờ không được chặn các thư còn lại của đợt.
                log.error("[CRM-MAIL] outbox: lỗi không lường trước ở thư {}: {}", id, ex.getMessage());
            }
        }
        return sent;
    }

    private boolean sendOne(Integer id) {
        LocalDateTime now = LocalDateTime.now();
        // Bước 1 (transaction ngắn): giành quyền gửi. 0 dòng = node khác đã lấy thư này.
        Integer claimed = tx.execute(s -> messageRepository.claimForSending(id, now, now.plus(LEASE)));
        if (claimed == null || claimed == 0) return false;

        // Bước 2 (không transaction): đọc dữ liệu cần gửi rồi gọi Resend.
        record Prepared(OutboundMail mail, int attempts) {}
        Prepared prepared = tx.execute(s -> {
            CrmMessage m = messageRepository.findById(id).orElseThrow();
            CrmContact c = contactService.require(m.getContactId());
            Map<String, String> headers = Map.of();
            if (m.getCampaignId() != null) {
                // Kiểm tra LẠI lúc gửi: khách có thể huỷ đăng ký hay bị bounce sau khi chiến dịch đã xếp hàng.
                // Người đã huỷ thì không bao giờ được gửi tiếp (Gmail/Yahoo và NĐ 91/2020).
                if (!c.canReceiveCampaign()) {
                    m.setStatus(CrmMessageStatus.FAILED);
                    m.setNextAttemptAt(null);
                    m.setLastError("Khách đã huỷ đăng ký hoặc bị chặn trước khi gửi");
                    messageRepository.save(m);
                    return null;
                }
                // RFC 8058: nút "Huỷ đăng ký" một chạm của Gmail/Yahoo gọi POST vào đúng link này.
                headers = Map.of("List-Unsubscribe", "<" + unsubscribeTokens.url(c.getId()) + ">",
                        "List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
            }
            return new Prepared(new OutboundMail("crm-msg-" + m.getId(), m.getFromAddress(), c.getEmail(),
                    "r+" + m.getReplyToken() + "@" + replyDomain, m.getSubject(), m.getHtml(), m.getTextBody(),
                    headers, Map.of("crm_message_id", String.valueOf(m.getId()))), m.getAttempts());
        });
        if (prepared == null) return false;

        try {
            MailGateway.SendResult result = mailGateway.send(prepared.mail());
            tx.executeWithoutResult(s -> {
                CrmMessage m = messageRepository.findById(id).orElseThrow();
                m.setStatus(CrmMessageStatus.SENT);
                m.setProviderId(result.providerId());
                m.setSentAt(LocalDateTime.now());
                m.setNextAttemptAt(null);
                m.setLastError(null);
                messageRepository.save(m);
            });
            return true;
        } catch (MailGatewayException ex) {
            recordFailure(id, prepared.attempts(), ex);
            return false;
        }
    }

    private void recordFailure(Integer id, int attempts, MailGatewayException ex) {
        boolean giveUp = !ex.isRetryable() || attempts >= maxAttempts;
        tx.executeWithoutResult(s -> {
            CrmMessage m = messageRepository.findById(id).orElseThrow();
            m.setLastError(truncate(ex.getMessage()));
            if (giveUp) {
                m.setStatus(CrmMessageStatus.FAILED);
                m.setNextAttemptAt(null);
            } else {
                m.setNextAttemptAt(LocalDateTime.now().plus(backoff(attempts)));
            }
            messageRepository.save(m);
        });
        log.warn("[CRM-MAIL] thư {} gửi lỗi (lần {}), {}", id, attempts, giveUp ? "bỏ cuộc" : "sẽ thử lại");
    }

    /** 1, 2, 4, 8 phút... tối đa 1 giờ. */
    static Duration backoff(int attempts) {
        long multiplier = 1L << Math.min(Math.max(attempts - 1, 0), 10);
        Duration d = BACKOFF_BASE.multipliedBy(multiplier);
        return d.compareTo(BACKOFF_MAX) > 0 ? BACKOFF_MAX : d;
    }

    /**
     * WHY hex chữ thường chứ không phải base64: token nằm trong địa chỉ email và máy chủ thư có quyền đổi hoa/thường
     * phần local-part. Base64 phân biệt hoa/thường nên token sẽ hỏng; hex chữ thường thì không.
     */
    private String newReplyToken() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() <= ERROR_MAX ? s : s.substring(0, ERROR_MAX);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
