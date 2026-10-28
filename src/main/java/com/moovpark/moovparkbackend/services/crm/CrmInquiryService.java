package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService.UpsertCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Đưa một lượt gửi form liên hệ trên website vào CRM: tạo hoặc bổ sung khách và ghi nội dung câu hỏi thành một
 * thư đến, để sales mở hồ sơ là thấy khách hỏi gì.
 *
 * <p>WHY gắn tag {@link #NO_NEWSLETTER_TAG}: người điền form chỉ hỏi thông tin, họ KHÔNG đồng ý nhận bản tin.
 * Chiến dịch hàng loạt luôn bỏ qua tag này (NĐ 91/2020, NĐ 13/2023); marketing chỉ gỡ tag khi có sự đồng ý rõ ràng.
 * Thư 1-1 trả lời đúng câu hỏi của họ thì vẫn gửi được.</p>
 *
 * <p>WHY {@code from_address} là hằng số chứ không phải email khách: cột này không mã hoá; email khách chỉ được
 * nằm trong cột đã mã hoá của {@code crm_contacts}.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmInquiryService {

    /** Tag đánh dấu khách chưa đồng ý nhận bản tin. Dùng chung với bộ lọc chiến dịch. */
    public static final String NO_NEWSLETTER_TAG = "chua-dong-y-ban-tin";
    private static final int SUBJECT_MAX = 255;
    private static final int BODY_MAX = 5000;

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmScoreService scoreService;

    @Transactional
    public void recordWebInquiry(String fullName, String email, String country, String company,
                                 String inquiryType, String message) {
        var outcome = contactService.upsert(new UpsertCommand(email, company, fullName, null, null, country,
                CrmSource.WEB_CONTACT, null, null,
                "Tự gửi form liên hệ trên website — chỉ hỏi thông tin, chưa đồng ý nhận bản tin"));
        CrmContact contact = outcome.contact();
        // Chỉ gắn tag cho khách MỚI từ form: khách đã có từ nguồn khác (đã đồng ý) không bị gắn nhầm.
        if (outcome.created()) {
            contact.getTags().add(NO_NEWSLETTER_TAG);
        }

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
        scoreService.recompute(contact);
    }

    private static String cut(String s, int max) {
        String v = nullToEmpty(s).trim();
        return v.length() <= max ? v : v.substring(0, max);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
