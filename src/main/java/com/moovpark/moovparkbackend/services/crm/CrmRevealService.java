package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.RevealedContact;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Hiện email và số điện thoại đầy đủ của một khách cho người bấm "Hiện".
 *
 * <p>WHY che mặc định rồi mới có nút Hiện (thay vì hiện luôn hoặc che hẳn): sales cần gọi, nhắn Zalo, kiểm email, nên che
 * hẳn thì không dùng được CRM; nhưng hiện sẵn trong mọi danh sách thì ai mở trang cũng sao chép được cả danh bạ. Mỗi lần
 * hiện ghi một dòng nhật ký (ai, khách nào, lúc nào) trong CÙNG transaction, nên không có lần hiện nào mà không có dấu
 * vết. Giới hạn số lần mỗi người mỗi ngày làm việc "tải cả danh bạ qua nút Hiện" không còn tự động hoá được.</p>
 *
 * <p>Quyền KHÔNG kiểm ở đây mà ở {@code @PreAuthorize} của controller.</p>
 */
@Service
public class CrmRevealService {

    private final CrmContactService contactService;
    private final CrmAuditService auditService;
    private final CrmAuditEventRepository auditRepository;
    private final CrmBusinessCalendar calendar;
    private final int dailyLimit;

    public CrmRevealService(CrmContactService contactService, CrmAuditService auditService,
                            CrmAuditEventRepository auditRepository, CrmBusinessCalendar calendar,
                            @Value("${app.crm.limits.reveal-per-day:200}") int dailyLimit) {
        this.contactService = contactService;
        this.auditService = auditService;
        this.auditRepository = auditRepository;
        this.calendar = calendar;
        this.dailyLimit = dailyLimit;
    }

    /** Số lần tối đa mỗi người được hiện thông tin liên hệ mỗi ngày (web hiển thị trong {@code GET /config}). */
    public int dailyLimit() {
        return dailyLimit;
    }

    @Transactional
    public RevealedContact reveal(Integer contactId, Integer actorUserId) {
        CrmContact contact = contactService.require(contactId);

        // "Hôm nay" theo múi giờ CRM, không theo giờ máy chủ: máy chủ UTC sẽ đặt lại hạn mức lúc 07:00 sáng giờ Việt Nam.
        LocalDateTime startOfDay = calendar.startOfDay(calendar.today());
        long today = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                actorUserId, CrmAuditService.CONTACT_REVEAL, startOfDay);
        if (today >= dailyLimit) {
            throw new RateLimitedException("Bạn đã xem thông tin liên hệ " + dailyLimit + " lần hôm nay. Thử lại vào ngày mai");
        }

        // Chi tiết chỉ nêu trường nào được hiện, không chép giá trị (email/SĐT) vào nhật ký.
        auditService.record(CrmAuditService.CONTACT_REVEAL, actorUserId, contactId, null,
                Map.of("fields", contact.getPhone() == null ? List.of("email") : List.of("email", "phone")));

        String e164 = PhoneCanonicalizer.toE164(contact.getPhone(), contact.getCountry()).orElse(null);
        return new RevealedContact(contact.getEmail(), contact.getPhone(), e164,
                e164 == null ? null : "tel:+" + e164,
                e164 == null ? null : "https://zalo.me/" + e164);
    }
}
