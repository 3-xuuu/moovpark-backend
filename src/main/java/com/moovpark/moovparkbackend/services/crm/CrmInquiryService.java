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
 * <p>WHY khách mới từ form có {@code marketing_consent = NOT_GIVEN}: người điền form chỉ hỏi thông tin, họ KHÔNG đồng ý
 * nhận bản tin. Chiến dịch hàng loạt chỉ gửi cho khách GRANTED (NĐ 91/2020, NĐ 13/2023); marketing chỉ ghi GRANTED khi có
 * sự đồng ý rõ ràng và căn cứ ({@code CrmContactService#changeConsent}). Thư 1-1 trả lời đúng câu hỏi của họ thì vẫn gửi
 * được. Trạng thái đồng ý do {@code CrmContactService#upsert} đặt; {@link #NO_NEWSLETTER_TAG} chỉ là bản phản chiếu để
 * bản app cũ còn đọc được khi rollback, không phải thứ chiến dịch kiểm.</p>
 *
 * <p>WHY {@code from_address} là hằng số chứ không phải email khách: cột này không mã hoá; email khách chỉ được
 * nằm trong cột đã mã hoá của {@code crm_contacts}.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmInquiryService {

    /**
     * Tag phản chiếu trạng thái đồng ý (có tag = chưa đồng ý hoặc đã rút). Do hệ thống giữ khi đổi đồng ý bằng tay hoặc khi
     * tạo khách; link huỷ đăng ký không thêm tag vì bản app cũ chặn bằng {@code unsubscribed_at}. Chiến dịch KHÔNG kiểm
     * tag này mà kiểm {@code marketing_consent}.
     */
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
    }

    private static String cut(String s, int max) {
        String v = nullToEmpty(s).trim();
        return v.length() <= max ? v : v.substring(0, max);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
