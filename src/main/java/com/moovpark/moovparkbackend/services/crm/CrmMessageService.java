package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessageQueued;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import com.moovpark.moovparkbackend.services.crm.CrmTemplateRenderer.Rendered;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;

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
    private final CrmTemplateRepository templateRepository;
    private final CrmTemplateRenderer renderer;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    private final String oneToOneFrom;

    public CrmMessageService(CrmContactService contactService, CrmContactRepository contactRepository,
                             CrmMessageRepository messageRepository, CrmTemplateRepository templateRepository,
                             CrmTemplateRenderer renderer, PlatformTransactionManager transactionManager,
                             @Value("${app.crm.mail.one-to-one-from}") String oneToOneFrom) {
        this.contactService = contactService;
        this.contactRepository = contactRepository;
        this.messageRepository = messageRepository;
        this.templateRepository = templateRepository;
        this.renderer = renderer;
        this.tx = new TransactionTemplate(transactionManager);
        this.oneToOneFrom = oneToOneFrom;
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

    /**
     * WHY hex chữ thường chứ không phải base64: token nằm trong địa chỉ email và máy chủ thư có quyền đổi hoa/thường
     * phần local-part. Base64 phân biệt hoa/thường nên token sẽ hỏng; hex chữ thường thì không.
     */
    private String newReplyToken() {
        byte[] bytes = new byte[16];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
