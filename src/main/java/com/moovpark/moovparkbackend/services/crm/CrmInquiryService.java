package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Đưa một lượt gửi form liên hệ trên website vào CRM: tạo hoặc bổ sung khách và ghi nội dung câu hỏi thành một
 * thư đến, để sales mở hồ sơ là thấy khách hỏi gì.
 *
 * <p>WHY khách mới từ form có {@code marketing_consent = NOT_GIVEN}: người điền form chỉ hỏi thông tin, họ KHÔNG đồng ý
 * nhận bản tin. Chiến dịch hàng loạt chỉ gửi cho khách GRANTED (NĐ 91/2020, NĐ 13/2023); marketing chỉ ghi GRANTED khi có
 * sự đồng ý rõ ràng và căn cứ ({@code CrmContactService#changeConsent}). Thư 1-1 trả lời đúng câu hỏi của họ thì vẫn gửi
 * được. Trạng thái đồng ý do {@code CrmContactService#upsert} đặt; {@link #NO_NEWSLETTER_TAG} chỉ là bản phản chiếu để
 * bản app cũ còn đọc được khi rollback, không phải thứ chiến dịch kiểm.</p>
 *
 * <p>WHY {@code from_address} là hằng số chứ không phải email khách: cột này không mã hoá; email khách chỉ được
 * nằm trong cột đã mã hoá của {@code crm_contacts}.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmInquiryService {

    /**
     * Tag phản chiếu trạng thái đồng ý (có tag = chưa đồng ý hoặc đã rút). Do hệ thống giữ khi đổi đồng ý bằng tay hoặc khi
     * tạo khách; link huỷ đăng ký không thêm tag vì bản app cũ chặn bằng {@code unsubscribed_at}. Chiến dịch KHÔNG kiểm
     * tag này mà kiểm {@code marketing_consent}.
     */
    public static final String NO_NEWSLETTER_TAG = "no-newsletter-consent";
    private static final int SUBJECT_MAX = 255;
    private static final int BODY_MAX = 5000;

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmScoreService scoreService;
    private final CrmAuditService auditService;
    private final CrmAuditEventRepository auditRepository;
    private final UnsubscribeTokenService confirmTokens;
    private final EmailService emailService;

    /** Một email xác nhận mỗi khách mỗi 24 giờ: chặn dùng form làm máy gửi thư rác tới email người khác. */
    static final java.time.Duration CONFIRM_COOLDOWN = java.time.Duration.ofHours(24);

    @Transactional
    public void recordWebInquiry(String fullName, String email, String country, String company,
                                 String inquiryType, String message) {
        recordWebInquiry(fullName, email, country, company, inquiryType, message, null, false);
    }

    /**
     * @param newsletterOptIn khách tick ô "tôi muốn nhận tin và ưu đãi" (không tick sẵn). Tick KHÔNG ghi đồng ý: chỉ gửi email
     *                        xác nhận; đồng ý chỉ có khi khách bấm link ({@code CrmContactService#confirmFormOptIn}).
     */
    @Transactional
    public void recordWebInquiry(String fullName, String email, String country, String company,
                                 String inquiryType, String message, boolean newsletterOptIn) {
        recordWebInquiry(fullName, email, country, company, inquiryType, message, null, newsletterOptIn);
    }

    @Transactional
    public void recordWebInquiry(String fullName, String email, String country, String company,
                                 String inquiryType, String message, String phone, boolean newsletterOptIn) {
        var outcome = contactService.upsert(new UpsertCommand(email, company, fullName, phone, null, country,
                CrmSource.WEB_CONTACT, null, null,
                "Tự gửi form liên hệ trên website — chỉ hỏi thông tin, chưa đồng ý nhận bản tin"));
        // Khách MỚI từ form được upsert đặt NOT_GIVEN (kèm tag phản chiếu); khách đã có từ nguồn khác giữ nguyên đồng ý.
        CrmContact contact = outcome.contact();

        LocalDateTime now = LocalDateTime.now();
        messageRepository.save(CrmMessage.builder()
                .contactId(contact.getId())
                .direction(CrmMessageDirection.IN)
                .status(CrmMessageStatus.RECEIVED)
                .fromAddress(CrmScoreService.FORM_SENDER)
                .subject(cut("Form liên hệ: " + nullToEmpty(inquiryType), SUBJECT_MAX))
                .textBody(cut(message, BODY_MAX))
                .sentAt(now)
                .build());
        contact.setLastActivityAt(now);
        contactRepository.save(contact);
        scoreService.recompute(contact.getId());
        if (newsletterOptIn) requestOptInConfirmation(contact, "web-contact-form");
    }

    /**
     * Gửi email xác nhận khi khách chưa đồng ý, có email thật, chưa bị chặn và chưa được gửi trong 24 giờ qua. Gửi SAU commit:
     * nếu transaction lùi lại thì không có thư nào nói tới một khách không tồn tại. Lỗi gửi chỉ ghi log, không làm hỏng form.
     */
    private static final java.util.regex.Pattern SINGLE_ADDRESS = java.util.regex.Pattern.compile("^[^\\s,;<>\"@]+@[^\\s,;<>\"@]+\\.[^\\s,;<>\"@]+$");

    /** @param source nơi khách tick ô đồng ý, ghi vào nhật ký ("web-contact-form", "crm-form:<id>"). */
    void requestOptInConfirmation(CrmContact contact, String source) {
        if (contact.getMarketingConsent() != CrmConsent.NOT_GIVEN || contact.isBlockedFromCampaigns()
                || !CrmMessageService.hasDeliverableEmail(contact) || !SINGLE_ADDRESS.matcher(contact.getEmail().trim()).matches()) {
            // Form vẫn nhận mọi email (không đổi hành vi cũ); chỉ KHÔNG gửi thư xác nhận tới chuỗi không phải đúng một địa chỉ.
            return;
        }
        Integer id = contact.getId();
        LocalDateTime since = LocalDateTime.now().minus(CONFIRM_COOLDOWN);
        if (auditRepository.existsByContactIdAndActionAndCreatedAtGreaterThanEqual(id, CrmAuditService.CONSENT_REQUESTED, since)) {
            return;
        }
        String to = contact.getEmail();
        String link;
        try {
            link = confirmTokens.confirmUrl(id, contact.getEmail());
        } catch (RuntimeException notConfigured) {
            // Thiếu khoá ký (CRM_UNSUBSCRIBE_SECRET): không gửi được link, form vẫn thành công.
            log.warn("[CRM-OPTIN] không tạo được link xác nhận: {}", notConfigured.getClass().getSimpleName());
            return;
        }
        auditService.record(CrmAuditService.CONSENT_REQUESTED, null, id, null, java.util.Map.of("source", source));
        Runnable send = () -> {
            try {
                emailService.sendEmail(to,
                        "Xác nhận nhận tin từ MoovPark / Confirm MoovPark updates",
                        EmailLayout.wrap("Xác nhận đăng ký nhận tin / Confirm your subscription",
                                EmailLayout.p("Bạn vừa chọn nhận tin và ưu đãi từ MoovPark khi điền form trên website. Bấm nút dưới đây để xác nhận. "
                                        + "Nếu không phải bạn, hãy bỏ qua thư này: bạn sẽ không nhận bản tin.")
                                        + EmailLayout.p("You chose to receive news and offers from MoovPark when you filled in a form on our website. "
                                        + "Click the button below to confirm. If this was not you, ignore this email and you will not be subscribed.")
                                        + EmailLayout.button(link, "Xác nhận / Confirm")));
            } catch (RuntimeException ex) {
                log.warn("[CRM-OPTIN] gửi email xác nhận lỗi: {}", ex.getClass().getSimpleName());
            }
        };
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            send.run();
                        }
                    });
        } else {
            send.run();
        }
    }

    private static String cut(String s, int max) {
        String v = nullToEmpty(s).trim();
        return v.length() <= max ? v : v.substring(0, max);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
