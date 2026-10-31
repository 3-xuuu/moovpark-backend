package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.CampaignReport;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.Counts;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.DomainStat;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.HourPoint;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.LinkStat;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.Rates;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.ReasonCount;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.RecipientPage;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.RecipientRow;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Báo cáo một chiến dịch: tổng quan, lý do chưa nhận, theo domain, theo giờ, theo link, và danh sách từng người nhận.
 *
 * <p>WHY SQL thuần thay vì entity: báo cáo gom số trên hàng nghìn thư. Mỗi phần là MỘT câu SQL gom nhóm, nên số câu lệnh
 * cố định dù chiến dịch có 10 hay 5.000 người nhận (cùng nguyên tắc với thống kê danh sách chiến dịch).</p>
 *
 * <p>Email người nhận được che ({@code l***@domain}) ở mọi đầu ra, kể cả file CSV: email lưu mã hoá và báo cáo không
 * cần địa chỉ đầy đủ. Muốn xem đầy đủ thì mở hồ sơ khách và dùng nút "Hiện" có ghi nhật ký.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmCampaignReportService {

    /** Giới hạn dòng một lần tải CSV. Chiến dịch tối đa 5.000 người nhận nên đủ cho cả người bị loại ở mức thường gặp. */
    public static final int CSV_MAX_ROWS = 25_000;
    static final int MAX_PAGE_SIZE = 100;
    private static final int HOURS_SHOWN = 72;
    private static final int TOP_DOMAINS = 10;
    private static final int TOP_LINKS = 20;

    /** Điều kiện "đã sent": thư đã rời hệ thống. */
    private static final String COND_SENT = "m.status IN ('SENT','DELIVERED','BOUNCED','COMPLAINED')";
    /**
     * Điều kiện "đã nhận": máy chủ nhận xác nhận. Thư bị khiếu nại thì chắc chắn đã tới.
     *
     * <p>{@code delivered_at} được giữ khi thư bounce trễ (email.delivered rồi mới email.bounced), nên phải loại BOUNCED/FAILED:
     * nếu không một thư bị đếm cả "đã nhận" lẫn "bounce", hai tab chồng nhau và tỷ lệ nhận bị phồng.</p>
     */
    private static final String COND_RECEIVED =
            "(m.status IN ('DELIVERED','COMPLAINED') OR (m.delivered_at IS NOT NULL AND m.status NOT IN ('BOUNCED','FAILED')))";

    private final NamedParameterJdbcTemplate jdbc;
    private final CrmCampaignRepository campaignRepository;
    private final CrmContactRepository contactRepository;
    private final CrmAuditService auditService;
    private final CrmRecipientDomainBackfill domainBackfill;

    // ───────────────────────── báo cáo tổng ─────────────────────────

    @Transactional(readOnly = true)
    public CampaignReport report(Integer campaignId) {
        CrmCampaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chiến dịch " + campaignId));
        // Chiến dịch tạo trước khi ghi recipient_domain: điền một lần để bảng theo domain không gom hết vào "không rõ".
        domainBackfill.fillFor(campaignId);
        var p = new MapSqlParameterSource("cid", campaignId);

        Counts counts = jdbc.queryForObject("""
                SELECT COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE m.status = 'QUEUED') AS queued,
                       COUNT(*) FILTER (WHERE %s) AS sent,
                       COUNT(*) FILTER (WHERE %s) AS received,
                       COUNT(*) FILTER (WHERE m.status = 'SENT' AND m.delayed_at IS NOT NULL) AS delayed,
                       COUNT(*) FILTER (WHERE m.status = 'BOUNCED') AS bounced,
                       COUNT(*) FILTER (WHERE m.status = 'COMPLAINED') AS complained,
                       COUNT(*) FILTER (WHERE m.status = 'FAILED') AS failed,
                       COUNT(*) FILTER (WHERE m.opened_at IS NOT NULL) AS opened,
                       COUNT(*) FILTER (WHERE m.clicked_at IS NOT NULL) AS clicked,
                       COUNT(*) FILTER (WHERE m.replied_at IS NOT NULL) AS replied,
                       COUNT(*) FILTER (WHERE m.unsubscribed_at IS NOT NULL) AS unsubscribed
                FROM crm_messages m WHERE m.campaign_id = :cid
                """.formatted(COND_SENT, COND_RECEIVED), p, (rs, i) -> new Counts(
                campaign.getMatchingCount() == null ? null : campaign.getMatchingCount().longValue(),
                campaign.getExcludedCount() == null ? null : campaign.getExcludedCount().longValue(),
                rs.getLong("total"), rs.getLong("queued"), rs.getLong("sent"), rs.getLong("received"),
                rs.getLong("delayed"), rs.getLong("bounced"), rs.getLong("complained"), rs.getLong("failed"),
                rs.getLong("opened"), rs.getLong("clicked"), rs.getLong("replied"), rs.getLong("unsubscribed")));

        // Thư bounce/lỗi theo lý do. failure_code là mã của outbox (thư chưa từng rời hệ thống), reason_code là của webhook.
        List<ReasonCount> notReceived = jdbc.query("""
                SELECT COALESCE(m.reason_code, m.failure_code, 'UNKNOWN') AS reason, COUNT(*) AS n
                FROM crm_messages m
                WHERE m.campaign_id = :cid AND m.status IN ('BOUNCED','FAILED')
                GROUP BY 1 ORDER BY n DESC, reason
                """, p, (rs, i) -> new ReasonCount(rs.getString("reason"), rs.getLong("n")));

        List<ReasonCount> excluded = jdbc.query("""
                SELECT x.reason_code AS reason, COUNT(*) AS n FROM crm_campaign_exclusions x
                WHERE x.campaign_id = :cid GROUP BY 1 ORDER BY n DESC, reason
                """, p, (rs, i) -> new ReasonCount(rs.getString("reason"), rs.getLong("n")));

        List<DomainStat> domains = jdbc.query("""
                SELECT COALESCE(m.recipient_domain, '') AS domain, COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE %s) AS received,
                       COUNT(*) FILTER (WHERE m.status = 'BOUNCED') AS bounced
                FROM crm_messages m WHERE m.campaign_id = :cid
                GROUP BY 1 ORDER BY total DESC, domain LIMIT %d
                """.formatted(COND_RECEIVED, TOP_DOMAINS), p, (rs, i) -> new DomainStat(rs.getString("domain"),
                rs.getLong("total"), rs.getLong("received"), rs.getLong("bounced")));

        List<LinkStat> links = jdbc.query("""
                SELECT c.url AS url, COUNT(*) AS clicks, COUNT(DISTINCT c.message_id) AS uniq
                FROM crm_message_clicks c JOIN crm_messages m ON m.id = c.message_id
                WHERE m.campaign_id = :cid AND NOT c.is_unsubscribe
                GROUP BY c.url ORDER BY clicks DESC, url LIMIT %d
                """.formatted(TOP_LINKS), p, (rs, i) -> new LinkStat(rs.getString("url"), rs.getLong("clicks"), rs.getLong("uniq")));

        return new CampaignReport(campaign.getId(), campaign.getName(), campaign.getStatus(), campaign.getTemplateId(),
                campaign.getQueuedAt(), campaign.getStartedAt(), campaign.getCompletedAt(),
                counts, rates(counts), notReceived, excluded, domains, hourly(p), links);
    }

    static Rates rates(Counts c) {
        return new Rates(ratio(c.received(), c.sent()), ratio(c.bounced(), c.sent()),
                ratio(c.opened(), c.received()), ratio(c.clicked(), c.received()), ratio(c.replied(), c.received()),
                ratio(c.complained(), c.received()), ratio(c.unsubscribed(), c.received()));
    }

    private static Double ratio(long part, long whole) {
        return whole <= 0 ? null : (double) part / (double) whole;
    }

    /** Lượt mở và bấm link theo giờ, trong {@value #HOURS_SHOWN} giờ đầu kể từ thư đầu tiên được gửi. */
    private List<HourPoint> hourly(MapSqlParameterSource p) {
        LocalDateTime start = jdbc.queryForObject("SELECT MIN(m.sent_at) FROM crm_messages m WHERE m.campaign_id = :cid",
                p, (rs, i) -> time(rs, 1));
        if (start == null) return List.of();
        LocalDateTime from = start.truncatedTo(java.time.temporal.ChronoUnit.HOURS);
        var range = new MapSqlParameterSource("cid", p.getValue("cid")).addValue("from", Timestamp.valueOf(from))
                .addValue("to", Timestamp.valueOf(from.plus(Duration.ofHours(HOURS_SHOWN))));

        Map<LocalDateTime, long[]> byHour = new java.util.TreeMap<>();
        jdbc.query("""
                SELECT date_trunc('hour', m.opened_at) AS h, COUNT(*) AS n FROM crm_messages m
                WHERE m.campaign_id = :cid AND m.opened_at >= :from AND m.opened_at < :to GROUP BY 1
                """, range, rs -> { byHour.computeIfAbsent(time(rs, "h"), k -> new long[2])[0] = rs.getLong("n"); });
        jdbc.query("""
                SELECT date_trunc('hour', c.clicked_at) AS h, COUNT(*) AS n
                FROM crm_message_clicks c JOIN crm_messages m ON m.id = c.message_id
                WHERE m.campaign_id = :cid AND NOT c.is_unsubscribe AND c.clicked_at >= :from AND c.clicked_at < :to GROUP BY 1
                """, range, rs -> { byHour.computeIfAbsent(time(rs, "h"), k -> new long[2])[1] = rs.getLong("n"); });
        return byHour.entrySet().stream().map(e -> new HourPoint(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();
    }

    // ───────────────────────── danh sách người nhận ─────────────────────────

    /** Trạng thái lọc của danh sách người nhận. EXCLUDED đọc từ bảng khách bị loại, các trạng thái khác đọc từ thư. */
    public enum RecipientStatus {
        ALL(null), QUEUED("m.status = 'QUEUED'"), SENT(COND_SENT), RECEIVED(COND_RECEIVED),
        DELAYED("(m.status = 'SENT' AND m.delayed_at IS NOT NULL)"),
        NOT_RECEIVED("m.status IN ('BOUNCED','FAILED')"),
        OPENED("m.opened_at IS NOT NULL"), CLICKED("m.clicked_at IS NOT NULL"), REPLIED("m.replied_at IS NOT NULL"),
        BOUNCED("m.status = 'BOUNCED'"), COMPLAINED("m.status = 'COMPLAINED'"), FAILED("m.status = 'FAILED'"),
        UNSUBSCRIBED("m.unsubscribed_at IS NOT NULL"), EXCLUDED(null);

        private final String condition;

        RecipientStatus(String condition) {
            this.condition = condition;
        }
    }

    /** Không có phạm vi: dành cho test. Controller phải truyền phạm vi của người dùng. */
    @Transactional(readOnly = true)
    RecipientPage recipients(Integer campaignId, RecipientStatus status, String reason, String domain, String q,
                             int page, int size) {
        return recipients(campaignId, status, reason, domain, q, page, size, CrmScope.global(null));
    }

    /**
     * @param scope chỉ trả người nhận mà người xem được thấy (cùng điều kiện với danh sách khách): sales mở báo cáo chiến
     *              dịch không được đọc tên khách của vùng khác qua đường này.
     */
    @Transactional(readOnly = true)
    public RecipientPage recipients(Integer campaignId, RecipientStatus status, String reason, String domain, String q,
                                    int page, int size, CrmScope scope) {
        requireCampaign(campaignId);
        domainBackfill.fillFor(campaignId);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        return fetchRecipients(campaignId, status, reason, domain, q, safePage * safeSize, safeSize, safePage, safeSize, scope);
    }

    /** Toàn bộ danh sách khớp bộ lọc (tối đa {@link #CSV_MAX_ROWS}) cho file CSV. */
    @Transactional(readOnly = true)
    List<RecipientRow> recipientsForExport(Integer campaignId, RecipientStatus status, String reason, String domain, String q) {
        return recipientsForExport(campaignId, status, reason, domain, q, CrmScope.global(null));
    }

    @Transactional(readOnly = true)
    public List<RecipientRow> recipientsForExport(Integer campaignId, RecipientStatus status, String reason, String domain, String q,
                                                  CrmScope scope) {
        requireCampaign(campaignId);
        domainBackfill.fillFor(campaignId);
        return fetchRecipients(campaignId, status, reason, domain, q, 0, CSV_MAX_ROWS, 0, CSV_MAX_ROWS, scope).items();
    }

    private RecipientPage fetchRecipients(Integer campaignId, RecipientStatus status, String reason, String domain, String q,
                                          int offset, int limit, int page, int size, CrmScope scope) {
        var p = new MapSqlParameterSource("cid", campaignId).addValue("limit", limit).addValue("offset", offset);
        String search = blankToNull(q);
        if (search != null) p.addValue("q", "%" + escapeLike(search.toLowerCase(Locale.ROOT)) + "%");

        if (status == RecipientStatus.EXCLUDED) return fetchExcluded(p, reason, domain, search != null, page, size, scope);

        StringBuilder where = new StringBuilder(" WHERE m.campaign_id = :cid");
        if (status.condition != null) where.append(" AND ").append(status.condition);
        if (blankToNull(reason) != null) {
            where.append(" AND COALESCE(m.reason_code, m.failure_code, 'UNKNOWN') = :reason");
            p.addValue("reason", reason.trim());
        }
        if (blankToNull(domain) != null) {
            where.append(" AND m.recipient_domain = :domain");
            p.addValue("domain", domain.trim().toLowerCase(Locale.ROOT));
        }
        if (search != null) where.append(" AND (lower(c.center_name) LIKE :q ESCAPE '\\' OR lower(c.contact_name) LIKE :q ESCAPE '\\')");
        where.append(scopeClause(scope, p, "c"));

        String from = " FROM crm_messages m JOIN crm_contacts c ON c.id = m.contact_id" + where;
        long total = jdbc.queryForObject("SELECT COUNT(*)" + from, p, Long.class);
        List<RawRow> rows = jdbc.query("""
                SELECT m.id AS message_id, m.contact_id, c.center_name, c.contact_name, m.status,
                       COALESCE(m.reason_code, m.failure_code) AS reason, COALESCE(m.provider_detail, m.last_error) AS detail,
                       m.recipient_domain, m.sent_at, m.delivered_at, m.delayed_at, m.opened_at, m.clicked_at,
                       m.replied_at, m.unsubscribed_at
                """ + from + " ORDER BY m.id LIMIT :limit OFFSET :offset", p, (rs, i) -> new RawRow(
                rs.getInt("message_id"), rs.getInt("contact_id"), rs.getString("center_name"), rs.getString("contact_name"),
                rs.getString("status"), rs.getString("reason"), rs.getString("detail"), rs.getString("recipient_domain"),
                time(rs, "sent_at"), time(rs, "delivered_at"), time(rs, "delayed_at"), time(rs, "opened_at"),
                time(rs, "clicked_at"), time(rs, "replied_at"), time(rs, "unsubscribed_at")));

        Map<Integer, String> emails = maskedEmails(rows.stream().map(RawRow::contactId).toList());
        List<RecipientRow> items = rows.stream().map(r -> new RecipientRow(r.contactId(), r.messageId(), r.centerName(),
                r.contactName(), emails.get(r.contactId()), r.status(), r.reason(), r.detail(), r.domain(), r.sentAt(),
                r.deliveredAt(), r.delayedAt(), r.openedAt(), r.clickedAt(), r.repliedAt(), r.unsubscribedAt())).toList();
        return new RecipientPage(items, page, size, total);
    }

    private RecipientPage fetchExcluded(MapSqlParameterSource p, String reason, String domain, boolean hasSearch, int page, int size,
                                        CrmScope scope) {
        StringBuilder where = new StringBuilder(" WHERE x.campaign_id = :cid");
        if (blankToNull(reason) != null) {
            where.append(" AND x.reason_code = :reason");
            p.addValue("reason", reason.trim());
        }
        if (blankToNull(domain) != null) {
            where.append(" AND x.recipient_domain = :domain");
            p.addValue("domain", domain.trim().toLowerCase(Locale.ROOT));
        }
        if (hasSearch) where.append(" AND (lower(c.center_name) LIKE :q ESCAPE '\\' OR lower(c.contact_name) LIKE :q ESCAPE '\\')");
        where.append(scopeClause(scope, p, "c"));
        String from = " FROM crm_campaign_exclusions x JOIN crm_contacts c ON c.id = x.contact_id" + where;
        long total = jdbc.queryForObject("SELECT COUNT(*)" + from, p, Long.class);
        record Raw(int contactId, String centerName, String contactName, String reason, String domain) {}
        List<Raw> rows = jdbc.query("SELECT x.contact_id, c.center_name, c.contact_name, x.reason_code, x.recipient_domain" + from
                        + " ORDER BY x.contact_id LIMIT :limit OFFSET :offset", p,
                (rs, i) -> new Raw(rs.getInt("contact_id"), rs.getString("center_name"), rs.getString("contact_name"),
                        rs.getString("reason_code"), rs.getString("recipient_domain")));
        Map<Integer, String> emails = maskedEmails(rows.stream().map(Raw::contactId).toList());
        List<RecipientRow> items = rows.stream().map(r -> new RecipientRow(r.contactId(), null, r.centerName(), r.contactName(),
                emails.get(r.contactId()), "EXCLUDED", r.reason(), null, r.domain(), null, null, null, null, null, null, null)).toList();
        return new RecipientPage(items, page, size, total);
    }

    /**
     * Điều kiện SQL tương đương {@code CrmContactSpecs.visibleTo}: nước mình phụ trách, khách của mình, hoặc chưa gán trong kho
     * vùng của mình. WHY viết lại bằng SQL thay vì dùng Specification: báo cáo là SQL gom nhóm, không đi qua entity.
     * Hai nơi phải luôn khớp nhau; {@code CrmScopeIT} so sánh kết quả của cả hai.
     *
     * @param alias bí danh của bảng {@code crm_contacts} trong câu truy vấn
     */
    static String scopeClause(CrmScope scope, MapSqlParameterSource p, String alias) {
        if (scope == null) return " AND FALSE";
        if (scope.isGlobal()) return "";
        List<String> any = new ArrayList<>();
        if (!scope.countries().isEmpty()) {
            any.add(alias + ".country IN (:scCountries)");
            p.addValue("scCountries", scope.countries());
        }
        if (scope.userId() != null) {
            any.add(alias + ".owner_user_id = :scUser");
            p.addValue("scUser", scope.userId());
        }
        List<String> covered = new ArrayList<>();
        int i = 0;
        for (CrmScope.Coverage cov : scope.coverage()) {
            String country = "scCovCountry" + i;
            p.addValue(country, cov.country());
            if (cov.subdivisionCode() == null) {
                covered.add(alias + ".country = :" + country);
            } else {
                String sub = "scCovSub" + i;
                p.addValue(sub, cov.subdivisionCode());
                covered.add("(" + alias + ".country = :" + country + " AND " + alias + ".subdivision_code = :" + sub + ")");
            }
            i++;
        }
        if (!covered.isEmpty()) {
            any.add("(" + alias + ".owner_user_id IS NULL AND (" + String.join(" OR ", covered) + "))");
        }
        return any.isEmpty() ? " AND FALSE" : " AND (" + String.join(" OR ", any) + ")";
    }

    /** Email đã che của các khách, trong MỘT câu truy vấn (email mã hoá nên không lấy được bằng SQL thuần). */
    private Map<Integer, String> maskedEmails(List<Integer> contactIds) {
        if (contactIds.isEmpty()) return Map.of();
        return contactRepository.findAllById(contactIds).stream()
                .collect(Collectors.toMap(CrmContact::getId, c -> CrmContactService.maskEmail(c.getEmail()), (a, b) -> a));
    }

    private void requireCampaign(Integer id) {
        if (!campaignRepository.existsById(id)) throw new ResourceNotFoundException("Không tìm thấy chiến dịch " + id);
    }

    // ───────────────────────── CSV ─────────────────────────

    /**
     * Xuất CSV theo bộ lọc hiện tại và ghi nhật ký {@code CONTACTS_EXPORT} CÙNG transaction: không ghi được thì không xuất.
     * Danh sách người nhận là dữ liệu cá nhân (dù email đã che), nên mọi lần tải đều phải truy ra được ai tải, lúc nào.
     */
    @Transactional
    String exportCsv(Integer campaignId, RecipientStatus status, String reason, String domain, String q, Integer actorUserId) {
        return exportCsv(campaignId, status, reason, domain, q, actorUserId, CrmScope.global(actorUserId));
    }

    @Transactional
    public String exportCsv(Integer campaignId, RecipientStatus status, String reason, String domain, String q, Integer actorUserId,
                            CrmScope scope) {
        List<RecipientRow> rows = recipientsForExport(campaignId, status, reason, domain, q, scope);
        auditService.record(CrmAuditService.CONTACTS_EXPORT, actorUserId, null, campaignId,
                Map.of("rows", rows.size(), "status", status.name(), "scope", "campaign_recipients"));
        return toCsv(rows);
    }

    /**
     * File CSV danh sách người nhận. Email đã che. Ô bắt đầu bằng {@code = + - @} được chèn dấu nháy để Excel không hiểu
     * là công thức (CSV injection: tên trung tâm do người ngoài nhập qua form liên hệ).
     */
    public String toCsv(List<RecipientRow> rows) {
        StringBuilder sb = new StringBuilder("﻿");
        sb.append("contact_id,center,contact,email_masked,status,reason,detail,domain,sent_at,delivered_at,opened_at,clicked_at,replied_at,unsubscribed_at\r\n");
        for (RecipientRow r : rows) {
            List<String> cells = new ArrayList<>();
            cells.add(String.valueOf(r.contactId()));
            cells.add(r.centerName());
            cells.add(r.contactName());
            cells.add(r.emailMasked());
            cells.add(r.status());
            cells.add(r.reasonCode());
            cells.add(r.detail());
            cells.add(r.domain());
            for (LocalDateTime t : new LocalDateTime[]{r.sentAt(), r.deliveredAt(), r.openedAt(), r.clickedAt(), r.repliedAt(), r.unsubscribedAt()}) {
                cells.add(t == null ? null : t.toString());
            }
            sb.append(cells.stream().map(CrmCampaignReportService::csvCell).collect(Collectors.joining(","))).append("\r\n");
        }
        return sb.toString();
    }

    static String csvCell(String value) {
        if (value == null) return "";
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    // ───────────────────────── tiện ích ─────────────────────────

    private record RawRow(int messageId, int contactId, String centerName, String contactName, String status, String reason,
                          String detail, String domain, LocalDateTime sentAt, LocalDateTime deliveredAt,
                          LocalDateTime delayedAt, LocalDateTime openedAt, LocalDateTime clickedAt,
                          LocalDateTime repliedAt, LocalDateTime unsubscribedAt) {}

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp t = rs.getTimestamp(column);
        return t == null ? null : t.toLocalDateTime();
    }

    private static LocalDateTime time(ResultSet rs, int column) throws SQLException {
        Timestamp t = rs.getTimestamp(column);
        return t == null ? null : t.toLocalDateTime();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** Dùng trong test: gom mã lý do về map để so sánh. */
    static Map<String, Long> asMap(List<ReasonCount> reasons) {
        return reasons.stream().collect(Collectors.toMap(ReasonCount::reason, ReasonCount::count, Long::sum));
    }
}
