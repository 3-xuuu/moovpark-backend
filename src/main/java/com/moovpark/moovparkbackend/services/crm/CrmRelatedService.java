package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.DuplicateMatch;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Related;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.RelatedItem;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Việc liên quan tới một khách (việc mở, ghi chú, thư gần đây) và tìm khách trùng theo email hoặc SĐT trước khi tạo mới.
 *
 * <p>Tìm trùng chỉ trả khách mà người hỏi XEM ĐƯỢC (theo phạm vi dữ liệu): nếu không, hỏi "email này có chưa" thành cách dò
 * khách của vùng khác. Khách ngoài phạm vi vẫn bị chặn trùng khi tạo thật (email là duy nhất) với thông báo chung.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmRelatedService {

    private static final int MAX_MATCHES = 5;

    private final JdbcTemplate jdbc;
    private final CrmContactRepository contactRepository;

    @Transactional(readOnly = true)
    public Related related(Integer contactId) {
        List<RelatedItem> tasks = jdbc.query("SELECT id, title, due_at FROM crm_tasks WHERE contact_id = ? AND done_at IS NULL "
                        + "ORDER BY due_at, id LIMIT 10",
                (rs, i) -> new RelatedItem("TASK", rs.getInt("id"), rs.getString("title"), rs.getTimestamp("due_at").toLocalDateTime()), contactId);
        List<RelatedItem> notes = jdbc.query("SELECT id, type, occurred_at FROM crm_notes WHERE contact_id = ? ORDER BY occurred_at DESC, id DESC LIMIT 5",
                (rs, i) -> new RelatedItem("NOTE", rs.getInt("id"), rs.getString("type"), rs.getTimestamp("occurred_at").toLocalDateTime()), contactId);
        List<RelatedItem> messages = jdbc.query("SELECT id, subject, COALESCE(sent_at, created_at) AS at FROM crm_messages WHERE contact_id = ? "
                        + "ORDER BY id DESC LIMIT 5",
                (rs, i) -> new RelatedItem("MESSAGE", rs.getInt("id"), rs.getString("subject"), rs.getTimestamp("at").toLocalDateTime()), contactId);
        return new Related(tasks, notes, messages);
    }

    @Transactional(readOnly = true)
    public List<DuplicateMatch> duplicates(CrmScope scope, String email, String phone, String country) {
        Map<Integer, String> matchedOn = new LinkedHashMap<>();
        if (email != null && !email.isBlank()) {
            try {
                contactRepository.findByEmail(CrmContactService.normalizeEmail(email)).ifPresent(c -> matchedOn.put(c.getId(), "EMAIL"));
            } catch (BusinessException invalid) {
                // Email chưa gõ xong hoặc sai dạng: không có gì để so, không phải lỗi của người hỏi.
            }
        }
        String hash = CrmContactService.phoneHash(phone, country);
        if (hash != null) {
            for (CrmContact c : contactRepository.findByPhoneHash(hash)) {
                matchedOn.merge(c.getId(), "PHONE", (old, add) -> old + "+" + add);
            }
        }
        if (matchedOn.isEmpty()) return List.of();
        Set<Integer> ids = matchedOn.keySet();
        Specification<CrmContact> spec = CrmContactSpecs.visibleTo(scope)
                .and((root, q, cb) -> root.get("id").in(ids)).and((root, q, cb) -> cb.isNull(root.get("erasedAt")));
        return contactRepository.findAll(spec).stream().limit(MAX_MATCHES)
                .map(c -> new DuplicateMatch(c.getId(), c.getCenterName(), c.getContactName(), CrmContactService.maskEmail(c.getEmail()),
                        matchedOn.get(c.getId()), c.getOwnerUserId())).toList();
    }
}
