package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Điểm tiềm năng của khách, TÍNH LẠI từ dữ liệu mỗi lần thay vì cộng dồn từng sự kiện.
 *
 * <p>WHY tính lại: webhook có thể tới lặp hoặc sai thứ tự; điểm cộng dồn sẽ lệch dần và không sửa được. Điểm tính
 * từ dữ liệu thì luôn là hàm của trạng thái hiện tại, chạy lại bao nhiêu lần cũng ra cùng một số.</p>
 *
 * <p>Trọng số (đặt ở đây một chỗ, đổi dễ):</p>
 * <ul>
 *   <li>trả lời thư +20 (tín hiệu mạnh nhất: khách chủ động viết);</li>
 *   <li>gửi form liên hệ +10;</li>
 *   <li>bấm link +5 mỗi thư;</li>
 *   <li>mở thư +1 mỗi thư, tối đa 3 — Apple Mail tự mở mọi thư nên lượt mở không phản ánh sự quan tâm thật.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CrmScoreService {

    static final int REPLY_POINTS = 20;
    static final int FORM_POINTS = 10;
    static final int CLICK_POINTS = 5;
    static final int OPEN_POINTS = 1;
    static final int OPEN_POINTS_CAP = 3;

    private final CrmMessageRepository messageRepository;
    private final CrmContactRepository contactRepository;

    /** Tên người gửi cố định của thư "đến" sinh ra từ form liên hệ (xem {@code CrmInquiryService}). */
    static final String FORM_SENDER = "contact-form";
    /** Thư đến do người viết ({@code CrmInboundService}). */
    static final String INBOUND_SENDER = "inbound";
    /** Thư đến tự động (vắng mặt, bounce...): lưu để có vết nhưng KHÔNG tính là khách quan tâm. */
    static final String AUTO_REPLY_SENDER = "inbound-auto";

    /** Tính lại và lưu điểm. Gọi trong transaction của người gọi. */
    public int recompute(CrmContact contact) {
        int score = recompute(contact.getId());
        contact.setScore(score);
        return score;
    }

    /**
     * WHY một UPDATE có mục tiêu thay vì lưu cả entity: điểm do webhook/thư đến tính lại ở nền; lưu entity sẽ ghi đè
     * cả giai đoạn và người phụ trách mà sales vừa đổi trong lúc đó.
     */
    public int recompute(Integer id) {
        long opens = messageRepository.countByContactIdAndDirectionAndOpenedAtIsNotNull(id, CrmMessageDirection.OUT);
        long clicks = messageRepository.countByContactIdAndDirectionAndClickedAtIsNotNull(id, CrmMessageDirection.OUT);
        long forms = messageRepository.countByContactIdAndDirectionAndFromAddress(id, CrmMessageDirection.IN, FORM_SENDER);
        long replies = messageRepository.countByContactIdAndDirectionAndFromAddressNot(id, CrmMessageDirection.IN, FORM_SENDER)
                - messageRepository.countByContactIdAndDirectionAndFromAddress(id, CrmMessageDirection.IN, AUTO_REPLY_SENDER);

        int score = (int) (Math.min(opens, OPEN_POINTS_CAP) * OPEN_POINTS
                + clicks * CLICK_POINTS + forms * FORM_POINTS + replies * REPLY_POINTS);
        contactRepository.updateScore(id, score, LocalDateTime.now());
        return score;
    }
}
