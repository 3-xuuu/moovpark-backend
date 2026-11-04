package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Hệ quả của việc MỘT THƯ 1-1 THẬT SỰ ĐƯỢC GỬI: ghi mốc liên hệ, xoá hẹn quá hạn, đẩy khách NEW sang CONTACTED, đóng thư gốc
 * và việc "Trả lời khách" nếu đây là thư trả lời.
 *
 * <p>WHY chạy lúc gửi chứ không lúc xếp hàng: thư có thể bị huỷ trong cửa sổ Hoàn tác, hoặc hẹn giờ tới 30 ngày. Áp hệ quả
 * lúc xếp hàng thì Hoàn tác không trả lại được (thư gốc vẫn "xong", hẹn đã xoá, giai đoạn đã đổi) và thư hẹn giờ làm khách
 * "đã liên hệ" khi chưa có gì rời máy chủ.</p>
 */
@Component
@RequiredArgsConstructor
public class CrmOneToOneEffects {

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmInboxService inboxService;
    private final CrmSlaService slaService;

    /** Gọi trong transaction đánh dấu SENT. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void onSent(CrmMessage message) {
        // Thư tự động của chuỗi KHÔNG phải một lần sales liên hệ: không đẩy last_activity_at, không đóng việc "Trả lời
        // khách", không tính phản hồi SLA. Veto/đóng việc của chuỗi do runner và webhook lo.
        if (message.getCampaignId() != null || message.getSequenceEnrollmentId() != null) return;
        CrmContact contact = contactService.require(message.getContactId());
        LocalDateTime now = LocalDateTime.now();
        contact.setLastActivityAt(now);
        // Gửi thư cho khách là một lần liên hệ: hẹn quá hạn coi như đã xử lý.
        contact.clearFollowUpIfDue(now);
        contactService.markContactedIfNew(contact, message.getSentByUserId());
        // Phase C: thư 1-1 hoặc tin Zalo của chính người phụ trách là phản hồi SLA.
        if (message.getSentByUserId() != null && message.getSentByUserId().equals(contact.getOwnerUserId())) {
            slaService.recordResponse(contact, now);
        }
        contactRepository.save(contact);
        if (message.getReplyToMessageId() != null) {
            inboxService.completeReplyArtifacts(message.getReplyToMessageId(), message.getSentByUserId());
        }
    }
}
