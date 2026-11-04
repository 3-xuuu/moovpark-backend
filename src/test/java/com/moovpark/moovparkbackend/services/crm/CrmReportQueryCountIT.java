package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.spy;

/**
 * Số câu SQL của CẢ 4 endpoint báo cáo không phụ thuộc số dòng hay số sales: 5 khách, 50 khách và giám đốc 20 sales
 * đều chạy cùng số câu. Đây là ràng buộc hiệu năng của báo cáo 3 tầng, không phải test số liệu.
 */
class CrmReportQueryCountIT extends CrmScopeTestSupport {

    private static final Set<String> SQL_METHODS = Set.of("query", "queryForObject", "queryForList", "queryForMap", "update");

    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired CrmViewerZone viewerZone;
    @Autowired CrmLeadConfig leadConfig;
    @Autowired CrmScopeService scopeService;

    private int sqlCalls(NamedParameterJdbcTemplate spy) {
        return (int) mockingDetails(spy).getInvocations().stream()
                .filter(i -> SQL_METHODS.contains(i.getMethod().getName())).count();
    }

    private int count(NamedParameterJdbcTemplate spy, Runnable call) {
        clearInvocations(spy);
        call.run();
        return sqlCalls(spy);
    }

    @Test
    @DisplayName("V133 có index toàn bảng cho created_at/closed_at của deal; V134 chỉ giữ index có query dùng")
    void reportIndexesForGlobalScopeExist() {
        var dealIndexes = jdbc.getJdbcTemplate().queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'crm_deals'", String.class);
        assertTrue(dealIndexes.contains("idx_crm_deals_created"));
        assertTrue(dealIndexes.contains("idx_crm_deals_closed"));
        assertTrue(dealIndexes.contains("idx_crm_deals_country_created"));
        assertTrue(dealIndexes.contains("idx_crm_deals_country_closed"));
        assertFalse(dealIndexes.contains("idx_crm_deals_lost_reason"), "V133 (closed_at, stage) đã đủ");

        var messageIndexes = jdbc.getJdbcTemplate().queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'crm_messages'", String.class);
        assertTrue(messageIndexes.contains("idx_crm_messages_campaign_id_sent"));
        assertFalse(messageIndexes.contains("idx_crm_messages_campaign_replied_at"), "không query nào dùng");
        var approvalIndexes = jdbc.getJdbcTemplate().queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'crm_quote_approvals'", String.class);
        assertTrue(approvalIndexes.contains("idx_crm_quote_approvals_decided"));
        var eventIndexes = jdbc.getJdbcTemplate().queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'crm_deal_stage_events'", String.class);
        assertFalse(eventIndexes.contains("idx_crm_deal_stage_events_lost"), "trùng (deal_id, created_at DESC) cũ");
    }

    @Test
    @DisplayName("5 vs 50 khách và giám đốc 20 sales: cùng số câu SQL cho pipeline, funnel, activity, response-time, campaigns, lost-reasons")
    void allReportEndpointsHaveFixedQueryCount() {
        String tag = "qc" + uid();
        User small = user("Small", UserRole.SYSTEM_SALES);
        User large = user("Large", UserRole.SYSTEM_SALES);
        User director = user("Director", UserRole.SYSTEM_SALES);
        territory(small, "VN", UserRole.SYSTEM_SALES, false);
        territory(large, "VN", UserRole.SYSTEM_SALES, false);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);
        for (int i = 0; i < 5; i++) contact(tag, "VN", "Hà Nội", small.getId());
        for (int i = 0; i < 50; i++) contact(tag, "VN", "Hà Nội", large.getId());
        // Đủ 20 owner để giám đốc gom: small, large + 18 sales còn lại.
        for (int i = 0; i < 18; i++) {
            User filler = user("Filler " + i, UserRole.SYSTEM_SALES);
            territory(filler, "VN", UserRole.SYSTEM_SALES, false);
            contact(tag, "VN", "Hà Nội", filler.getId());
        }

        NamedParameterJdbcTemplate spy = spy(jdbc);
        CrmReportService service = new CrmReportService(new CrmReportQueries(spy), viewerZone, leadConfig, scopeService);
        LocalDate from = LocalDate.now().withDayOfMonth(1);
        LocalDate to = LocalDate.now();

        var calls = new LinkedHashMap<String, int[]>();
        calls.put("pipeline", new int[]{
                count(spy, () -> service.pipeline(small, guard.scopeOf(small), from, to, small.getId(), null)),
                count(spy, () -> service.pipeline(large, guard.scopeOf(large), from, to, large.getId(), null)),
                count(spy, () -> service.pipeline(director, guard.scopeOf(director), from, to, null, null))});
        calls.put("funnel", new int[]{
                count(spy, () -> service.funnel(small, guard.scopeOf(small), from, to, small.getId(), null)),
                count(spy, () -> service.funnel(large, guard.scopeOf(large), from, to, large.getId(), null)),
                count(spy, () -> service.funnel(director, guard.scopeOf(director), from, to, null, null))});
        calls.put("activity", new int[]{
                count(spy, () -> service.activity(small, guard.scopeOf(small), from, to, small.getId(), null, "DAY")),
                count(spy, () -> service.activity(large, guard.scopeOf(large), from, to, large.getId(), null, "DAY")),
                count(spy, () -> service.activity(director, guard.scopeOf(director), from, to, null, null, "DAY"))});
        calls.put("responseTime", new int[]{
                count(spy, () -> service.responseTime(small, guard.scopeOf(small), from, to, small.getId(), null)),
                count(spy, () -> service.responseTime(large, guard.scopeOf(large), from, to, large.getId(), null)),
                count(spy, () -> service.responseTime(director, guard.scopeOf(director), from, to, null, null))});
        calls.put("campaigns", new int[]{
                count(spy, () -> service.campaigns(small, guard.scopeOf(small), from, to, small.getId(), null, 10, "DAY")),
                count(spy, () -> service.campaigns(large, guard.scopeOf(large), from, to, large.getId(), null, 10, "DAY")),
                count(spy, () -> service.campaigns(director, guard.scopeOf(director), from, to, null, null, 10, "DAY"))});
        calls.put("lostReasons", new int[]{
                count(spy, () -> service.lostReasons(small, guard.scopeOf(small), from, to, small.getId(), null)),
                count(spy, () -> service.lostReasons(large, guard.scopeOf(large), from, to, large.getId(), null)),
                count(spy, () -> service.lostReasons(director, guard.scopeOf(director), from, to, null, null))});

        calls.forEach((endpoint, counts) -> {
            assertTrue(counts[0] > 0, endpoint);
            assertEquals(counts[0], counts[1], endpoint + ": 5 vs 50 khách");
            assertEquals(counts[1], counts[2], endpoint + ": 50 khách vs giám đốc 20 sales");
        });
    }
}
