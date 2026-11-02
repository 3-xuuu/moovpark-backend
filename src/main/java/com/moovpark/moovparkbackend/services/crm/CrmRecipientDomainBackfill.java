package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Điền {@code crm_messages.recipient_domain} cho thư của chiến dịch tạo TRƯỚC khi cột này được ghi lúc xếp hàng.
 *
 * <p>WHY không backfill trong migration: email lưu mã hoá, SQL không đọc được domain. Nên điền theo yêu cầu, lần đầu mở
 * báo cáo của chiến dịch cũ: giải mã email của khách rồi cập nhật hàng loạt. Từ lần sau không còn dòng thiếu nên không tốn gì.</p>
 *
 * <p>Domain lấy từ email HIỆN TẠI của khách; nếu khách đã đổi email sau khi gửi thì lệch, nhưng gần đúng hơn là không có.</p>
 *
 * <p>WHY REQUIRES_NEW: báo cáo chạy trong transaction chỉ đọc; ghi vào đó sẽ bị Postgres từ chối.</p>
 */
@Component
@RequiredArgsConstructor
class CrmRecipientDomainBackfill {

    private static final String MISSING = """
            SELECT m.id AS message_id, m.contact_id FROM crm_messages m
            WHERE m.campaign_id = :cid AND m.recipient_domain IS NULL
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final CrmContactRepository contactRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void fillFor(Integer campaignId) {
        var p = new MapSqlParameterSource("cid", campaignId);
        record Row(int messageId, int contactId) {}
        List<Row> rows = jdbc.query(MISSING, p, (rs, i) -> new Row(rs.getInt("message_id"), rs.getInt("contact_id")));
        if (rows.isEmpty()) return;

        Map<Integer, String> domains = contactRepository.findAllById(rows.stream().map(Row::contactId).distinct().toList()).stream()
                .filter(c -> CrmContactService.domainOf(c.getEmail()) != null)
                .collect(Collectors.toMap(CrmContact::getId, c -> CrmContactService.domainOf(c.getEmail()), (a, b) -> a));
        var updates = rows.stream().filter(r -> domains.containsKey(r.contactId())).toList();
        if (updates.isEmpty()) return;
        jdbc.getJdbcOperations().batchUpdate("UPDATE crm_messages SET recipient_domain = ? WHERE id = ? AND recipient_domain IS NULL",
                updates, 500, (ps, r) -> {
                    ps.setString(1, domains.get(r.contactId()));
                    ps.setInt(2, r.messageId());
                });
    }
}
