package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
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
 *   <li>bấm link +5 mỗi thư (không tính link huỷ đăng ký).</li>
 * </ul>
 *
 * <p>Lượt MỞ thư không có điểm: Apple Mail Privacy Protection tải trước mọi thư nên lượt mở không phản ánh sự quan tâm
 * thật và làm điểm sai lệch.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmScoreService {

    static final int REPLY_POINTS = 20;
    static final int FORM_POINTS = 10;
    static final int CLICK_POINTS = 5;

    private final CrmMessageRepository messageRepository;
    private final CrmContactRepository contactRepository;
    private final JdbcTemplate jdbcTemplate;

    /**
     * Điểm từ đó khách tự lên MQL (mặc định 30: một thư trả lời + một form, hoặc hai thư trả lời). Trường không final nên
     * {@code @RequiredArgsConstructor} bỏ qua, Spring tiêm giá trị sau khi dựng.
     */
    @Value("${app.crm.mql-threshold:30}")
    private int mqlThreshold = 30;

    /** Tên người gửi cố định của thư "đến" sinh ra từ form liên hệ (xem {@code CrmInquiryService}). */
    static final String FORM_SENDER = "contact-form";
    /** Thư đến do người viết ({@code CrmInboundService}). */
    static final String INBOUND_SENDER = "inbound";
    /** Thư đến tự động (vắng mặt, bounce...): lưu để có vết nhưng KHÔNG tính là khách quan tâm. */
    static final String AUTO_REPLY_SENDER = "inbound-auto";

    /**
     * WHY một UPDATE có mục tiêu thay vì lưu cả entity: điểm do webhook/thư đến tính lại ở nền; lưu entity sẽ ghi đè
     * cả giai đoạn và người phụ trách mà sales vừa đổi trong lúc đó.
     *
     * <p>Gọi trong transaction của người gọi. UPDATE xoá persistence context, nên mọi entity người gọi đang giữ bị tách
     * ra: lưu hay sửa chúng sau lệnh này sẽ hỏng. Vì vậy chỉ nhận id, không nhận entity, để không ai tưởng đưa entity
     * vào là an toàn. Flush các thay đổi chưa ghi TRƯỚC khi gọi (UPDATE tự flush) và nạp lại entity nếu cần sau đó.</p>
     */
    public int recompute(Integer id) {
        int score = breakdown(id).total();
        Integer before = contactRepository.scoreOf(id);
        contactRepository.updateScore(id, score, LocalDateTime.now());
        // Chỉ khi điểm VƯỢT ngưỡng ở lần tính này (trước dưới ngưỡng, nay đạt): nếu so "điểm >= ngưỡng" mỗi lần thì
        // khách bị hạ về LEAD bằng tay sẽ bị đẩy lại MQL ở lần tính tiếp theo. Cũng chỉ nâng từ LEAD, không đè SQL/CUSTOMER/DISQUALIFIED.
        if (before != null && before < mqlThreshold && score >= mqlThreshold) {
            contactRepository.raiseLifecycle(id, CrmLifecycle.MQL, CrmLifecycle.below(CrmLifecycle.MQL));
        }
        return score;
    }

    /**
     * Điểm tách theo nguồn, tính từ dữ liệu thư (cùng công thức với {@link #recompute} và {@link #recomputeAll}). Dùng cho
     * hồ sơ khách để sales thấy "vì sao 45 điểm": 3 câu đếm, nên chỉ gọi ở màn chi tiết, không ở danh sách.
     */
    public com.moovpark.moovparkbackend.dto.response.CrmResponses.ScoreBreakdown breakdown(Integer id) {
        int clicks = (int) messageRepository.countByContactIdAndDirectionAndClickedAtIsNotNull(id, CrmMessageDirection.OUT);
        int forms = (int) messageRepository.countByContactIdAndDirectionAndFromAddress(id, CrmMessageDirection.IN, FORM_SENDER);
        int replies = (int) (messageRepository.countByContactIdAndDirectionAndFromAddressNot(id, CrmMessageDirection.IN, FORM_SENDER)
                - messageRepository.countByContactIdAndDirectionAndFromAddress(id, CrmMessageDirection.IN, AUTO_REPLY_SENDER));
        return new com.moovpark.moovparkbackend.dto.response.CrmResponses.ScoreBreakdown(clicks, forms, replies,
                clicks * CLICK_POINTS, forms * FORM_POINTS, replies * REPLY_POINTS,
                clicks * CLICK_POINTS + forms * FORM_POINTS + replies * REPLY_POINTS);
    }

    /**
     * Tính lại điểm của MỌI khách bằng một câu UPDATE theo tập hợp, chỉ ghi dòng có điểm đổi, không đụng
     * {@code updated_at} (việc nền ban đêm không được xáo thứ tự danh sách của sales).
     *
     * <p>WHY có bản này ngoài {@link #recompute(Integer)}: webhook chỉ tính lại khi có mở/bấm, nên đổi trọng số (như
     * bỏ điểm mở thư) hay sửa tay dữ liệu thư làm điểm cũ lệch mãi. Tính từng khách thì mỗi người 3 câu COUNT; hàng chục
     * nghìn khách thì chạy quá lâu. Hằng số trọng số lấy từ cùng chỗ nên hai bản không lệch nhau (có test đối chiếu).</p>
     *
     * @return số khách bị đổi điểm
     */
    public int recomputeAll() {
        String sql = """
                UPDATE crm_contacts c SET score = s.new_score,
                    -- Cùng luật với recompute(): chỉ LEAD vừa vượt ngưỡng mới lên MQL (không đẩy lại người bị hạ tay).
                    lifecycle = CASE WHEN c.lifecycle = 'LEAD' AND c.score < %d AND s.new_score >= %d THEN 'MQL' ELSE c.lifecycle END
                FROM (
                    SELECT c2.id,
                           COALESCE(clicks.n, 0) * %d + COALESCE(forms.n, 0) * %d + COALESCE(replies.n, 0) * %d AS new_score
                    FROM crm_contacts c2
                    LEFT JOIN (SELECT contact_id, COUNT(*) AS n FROM crm_messages
                               WHERE direction = 'OUT' AND clicked_at IS NOT NULL GROUP BY contact_id) clicks ON clicks.contact_id = c2.id
                    LEFT JOIN (SELECT contact_id, COUNT(*) AS n FROM crm_messages
                               WHERE direction = 'IN' AND from_address = '%s' GROUP BY contact_id) forms ON forms.contact_id = c2.id
                    LEFT JOIN (SELECT contact_id, COUNT(*) AS n FROM crm_messages
                               WHERE direction = 'IN' AND from_address NOT IN ('%s', '%s') GROUP BY contact_id) replies ON replies.contact_id = c2.id
                ) s
                WHERE c.id = s.id AND c.score <> s.new_score
                """.formatted(mqlThreshold, mqlThreshold, CLICK_POINTS, FORM_POINTS, REPLY_POINTS, FORM_SENDER, FORM_SENDER, AUTO_REPLY_SENDER);
        return jdbcTemplate.update(sql);
    }
}
