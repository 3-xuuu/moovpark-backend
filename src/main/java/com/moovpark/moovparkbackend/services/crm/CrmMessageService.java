package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessagePreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessageQueued;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TestSent;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.services.crm.CrmTemplateRenderer.Rendered;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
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

    private final String oneToOneFrom;
    private final String mailProvider;

    /** Số thư thử tối đa mỗi người mỗi ngày: đủ để soát mẫu, không biến nút "Gửi thử" thành đường gửi hàng loạt. */
    static final int TEST_SENDS_PER_DAY = 20;

    public CrmMessageService(CrmContactService contactService, CrmContactRepository contactRepository,
                             CrmMessageRepository messageRepository, CrmTemplateService templateService,
                             CrmTemplateRenderer renderer, CrmUserNames userNames, PlatformTransactionManager transactionManager,
                             MailGateway mailGateway, CrmAuditService auditService, CrmAuditEventRepository auditRepository,
                             @Value("${app.crm.mail.one-to-one-from}") String oneToOneFrom,
                             @Value("${app.crm.mail.provider:log}") String mailProvider) {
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
        this.oneToOneFrom = oneToOneFrom;
        this.mailProvider = mailProvider;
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

    /** Soạn (từ template hoặc tự gõ) rồi xếp hàng một thư 1-1. Chưa gửi — job outbox sẽ gửi. */
    public MessageQueued queueOneToOne(Integer contactId, SendMessage request, Integer actorUserId) {
        return tx.execute(status -> {
            CrmContact contact = contactService.require(contactId);
            // Địa chỉ đã bounce/complaint: gửi tiếp chỉ làm hỏng uy tín domain. Huỷ đăng ký marketing thì KHÔNG chặn:
            // thư 1-1 do nhân viên chủ động viết không phải thư marketing.
            if (contact.getErasedAt() != null) {
                throw new BusinessException("CRM_CONTACT_ERASED", "Khách này đã xoá dữ liệu theo yêu cầu GDPR, không gửi thư được");
            }
            if (contact.getBouncedAt() != null || contact.getComplainedAt() != null) {
                throw new BusinessException("CRM_CONTACT_BLOCKED", "Địa chỉ email này đã bị trả về hoặc báo spam, không gửi được");
            }

            Rendered mail = compose(request, contact, actorUserId);
            // Chặn ở server, không chỉ ở nút Gửi trên web: gọi API trực tiếp hoặc xem trước lỗi thì web không chặn được.
            if (!mail.missing().isEmpty()) {
                throw new BusinessException("CRM_MESSAGE_MISSING_VARIABLES",
                        "Thư còn chỗ trống vì khách thiếu dữ liệu cho: " + String.join(", ", mail.missing())
                                + ". Điền dữ liệu cho khách hoặc thêm chữ dự phòng dạng {{biến|chữ dự phòng}}");
            }
            CrmMessage message = messageRepository.save(CrmMessage.builder()
                    .contactId(contactId)
                    .templateId(request.templateId())
                    .direction(CrmMessageDirection.OUT)
                    .status(CrmMessageStatus.QUEUED)
                    .fromAddress(oneToOneFrom)
                    .subject(mail.subject())
                    .html(mail.html())
                    .textBody(mail.text())
                    .replyToken(CrmTokens.newReplyToken())
                    .sentByUserId(actorUserId)
                    .build());

            LocalDateTime now = LocalDateTime.now();
            contact.setLastActivityAt(now);
            // Gửi thư cho khách là một lần liên hệ: hẹn quá hạn coi như đã xử lý.
            contact.clearFollowUpIfDue(now);
            contactService.markContactedIfNew(contact, actorUserId);
            contactRepository.save(contact);
            return new MessageQueued(message.getId(), message.getStatus());
        });
    }

    private Rendered compose(SendMessage request, CrmContact contact, Integer actorUserId) {
        var names = userNames.namesOf(java.util.Arrays.asList(actorUserId, contact.getOwnerUserId()));
        var context = CrmUserNames.context(names, actorUserId, contact.getOwnerUserId());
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
}
