package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LifecycleCount;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.StageTouch;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Truy vấn SQL thuần cho báo cáo 3 tầng. Nhận {@link CrmScope} + {@link ReportWindow} + {@link Filter} đã chuẩn hoá; không
 * tự quyết định phạm vi hay kỳ.
 *
 * <p>WHY NamedParameterJdbcTemplate: báo cáo gom số trên hàng trăm nghìn dòng, không cần nạp entity. Mỗi chỉ số là một câu
 * gom nhóm; số câu SQL cố định, không phụ thuộc số dòng (cùng nguyên tắc với báo cáo chiến dịch). Mọi bảng đi qua
 * {@link CrmScopeSql} nên ba tầng chỉ khác nhau ở phạm vi, không có nhánh "quên lọc".</p>
 */
@Component
@RequiredArgsConstructor
public class CrmReportQueries {

    private final NamedParameterJdbcTemplate jdbc;

    /** Bộ lọc tuỳ chọn của báo cáo. {@code country} đã chuẩn hoá ISO-2, null = mọi nước. */
    public record Filter(Integer ownerId, String country) {

        public static Filter of(Integer ownerId, String country) {
            if (country == null || country.isBlank()) return new Filter(ownerId, null);
            String cc = CrmCountries.normalize(country);
            if (cc == null) {
                throw new BusinessException("CRM_FILTER_INVALID", "Nước không hợp lệ: " + country);
            }
            return new Filter(ownerId, cc);
        }
    }

    /** Một dòng gom theo giai đoạn + loại tiền. */
    public record StageValue(String stage, String currency, long count, BigDecimal amount) {
    }

    /** Một dòng gom theo loại tiền của dòng chảy deal trong kỳ. */
    public record FlowCurrency(String currency, long created, long won, long lost, BigDecimal createdValue,
                               BigDecimal wonValue, BigDecimal lostValue, Double averageCycleDays) {
    }

    /** Toàn bộ số liệu hoạt động trong MỘT câu SQL (GROUPING SETS: tổng, theo người, theo nhóm thời gian). */
    public record ActivityRaw(Map<String, Long> totals, Map<Integer, Map<String, Long>> byOwner,
                              Map<Integer, String> names, Map<LocalDate, Map<String, Long>> series) {
    }

    public record SlaRaw(long sample, long met, long breached, Double p50Minutes, Double p90Minutes, long running,
                         long overdue) {
    }

    public record SlaGroupRaw(String key, String label, long sample, long met, long breached, Double p50Minutes,
                              Double p90Minutes) {
    }

    public record ReplyRaw(long sample, Double p50Minutes, Double p90Minutes) {
    }

    /**
     * Tỷ lệ trả lời: khách VỪA có thư đi VỪA có thư đến / khách có thư đi. Tử là tập con của mẫu nên rate luôn ≤ 1.
     */
    public record ContactReplyCounts(long repliedContacts, long outboundContacts) {
    }

    /** Số liệu thô của một nhóm thư chiến dịch. */
    public record CampaignCountsRaw(long campaigns, long sent, long delivered, long opened, long clicked, long replied,
                                    long bounced, long complained, long unsubscribed) {
    }

    public record CampaignCountryRaw(String country, CampaignCountsRaw counts) {
    }

    public record CampaignTopRaw(Integer campaignId, String name, String status, String country,
                                 CampaignCountsRaw counts) {
    }

    public record CampaignPointRaw(LocalDate bucket, CampaignCountsRaw counts) {
    }

    /** Deal LOST gom theo loại tiền để service cộng tiền và lấy trung bình có trọng số. */
    public record LostTotalRaw(String currency, long deals, BigDecimal value, Double averageDays) {
    }

    public record LostReasonRaw(String reasonCode, String currency, long deals, BigDecimal value,
                                Double averageDays) {
    }

    public record LostGroupRaw(String key, String label, String currency, long deals, BigDecimal value,
                               Double averageDays) {
    }

    public record QuotePendingRaw(String currency, long pendingL1, long pendingL2, BigDecimal value) {
    }

    public record QuoteFlowRaw(long created, long sent, long accepted) {
    }

    public record QuoteApprovalRaw(long sample, Double p50Hours, Double p90Hours) {
    }

    // ───────────────────────── pipeline ─────────────────────────

    /** Ảnh chụp deal đang mở, gom theo giai đoạn + loại tiền (kỳ không áp dụng cho snapshot). */
    public List<StageValue> pipelineOpen(CrmScope scope, Filter f) {
        var p = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE d.stage IN ('NEW','CONTACTED','DEMO','PROPOSAL')");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        return jdbc.query("""
                SELECT d.stage, d.currency, count(*) AS n, sum(d.value) AS amount
                FROM crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id
                """ + where + " GROUP BY d.stage, d.currency", p, (rs, i) -> new StageValue(
                rs.getString("stage"), rs.getString("currency"), rs.getLong("n"), rs.getBigDecimal("amount")));
    }

    /** Dòng chảy trong kỳ, gom theo loại tiền; service cộng các dòng lại (mỗi deal chỉ một loại tiền). */
    public List<FlowCurrency> pipelineFlow(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        // Chỉ quét deal tạo mới hoặc đóng trong kỳ: V133 có index (created_at, id) và (closed_at, stage) để
        // câu này không thành full scan khi phạm vi GLOBAL.
        StringBuilder where = new StringBuilder(" WHERE ((d.created_at >= :from AND d.created_at < :to)"
                + " OR (d.closed_at >= :from AND d.closed_at < :to))");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        return jdbc.query("""
                SELECT d.currency,
                       count(*) FILTER (WHERE d.created_at >= :from AND d.created_at < :to) AS created,
                       count(*) FILTER (WHERE d.stage = 'WON' AND d.closed_at >= :from AND d.closed_at < :to) AS won,
                       count(*) FILTER (WHERE d.stage = 'LOST' AND d.closed_at >= :from AND d.closed_at < :to) AS lost,
                       COALESCE(sum(d.value) FILTER (WHERE d.created_at >= :from AND d.created_at < :to), 0) AS created_value,
                       -- won_value: giá trị chụp lúc chốt (V144); deal WON trước V144 đã được điền từ value.
                       COALESCE(sum(COALESCE(d.won_value, d.value)) FILTER (WHERE d.stage = 'WON' AND d.closed_at >= :from AND d.closed_at < :to), 0) AS won_value,
                       COALESCE(sum(d.value) FILTER (WHERE d.stage = 'LOST' AND d.closed_at >= :from AND d.closed_at < :to), 0) AS lost_value,
                       avg(extract(epoch FROM (d.closed_at - d.created_at)) / 86400.0)
                           FILTER (WHERE d.stage IN ('WON','LOST') AND d.closed_at >= :from AND d.closed_at < :to) AS avg_days
                FROM crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id
                """ + where + " GROUP BY d.currency", p, (rs, i) -> new FlowCurrency(
                rs.getString("currency"), rs.getLong("created"), rs.getLong("won"), rs.getLong("lost"),
                rs.getBigDecimal("created_value"), rs.getBigDecimal("won_value"), rs.getBigDecimal("lost_value"),
                dbl(rs, "avg_days")));
    }

    // ───────────────────────── đội (màn Đội của tôi) ─────────────────────────

    /**
     * Theo từng sales và loại tiền: deal đang mở (ảnh chụp hiện tại), deal WON/LOST và doanh thu chốt trong kỳ. Một câu cho
     * cả đội (GROUP BY), số truy vấn không tăng theo số sales.
     */
    public List<OwnerDeals> dealsByOwner(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(" WHERE d.owner_user_id IS NOT NULL AND (d.stage NOT IN ('WON','LOST')"
                + " OR (d.closed_at >= :from AND d.closed_at < :to))");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        return jdbc.query("""
                SELECT d.owner_user_id, d.currency,
                       count(*) FILTER (WHERE d.stage NOT IN ('WON','LOST')) AS open_deals,
                       COALESCE(sum(d.value) FILTER (WHERE d.stage NOT IN ('WON','LOST')), 0) AS open_value,
                       count(*) FILTER (WHERE d.stage = 'WON') AS won,
                       count(*) FILTER (WHERE d.stage = 'LOST') AS lost,
                       COALESCE(sum(COALESCE(d.won_value, d.value)) FILTER (WHERE d.stage = 'WON'), 0) AS won_value
                FROM crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id
                """ + where + " GROUP BY d.owner_user_id, d.currency", p, (rs, i) -> new OwnerDeals(
                rs.getInt("owner_user_id"), rs.getString("currency"), rs.getLong("open_deals"), rs.getBigDecimal("open_value"),
                rs.getLong("won"), rs.getLong("lost"), rs.getBigDecimal("won_value")));
    }

    public record OwnerDeals(Integer ownerId, String currency, long openDeals, BigDecimal openValue, long won, long lost,
                             BigDecimal wonValue) {
    }

    /**
     * Ảnh chụp hiện tại theo từng sales: lead chờ nhận, lead quá hạn nhận, khách ngâm (cùng định nghĩa với
     * {@link #activitySnapshot}) và việc quá hạn. Hai câu GROUP BY, không phụ thuộc số sales.
     */
    public List<OwnerSnapshot> snapshotByOwner(CrmScope scope, Filter f, int staleDays, LocalDateTime now) {
        var p = new MapSqlParameterSource("now", Timestamp.valueOf(now))
                .addValue("staleCutoff", Timestamp.valueOf(now.minusDays(staleDays)));
        StringBuilder where = new StringBuilder(" WHERE c.erased_at IS NULL AND c.owner_user_id IS NOT NULL");
        appendFilter(where, p, "c.owner_user_id", "c.country", f);
        where.append(CrmScopeSql.contacts(scope, p, "c"));
        Map<Integer, long[]> byOwner = new java.util.LinkedHashMap<>();
        jdbc.query("""
                SELECT c.owner_user_id,
                       count(*) FILTER (WHERE c.assignment_status = 'PENDING') AS pending,
                       count(*) FILTER (WHERE c.assignment_status = 'PENDING' AND c.accept_expires_at < :now) AS overdue,
                       count(*) FILTER (WHERE COALESCE(c.assignment_status, 'ACCEPTED') = 'ACCEPTED'
                           AND c.stage NOT IN ('WON','LOST')
                           AND COALESCE(c.last_activity_at, c.owner_assigned_at, c.created_at) < :staleCutoff) AS stale
                FROM crm_contacts c
                """ + where + " GROUP BY c.owner_user_id", p, rs -> {
            byOwner.put(rs.getInt("owner_user_id"), new long[]{rs.getLong("pending"), rs.getLong("overdue"), rs.getLong("stale"), 0});
        });
        // Việc quá hạn đếm theo người được giao việc, chỉ trên khách trong phạm vi (cùng điều kiện như trên).
        var tp = new MapSqlParameterSource("now", Timestamp.valueOf(now));
        StringBuilder tw = new StringBuilder(" WHERE t.done_at IS NULL AND t.due_at < :now AND c.erased_at IS NULL");
        appendFilter(tw, tp, "t.assignee_user_id", "c.country", f);
        tw.append(CrmScopeSql.contacts(scope, tp, "c"));
        jdbc.query("""
                SELECT t.assignee_user_id, count(*) AS overdue_tasks
                FROM crm_tasks t JOIN crm_contacts c ON c.id = t.contact_id
                """ + tw + " GROUP BY t.assignee_user_id", tp, rs -> {
            byOwner.computeIfAbsent(rs.getInt("assignee_user_id"), k -> new long[4])[3] = rs.getLong("overdue_tasks");
        });
        List<OwnerSnapshot> out = new ArrayList<>();
        byOwner.forEach((id, v) -> out.add(new OwnerSnapshot(id, v[0], v[1], v[2], v[3])));
        return out;
    }

    public record OwnerSnapshot(Integer ownerId, long pendingLeads, long overdueLeads, long staleLeads, long overdueTasks) {
    }

    // ───────────────────────── funnel ─────────────────────────

    public long funnelCohortSize(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(" WHERE d.created_at >= :from AND d.created_at < :to");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        Long n = jdbc.queryForObject("SELECT count(*) FROM crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id"
                + where, p, Long.class);
        return n == null ? 0 : n;
    }

    /**
     * Số deal của cohort đã CHẠM từng giai đoạn: hợp lịch sử {@code crm_deal_stage_events} với giai đoạn hiện tại (deal
     * backfill hoặc thiếu sự kiện vẫn được tính). Dùng UNION (không ALL) để một deal không đếm hai lần trong cùng giai đoạn.
     */
    public List<StageTouch> funnelTouches(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(" WHERE d.created_at >= :from AND d.created_at < :to");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        return jdbc.query("""
                WITH cohort AS (
                    SELECT d.id, d.stage FROM crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id
                """ + where + """
                ), touched AS (
                    SELECT id, stage FROM cohort
                    -- Mọi deal đều bắt đầu ở NEW, kể cả deal backfill thiếu sự kiện NEW.
                    UNION SELECT id, 'NEW' AS stage FROM cohort
                    UNION
                    SELECT e.deal_id AS id, e.to_stage AS stage
                    FROM crm_deal_stage_events e JOIN cohort c ON c.id = e.deal_id
                ), reached AS (
                    -- Giai đoạn cao nhất deal đã chạm; LOST không nằm trong phễu NEW→WON.
                    SELECT id, max(CASE stage WHEN 'NEW' THEN 1 WHEN 'CONTACTED' THEN 2 WHEN 'DEMO' THEN 3
                                             WHEN 'PROPOSAL' THEN 4 WHEN 'WON' THEN 5 ELSE 0 END) AS rank
                    FROM touched GROUP BY id
                )
                SELECT s.stage, count(r.id) AS n
                FROM (VALUES ('NEW', 1), ('CONTACTED', 2), ('DEMO', 3), ('PROPOSAL', 4), ('WON', 5)) s(stage, rank)
                LEFT JOIN reached r ON r.rank >= s.rank
                GROUP BY s.stage, s.rank ORDER BY s.rank
                """, p, (rs, i) -> new StageTouch(rs.getString("stage"), rs.getLong("n")));
    }

    /** Giá trị WON/LOST của cohort theo giai đoạn hiện tại + loại tiền. */
    public List<StageValue> funnelValues(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(" WHERE d.created_at >= :from AND d.created_at < :to"
                + " AND d.stage IN ('WON','LOST')");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        return jdbc.query("""
                SELECT d.stage, d.currency, count(*) AS n, sum(d.value) AS amount
                FROM crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id
                """ + where + " GROUP BY d.stage, d.currency", p, (rs, i) -> new StageValue(
                rs.getString("stage"), rs.getString("currency"), rs.getLong("n"), rs.getBigDecimal("amount")));
    }

    /** Ảnh chụp vòng đời hiện tại của khách trong phạm vi. */
    public List<LifecycleCount> lifecycle(CrmScope scope, Filter f) {
        var p = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE c.erased_at IS NULL");
        appendFilter(where, p, "c.owner_user_id", "c.country", f);
        where.append(CrmScopeSql.contacts(scope, p, "c"));
        return jdbc.query("SELECT c.lifecycle, count(*) AS n FROM crm_contacts c" + where + " GROUP BY c.lifecycle", p,
                (rs, i) -> new LifecycleCount(rs.getString("lifecycle"), rs.getLong("n")));
    }

    // ───────────────────────── activity ─────────────────────────

    /**
     * Toàn bộ số liệu hoạt động trong một câu: mỗi nhánh là một chỉ số, GROUPING SETS trả cùng lúc tổng, theo người và
     * theo nhóm thời gian. Nhờ vậy số câu SQL không đổi dù có 5 hay 50 sales.
     */
    public ActivityRaw activity(CrmScope scope, ReportWindow w, Filter f, String granularity) {
        var p = range(w);
        p.addValue("bucket", granularity)
                .addValue("serverZone", ZoneId.systemDefault().getId())
                .addValue("viewerZone", w.zone().getId());
        String contactScope = CrmScopeSql.contacts(scope, p, "c");
        String dealScope = CrmScopeSql.deals(scope, p, "d", "a");

        List<String> branches = new ArrayList<>();
        branches.add(branch("contactsNew", "crm_contacts c", "c.owner_user_id", "c.country", "c.created_at",
                "", contactScope, f, p));
        // CLAIM là sales tự nhận từ kho, không phải một lần giao có hạn nhận. Loại khỏi assigned + quyết định để
        // tỷ lệ nhận/từ chối/quá hạn cùng mẫu số (CrmLeadBoardService cũng bỏ CLAIM khỏi tỷ lệ quyết định).
        branches.add(branch("leadsAssigned", "crm_lead_assignments a JOIN crm_contacts c ON c.id = a.contact_id",
                "a.to_user_id", "c.country", "a.created_at", " AND a.via <> 'CLAIM'", contactScope, f, p));
        branches.add(branch("leadsAccepted", "crm_lead_assignments a JOIN crm_contacts c ON c.id = a.contact_id",
                "a.to_user_id", "c.country", "a.decided_at", " AND a.status = 'ACCEPTED' AND a.via <> 'CLAIM'", contactScope, f, p));
        branches.add(branch("leadsDeclined", "crm_lead_assignments a JOIN crm_contacts c ON c.id = a.contact_id",
                "a.to_user_id", "c.country", "a.decided_at", " AND a.status = 'DECLINED' AND a.via <> 'CLAIM'", contactScope, f, p));
        branches.add(branch("leadsExpired", "crm_lead_assignments a JOIN crm_contacts c ON c.id = a.contact_id",
                "a.to_user_id", "c.country", "a.decided_at", " AND a.status = 'EXPIRED' AND a.via <> 'CLAIM'", contactScope, f, p));
        branches.add(branch("oneToOne", "crm_messages m JOIN crm_contacts c ON c.id = m.contact_id",
                "COALESCE(m.sent_by_user_id, c.owner_user_id)", "c.country", "m.sent_at",
                " AND m.direction = 'OUT' AND m.campaign_id IS NULL AND " + CrmCampaignReportService.COND_SENT,
                contactScope, f, p));
        branches.add(branch("campaign", "crm_messages m JOIN crm_contacts c ON c.id = m.contact_id",
                "COALESCE(m.sent_by_user_id, c.owner_user_id)", "c.country", "m.sent_at",
                " AND m.direction = 'OUT' AND m.campaign_id IS NOT NULL AND " + CrmCampaignReportService.COND_SENT,
                contactScope, f, p));
        branches.add(branch("replies", "crm_messages m JOIN crm_contacts c ON c.id = m.contact_id",
                "c.owner_user_id", "c.country", "m.created_at", " AND m.direction = 'IN'", contactScope, f, p));
        branches.add(branch("notes", "crm_notes n JOIN crm_contacts c ON c.id = n.contact_id",
                "n.author_user_id", "c.country", "n.occurred_at", " AND n.type <> 'CALL'", contactScope, f, p));
        branches.add(branch("calls", "crm_notes n JOIN crm_contacts c ON c.id = n.contact_id",
                "n.author_user_id", "c.country", "n.occurred_at", " AND n.type = 'CALL'", contactScope, f, p));
        branches.add(branch("tasksDone", "crm_tasks t JOIN crm_contacts c ON c.id = t.contact_id",
                "t.assignee_user_id", "c.country", "t.done_at", "", contactScope, f, p));
        branches.add(branch("dealsCreated", "crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id",
                "d.owner_user_id", "d.country", "d.created_at", "", dealScope, f, p));
        branches.add(branch("dealsWon", "crm_deals d LEFT JOIN crm_accounts a ON a.id = d.account_id",
                "d.owner_user_id", "d.country", "d.closed_at", " AND d.stage = 'WON'", dealScope, f, p));

        String sql = """
                SELECT g.metric, g.bucket, g.user_id, g.gb, g.gu, g.n,
                       NULLIF(TRIM(u.full_name), '') AS full_name
                FROM (
                    SELECT t.metric, t.bucket, t.user_id,
                           grouping(t.bucket) AS gb, grouping(t.user_id) AS gu, sum(t.n) AS n
                    FROM (
                """ + String.join("\nUNION ALL\n", branches) + """
                    ) t
                    GROUP BY GROUPING SETS ((t.metric), (t.metric, t.user_id), (t.metric, t.bucket))
                ) g LEFT JOIN users u ON u.id = g.user_id
                """;

        Map<String, Long> totals = new LinkedHashMap<>();
        Map<Integer, Map<String, Long>> byOwner = new LinkedHashMap<>();
        Map<Integer, String> names = new LinkedHashMap<>();
        Map<LocalDate, Map<String, Long>> series = new LinkedHashMap<>();
        jdbc.query(sql, p, rs -> {
            String metric = rs.getString("metric");
            long n = rs.getLong("n");
            int gb = rs.getInt("gb");
            int gu = rs.getInt("gu");
            if (gb == 1 && gu == 1) {
                totals.merge(metric, n, Long::sum);
            } else if (gb == 1) {
                Integer userId = intOrNull(rs, "user_id");
                byOwner.computeIfAbsent(userId, k -> new LinkedHashMap<>()).merge(metric, n, Long::sum);
                String name = rs.getString("full_name");
                if (userId != null && name != null && !name.isBlank()) names.put(userId, name.trim());
            } else {
                LocalDate bucket = rs.getDate("bucket") == null ? null : rs.getDate("bucket").toLocalDate();
                if (bucket != null) series.computeIfAbsent(bucket, k -> new LinkedHashMap<>()).merge(metric, n, Long::sum);
            }
        });
        return new ActivityRaw(totals, byOwner, names, series);
    }

    /** Ảnh chụp hiện tại: chờ nhận, quá hạn nhận, lead ngâm (cùng định nghĩa với Điều phối lead). */
    public SnapshotRaw activitySnapshot(CrmScope scope, Filter f, int staleDays, LocalDateTime now) {
        var p = new MapSqlParameterSource("now", Timestamp.valueOf(now))
                .addValue("staleCutoff", Timestamp.valueOf(now.minusDays(staleDays)));
        StringBuilder where = new StringBuilder(" WHERE c.erased_at IS NULL");
        appendFilter(where, p, "c.owner_user_id", "c.country", f);
        where.append(CrmScopeSql.contacts(scope, p, "c"));
        return jdbc.queryForObject("""
                SELECT count(*) FILTER (WHERE COALESCE(c.assignment_status, 'ACCEPTED') = 'PENDING') AS pending,
                       count(*) FILTER (WHERE c.assignment_status = 'PENDING' AND c.accept_expires_at < :now) AS overdue,
                       count(*) FILTER (WHERE c.owner_user_id IS NOT NULL
                           AND COALESCE(c.assignment_status, 'ACCEPTED') = 'ACCEPTED'
                           AND c.stage NOT IN ('WON','LOST')
                           AND COALESCE(c.last_activity_at, c.owner_assigned_at, c.created_at) < :staleCutoff) AS stale
                FROM crm_contacts c
                """ + where, p, (rs, i) -> new SnapshotRaw(rs.getLong("pending"), rs.getLong("overdue"), rs.getLong("stale")));
    }

    public record SnapshotRaw(long pending, long overdue, long stale) {
    }

    // ───────────────────────── response time ─────────────────────────

    /**
     * SLA đã kết thúc trong kỳ. Mốc tính là lúc kết thúc lần đo: phản hồi đầu tiên (MET, hoặc BREACHED có phản hồi muộn)
     * hoặc lúc job ghi nhận vượt hạn. {@code running}/{@code overdue} là ảnh chụp hiện tại, chỉ tính khi {@code current}.
     */
    public SlaRaw sla(CrmScope scope, ReportWindow w, Filter f, LocalDateTime now, boolean current) {
        var p = range(w);
        String where = slaWhere(scope, f, p);
        SlaRaw totals = jdbc.queryForObject("""
                SELECT count(*) AS sample,
                       count(*) FILTER (WHERE c.sla_status = 'MET') AS met,
                       count(*) FILTER (WHERE c.sla_status = 'BREACHED') AS breached,
                       percentile_cont(0.5) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (c.first_response_at - c.sla_started_at)) / 60.0) AS p50,
                       percentile_cont(0.9) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (c.first_response_at - c.sla_started_at)) / 60.0) AS p90
                FROM crm_contacts c
                """ + where, p, (rs, i) -> new SlaRaw(rs.getLong("sample"), rs.getLong("met"), rs.getLong("breached"),
                dbl(rs, "p50"), dbl(rs, "p90"), 0, 0));
        if (!current || totals == null) return totals;
        var snapshotParams = new MapSqlParameterSource("now", Timestamp.valueOf(now));
        StringBuilder snapshotWhere = new StringBuilder(" WHERE c.erased_at IS NULL");
        appendFilter(snapshotWhere, snapshotParams, "c.owner_user_id", "c.country", f);
        snapshotWhere.append(CrmScopeSql.contacts(scope, snapshotParams, "c"));
        SlaRaw snapshot = jdbc.queryForObject("""
                SELECT count(*) FILTER (WHERE c.sla_status = 'RUNNING') AS running,
                       count(*) FILTER (WHERE c.sla_status = 'RUNNING' AND c.sla_due_at < :now) AS overdue
                FROM crm_contacts c
                """ + snapshotWhere, snapshotParams, (rs, i) -> new SlaRaw(0, 0, 0, null, null,
                rs.getLong("running"), rs.getLong("overdue")));
        return new SlaRaw(totals.sample(), totals.met(), totals.breached(), totals.p50Minutes(), totals.p90Minutes(),
                snapshot == null ? 0 : snapshot.running(), snapshot == null ? 0 : snapshot.overdue());
    }

    /** SLA đã kết thúc trong kỳ, gom theo sales hoặc theo nước. */
    public List<SlaGroupRaw> slaGroups(CrmScope scope, ReportWindow w, Filter f, boolean byOwner) {
        var p = range(w);
        String where = slaWhere(scope, f, p);
        String key = byOwner ? "COALESCE(c.owner_user_id::text, 'UNASSIGNED')" : "COALESCE(c.country, 'UNKNOWN')";
        String join = byOwner ? " LEFT JOIN users u ON u.id = c.owner_user_id" : "";
        String label = byOwner
                ? "COALESCE(NULLIF(TRIM(u.full_name), ''), CASE WHEN c.owner_user_id IS NULL THEN 'Chưa gán'"
                        + " ELSE '#' || c.owner_user_id END)"
                : "COALESCE(c.country, 'UNKNOWN')";
        String extra = "";
        return jdbc.query("""
                SELECT %s AS key, %s AS label,
                       count(*) AS sample,
                       count(*) FILTER (WHERE c.sla_status = 'MET') AS met,
                       count(*) FILTER (WHERE c.sla_status = 'BREACHED') AS breached,
                       percentile_cont(0.5) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (c.first_response_at - c.sla_started_at)) / 60.0) AS p50,
                       percentile_cont(0.9) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (c.first_response_at - c.sla_started_at)) / 60.0) AS p90
                FROM crm_contacts c%s
                %s%s
                GROUP BY 1, 2 ORDER BY 2, 1
                """.formatted(key, label, join, where, extra), p, (rs, i) -> new SlaGroupRaw(
                rs.getString("key"), rs.getString("label"), rs.getLong("sample"), rs.getLong("met"),
                rs.getLong("breached"), dbl(rs, "p50"), dbl(rs, "p90")));
    }

    /**
     * Đếm khách có thư đi trong kỳ, và trong số đó bao nhiêu khách cũng có thư đến. Tử là tập con của mẫu nên tỷ lệ
     * trả lời luôn ≤ 1. Tách khỏi câu activity vì GROUPING SETS cộng count(DISTINCT) theo từng nhóm ngày sẽ đếm một
     * khách nhiều lần nếu họ nhắn nhiều ngày.
     */
    public ContactReplyCounts replyContactCounts(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(" WHERE c.erased_at IS NULL AND ((m.direction = 'IN'"
                + " AND m.created_at >= :from AND m.created_at < :to) OR (m.direction = 'OUT'"
                + " AND m.sent_at >= :from AND m.sent_at < :to AND " + CrmCampaignReportService.COND_SENT + "))");
        appendFilter(where, p, "COALESCE(m.sent_by_user_id, c.owner_user_id)", "c.country", f);
        where.append(CrmScopeSql.contacts(scope, p, "c"));
        ContactReplyCounts counts = jdbc.queryForObject("""
                WITH activity AS (
                    SELECT c.id AS contact_id,
                           bool_or(m.direction = 'IN') AS has_in,
                           bool_or(m.direction = 'OUT') AS has_out
                    FROM crm_messages m JOIN crm_contacts c ON c.id = m.contact_id
                """ + where + """
                    GROUP BY c.id
                )
                SELECT count(*) FILTER (WHERE has_out) AS outbound,
                       count(*) FILTER (WHERE has_out AND has_in) AS replied
                FROM activity
                """, p, (rs, i) -> new ContactReplyCounts(rs.getLong("replied"), rs.getLong("outbound")));
        return counts == null ? new ContactReplyCounts(0, 0) : counts;
    }

    /** Thời gian khách trả lời thư chiến dịch: {@code replied_at - sent_at}, chỉ thư đã gửi và có trả lời trong kỳ. */
    public ReplyRaw campaignReplies(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(" WHERE c.erased_at IS NULL"
                + " AND m.campaign_id IS NOT NULL AND m.sent_at IS NOT NULL"
                + " AND m.replied_at >= :from AND m.replied_at < :to");
        appendFilter(where, p, "COALESCE(m.sent_by_user_id, c.owner_user_id)", "c.country", f);
        where.append(CrmScopeSql.contacts(scope, p, "c"));
        ReplyRaw raw = jdbc.queryForObject("""
                SELECT count(*) AS sample,
                       percentile_cont(0.5) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (m.replied_at - m.sent_at)) / 60.0) AS p50,
                       percentile_cont(0.9) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (m.replied_at - m.sent_at)) / 60.0) AS p90
                FROM crm_messages m JOIN crm_contacts c ON c.id = m.contact_id
                """ + where, p, (rs, i) -> new ReplyRaw(rs.getLong("sample"), dbl(rs, "p50"), dbl(rs, "p90")));
        return raw == null ? new ReplyRaw(0, null, null) : raw;
    }

    // ───────────────────────── campaign ─────────────────────────

    /**
     * Số liệu thư chiến dịch trong kỳ, tính theo ngày GỬI ({@code sent_at}): một thư thuộc đúng một kỳ, nên tử số và mẫu
     * số của mọi tỷ lệ cùng một cohort. Dùng nguyên văn {@code COND_SENT}/{@code COND_RECEIVED} của báo cáo Q.3.
     */
    public CampaignCountsRaw campaignTotals(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        return jdbc.queryForObject(campaignSelect("") + campaignFrom() + campaignWhere(scope, f, p), p,
                (rs, i) -> campaignCounts(rs));
    }

    public List<CampaignCountryRaw> campaignByCountry(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        return jdbc.query(campaignSelect("COALESCE(cp.country, 'UNKNOWN') AS country") + campaignFrom()
                + campaignWhere(scope, f, p) + " GROUP BY 1 ORDER BY 1", p,
                (rs, i) -> new CampaignCountryRaw(rs.getString("country"), campaignCounts(rs)));
    }

    /** Top chiến dịch theo số thư đã gửi; hoà thì id tăng dần để payload ổn định. */
    public List<CampaignTopRaw> campaignTop(CrmScope scope, ReportWindow w, Filter f, int limit) {
        var p = range(w);
        p.addValue("limit", limit);
        return jdbc.query(campaignSelect("m.campaign_id, COALESCE(NULLIF(TRIM(cp.name), ''), '#' || m.campaign_id)"
                        + " AS name, cp.status, COALESCE(cp.country, 'UNKNOWN') AS country")
                + campaignFrom() + campaignWhere(scope, f, p)
                + " GROUP BY 1, 2, 3, 4 ORDER BY sent DESC, m.campaign_id LIMIT :limit", p,
                (rs, i) -> new CampaignTopRaw(rs.getInt("campaign_id"), rs.getString("name"), rs.getString("status"),
                        rs.getString("country"), campaignCounts(rs)));
    }

    /** Chuỗi theo ngày/tuần/tháng ở múi giờ người xem, cùng định nghĩa bucket với báo cáo hoạt động. */
    public List<CampaignPointRaw> campaignSeries(CrmScope scope, ReportWindow w, Filter f, String granularity) {
        var p = range(w);
        p.addValue("bucket", granularity)
                .addValue("serverZone", ZoneId.systemDefault().getId())
                .addValue("viewerZone", w.zone().getId());
        String bucket = "(date_trunc(:bucket, m.sent_at AT TIME ZONE :serverZone, :viewerZone)"
                + " AT TIME ZONE :viewerZone)::date";
        return jdbc.query(campaignSelect(bucket + " AS bucket") + campaignFrom() + campaignWhere(scope, f, p)
                + " GROUP BY 1 ORDER BY 1", p,
                (rs, i) -> new CampaignPointRaw(rs.getDate("bucket").toLocalDate(), campaignCounts(rs)));
    }

    private static String campaignFrom() {
        return " FROM crm_messages m JOIN crm_contacts c ON c.id = m.contact_id"
                + " JOIN crm_campaigns cp ON cp.id = m.campaign_id";
    }

    private static String campaignSelect(String extra) {
        String prefix = extra == null || extra.isBlank() ? "" : extra + ", ";
        return "SELECT " + prefix + """
                       count(DISTINCT m.campaign_id) AS campaigns,
                       count(*) FILTER (WHERE %s) AS sent,
                       count(*) FILTER (WHERE %s) AS delivered,
                       count(*) FILTER (WHERE m.opened_at IS NOT NULL) AS opened,
                       count(*) FILTER (WHERE m.clicked_at IS NOT NULL) AS clicked,
                       count(*) FILTER (WHERE m.replied_at IS NOT NULL) AS replied,
                       count(*) FILTER (WHERE m.status = 'BOUNCED') AS bounced,
                       count(*) FILTER (WHERE m.status = 'COMPLAINED') AS complained,
                       count(*) FILTER (WHERE m.unsubscribed_at IS NOT NULL) AS unsubscribed
                """.formatted(CrmCampaignReportService.COND_SENT, CrmCampaignReportService.COND_RECEIVED);
    }

    private static String campaignWhere(CrmScope scope, Filter f, MapSqlParameterSource p) {
        StringBuilder where = new StringBuilder(
                " WHERE m.campaign_id IS NOT NULL AND m.sent_at >= :from AND m.sent_at < :to");
        appendFilter(where, p, "COALESCE(m.sent_by_user_id, c.owner_user_id)", "cp.country", f);
        where.append(campaignScope(scope, p));
        return where.toString();
    }

    /**
     * Phạm vi chiến dịch = phạm vi khách nhận thư VÀ nước của chiến dịch. Chiến dịch cũ chưa có nước (NULL) chỉ GLOBAL
     * thấy: báo cáo theo nước không thể xếp nó vào một thị trường, và ẩn còn hơn gán nhầm.
     */
    private static String campaignScope(CrmScope scope, MapSqlParameterSource p) {
        if (scope == null) return " AND FALSE";
        StringBuilder sql = new StringBuilder(CrmScopeSql.contacts(scope, p, "c"));
        if (!scope.isGlobal()) {
            if (scope.countries().isEmpty()) {
                sql.append(" AND cp.country IS NOT NULL");
            } else {
                sql.append(" AND cp.country IN (:campScopeCountries)");
                p.addValue("campScopeCountries", scope.countries());
            }
        }
        return sql.toString();
    }

    private static CampaignCountsRaw campaignCounts(ResultSet rs) throws SQLException {
        return new CampaignCountsRaw(rs.getLong("campaigns"), rs.getLong("sent"), rs.getLong("delivered"),
                rs.getLong("opened"), rs.getLong("clicked"), rs.getLong("replied"), rs.getLong("bounced"),
                rs.getLong("complained"), rs.getLong("unsubscribed"));
    }

    // ───────────────────────── lý do mất deal ─────────────────────────

    /** Deal LOST trong kỳ theo {@code closed_at}, gom theo loại tiền. */
    public List<LostTotalRaw> lostTotals(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        return jdbc.query("""
                SELECT d.currency, count(*) AS n, COALESCE(sum(%s), 0) AS value, avg(%s) AS avg_days
                """.formatted(lostValue(), lostDays()) + lostFrom() + lostWhere(scope, f, p)
                + " GROUP BY d.currency", p, (rs, i) -> new LostTotalRaw(rs.getString("currency"), rs.getLong("n"),
                rs.getBigDecimal("value"), dbl(rs, "avg_days")));
    }

    /** Lý do mất: sự kiện LOST gần nhất có mã, fallback cột trên deal, cuối cùng UNKNOWN. */
    public List<LostReasonRaw> lostReasons(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        return jdbc.query("""
                SELECT %s AS reason_code, d.currency, count(*) AS n, COALESCE(sum(%s), 0) AS value,
                       avg(%s) AS avg_days
                """.formatted(lostReason(), lostValue(), lostDays()) + lostFrom() + lostWhere(scope, f, p)
                + " GROUP BY 1, 2 ORDER BY n DESC, reason_code", p, (rs, i) -> new LostReasonRaw(
                rs.getString("reason_code"), rs.getString("currency"), rs.getLong("n"), rs.getBigDecimal("value"),
                dbl(rs, "avg_days")));
    }

    /** Deal LOST trong kỳ gom theo nước hoặc người phụ trách. */
    public List<LostGroupRaw> lostGroups(CrmScope scope, ReportWindow w, Filter f, boolean byOwner) {
        var p = range(w);
        String key = byOwner ? "COALESCE(d.owner_user_id::text, 'UNASSIGNED')" : "COALESCE(d.country, 'UNKNOWN')";
        String join = byOwner ? " LEFT JOIN users u ON u.id = d.owner_user_id" : "";
        String label = byOwner
                ? "COALESCE(NULLIF(TRIM(u.full_name), ''), CASE WHEN d.owner_user_id IS NULL THEN 'Chưa gán'"
                        + " ELSE '#' || d.owner_user_id END)"
                : "COALESCE(d.country, 'UNKNOWN')";
        return jdbc.query("""
                SELECT %s AS key, %s AS label, d.currency, count(*) AS n, COALESCE(sum(%s), 0) AS value,
                       avg(%s) AS avg_days
                """.formatted(key, label, lostValue(), lostDays()) + lostFrom() + join + lostWhere(scope, f, p)
                + " GROUP BY 1, 2, 3 ORDER BY 2, 1, 3", p, (rs, i) -> new LostGroupRaw(rs.getString("key"),
                rs.getString("label"), rs.getString("currency"), rs.getLong("n"), rs.getBigDecimal("value"),
                dbl(rs, "avg_days")));
    }

    private static String lostFrom() {
        return """
                 FROM crm_deals d
                 LEFT JOIN crm_accounts a ON a.id = d.account_id
                 LEFT JOIN LATERAL (
                     SELECT e.reason_code, e.value
                     FROM crm_deal_stage_events e
                     WHERE e.deal_id = d.id AND e.to_stage = 'LOST'
                     ORDER BY e.created_at DESC, e.id DESC LIMIT 1
                 ) le ON TRUE
                """;
    }

    private static String lostWhere(CrmScope scope, Filter f, MapSqlParameterSource p) {
        StringBuilder where = new StringBuilder(" WHERE d.stage = 'LOST'"
                + " AND d.closed_at >= :from AND d.closed_at < :to");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        return where.toString();
    }

    private static String lostReason() {
        return "COALESCE(NULLIF(BTRIM(le.reason_code), ''), NULLIF(BTRIM(d.lost_reason_code), ''), 'UNKNOWN')";
    }

    private static String lostValue() {
        return "COALESCE(le.value, d.value)";
    }

    private static String lostDays() {
        return "extract(epoch FROM (d.closed_at - d.created_at)) / 86400.0";
    }

    // ───────────────────────── báo giá trong pipeline ─────────────────────────

    /** Báo giá đang chờ duyệt (ảnh chụp hiện tại), gom theo loại tiền. Quyền theo deal. */
    public List<QuotePendingRaw> quotePending(CrmScope scope, Filter f) {
        var p = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE q.status IN ('PENDING_L1','PENDING_L2')");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        return jdbc.query("""
                SELECT q.currency,
                       count(*) FILTER (WHERE q.status = 'PENDING_L1') AS l1,
                       count(*) FILTER (WHERE q.status = 'PENDING_L2') AS l2,
                       COALESCE(sum(q.total) FILTER (WHERE q.status IN ('PENDING_L1','PENDING_L2')), 0) AS value
                FROM crm_quotes q
                JOIN crm_deals d ON d.id = q.deal_id
                LEFT JOIN crm_accounts a ON a.id = d.account_id
                """ + where + " GROUP BY q.currency ORDER BY q.currency", p,
                (rs, i) -> new QuotePendingRaw(rs.getString("currency"), rs.getLong("l1"), rs.getLong("l2"),
                        rs.getBigDecimal("value")));
    }

    /** Số báo giá tạo/gửi/khách chấp nhận trong kỳ; quyền theo deal. */
    public QuoteFlowRaw quoteFlow(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(" WHERE ((q.created_at >= :from AND q.created_at < :to)"
                + " OR (q.sent_at >= :from AND q.sent_at < :to)"
                + " OR (q.accepted_at >= :from AND q.accepted_at < :to))");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "a"));
        QuoteFlowRaw raw = jdbc.queryForObject("""
                SELECT count(*) FILTER (WHERE q.created_at >= :from AND q.created_at < :to) AS created,
                       count(*) FILTER (WHERE q.sent_at >= :from AND q.sent_at < :to) AS sent,
                       count(*) FILTER (WHERE q.accepted_at >= :from AND q.accepted_at < :to) AS accepted
                FROM crm_quotes q
                JOIN crm_deals d ON d.id = q.deal_id
                LEFT JOIN crm_accounts a ON a.id = d.account_id
                """ + where, p, (rs, i) -> new QuoteFlowRaw(rs.getLong("created"), rs.getLong("sent"),
                rs.getLong("accepted")));
        return raw == null ? new QuoteFlowRaw(0, 0, 0) : raw;
    }

    /**
     * Thời gian duyệt = quyết định CUỐI CÙNG của revision hiện tại, và chỉ khi quyết định đó là APPROVED. Nhờ vậy báo
     * giá còn PENDING_L2 (mới có L1 duyệt) hoặc đã bị L2 từ chối không lọt vào mẫu. {@code submitted_at} có từ V134;
     * báo giá cũ/thiếu mốc dùng {@code created_at} (xem migration).
     */
    public QuoteApprovalRaw quoteApprovalTime(CrmScope scope, ReportWindow w, Filter f) {
        var p = range(w);
        StringBuilder where = new StringBuilder(
                " WHERE qa.quote_revision = q.revision"
                        + " AND q.status NOT IN ('PENDING_L1','PENDING_L2')");
        appendFilter(where, p, "d.owner_user_id", "d.country", f);
        where.append(CrmScopeSql.deals(scope, p, "d", "acct"));
        QuoteApprovalRaw raw = jdbc.queryForObject("""
                WITH ranked AS (
                    SELECT DISTINCT ON (qa.quote_id)
                           qa.quote_id, qa.decision, qa.decided_at, qa.id AS approval_id
                    FROM crm_quote_approvals qa
                    JOIN crm_quotes q ON q.id = qa.quote_id
                    JOIN crm_deals d ON d.id = q.deal_id
                    LEFT JOIN crm_accounts acct ON acct.id = d.account_id
                """ + where + """
                    ORDER BY qa.quote_id, qa.decided_at DESC, qa.id DESC
                ), final_approval AS (
                    SELECT quote_id, decided_at FROM ranked
                    WHERE decision = 'APPROVED' AND decided_at >= :from AND decided_at < :to
                )
                SELECT count(*) AS sample,
                       percentile_cont(0.5) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (f.decided_at - COALESCE(q.submitted_at, q.created_at))) / 3600.0
                       ) AS p50,
                       percentile_cont(0.9) WITHIN GROUP (
                           ORDER BY extract(epoch FROM (f.decided_at - COALESCE(q.submitted_at, q.created_at))) / 3600.0
                       ) AS p90
                FROM final_approval f JOIN crm_quotes q ON q.id = f.quote_id
                """, p, (rs, i) -> new QuoteApprovalRaw(rs.getLong("sample"), dbl(rs, "p50"), dbl(rs, "p90")));
        return raw == null ? new QuoteApprovalRaw(0, null, null) : raw;
    }

    private static String slaWhere(CrmScope scope, Filter f, MapSqlParameterSource p) {
        StringBuilder where = new StringBuilder(" WHERE c.sla_started_at IS NOT NULL"
                + " AND c.sla_status IN ('MET','BREACHED')"
                + " AND COALESCE(c.first_response_at, c.sla_breached_at) >= :from"
                + " AND COALESCE(c.first_response_at, c.sla_breached_at) < :to");
        appendFilter(where, p, "c.owner_user_id", "c.country", f);
        where.append(CrmScopeSql.contacts(scope, p, "c"));
        return where.toString();
    }

    private String branch(String metric, String from, String owner, String country, String date, String extra,
                          String scope, Filter f, MapSqlParameterSource p) {
        StringBuilder where = new StringBuilder(" WHERE ").append(date).append(" >= :from AND ").append(date)
                .append(" < :to").append(extra);
        // Báo cáo không đếm khách đã xoá dữ liệu (GDPR): cùng luật với danh sách khách và Điều phối lead.
        if (from.contains("crm_contacts c")) where.append(" AND c.erased_at IS NULL");
        appendFilter(where, p, owner, country, f);
        where.append(scope);
        String bucket = "(date_trunc(:bucket, " + date + " AT TIME ZONE :serverZone, :viewerZone) AT TIME ZONE :viewerZone)::date";
        return "SELECT '" + metric + "' AS metric, " + owner + " AS user_id, " + bucket
                + " AS bucket, count(*) AS n FROM " + from + where + " GROUP BY 2, 3";
    }

    private static void appendFilter(StringBuilder where, MapSqlParameterSource p, String owner, String country, Filter f) {
        if (f == null) return;
        if (f.ownerId() != null) {
            where.append(" AND ").append(owner).append(" = :ownerId");
            p.addValue("ownerId", f.ownerId());
        }
        if (f.country() != null) {
            where.append(" AND ").append(country).append(" = :country");
            p.addValue("country", f.country());
        }
    }

    private static MapSqlParameterSource range(ReportWindow w) {
        return new MapSqlParameterSource("from", Timestamp.valueOf(w.fromInclusive()))
                .addValue("to", Timestamp.valueOf(w.toExclusive()));
    }

    private static Integer intOrNull(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).intValue();
    }

    private static Double dbl(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).doubleValue();
    }

}
