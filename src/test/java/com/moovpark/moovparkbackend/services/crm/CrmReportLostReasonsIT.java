package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostBreakdown;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostReason;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostReasonsReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.MoneyTotal;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lý do mất deal (Phase 6 slice 2): event LOST ưu tiên, fallback cột deal, UNKNOWN, tiền tách loại, kỳ và phạm vi. */
class CrmReportLostReasonsIT extends CrmScopeTestSupport {

    private static final LocalDate MAR_1 = LocalDate.of(2026, 3, 1);
    private static final LocalDate MAR_31 = LocalDate.of(2026, 3, 31);

    @Autowired CrmReportService reportService;
    @Autowired CrmDealService dealService;
    @Autowired CrmAccountRepository accountRepository;

    private static java.sql.Timestamp ts(LocalDateTime value) {
        return value == null ? null : java.sql.Timestamp.valueOf(value);
    }

    private Integer deal(User owner, Integer contactId, String value) {
        Integer accountId = contactRepository.findById(contactId).orElseThrow().getAccountId();
        CrmAccount account = accountRepository.findById(accountId).orElseThrow();
        return dealService.create(account, new CreateDeal(contactId, owner.getId(), new BigDecimal(value), null, null),
                owner.getId(), CrmScope.global(null)).deal().id();
    }

    private void lose(Integer dealId, User actor, String reason) {
        dealService.changeStage(dealId, new ChangeDealStage(CrmStage.LOST, reason, null, null), actor.getId());
    }

    private void times(Integer dealId, LocalDateTime created, LocalDateTime closed) {
        jdbc.update("UPDATE crm_deals SET created_at = ?, updated_at = ?, closed_at = ?, stage_entered_at = ? WHERE id = ?",
                ts(created), ts(created), ts(closed), ts(closed == null ? created : closed), dealId);
    }

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 3, day, hour, 0);
    }

    private static BigDecimal amount(List<MoneyTotal> money, String currency) {
        return money.stream().filter(m -> currency.equals(m.currency())).map(MoneyTotal::amount).findFirst().orElse(null);
    }

    private static Map<String, LostReason> reasons(LostReasonsReport report) {
        return report.reasons().stream().collect(Collectors.toMap(LostReason::reasonCode, r -> r));
    }

    @Test
    @DisplayName("Deal LOST trong kỳ: mã từ event, fallback deal, UNKNOWN, giá trị/tiền tệ/ngày mở, nước, owner, previous")
    void lostReasonsUseEventThenDealThenUnknown() {
        User rep = user("Rep lost", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        User other = user("Rep lost other", UserRole.SYSTEM_SALES);
        territory(other, "SG", UserRole.SYSTEM_SALES, false);
        String tag = "lr" + uid();

        Integer vn = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer sg = contact(tag, "SG", null, rep.getId());
        Integer vnUnknown = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer previous = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer hidden = contact(tag, "SG", null, other.getId());

        // Event LOST có value 120 (deal.value 100): báo cáo phải theo giá trị lúc mất, không theo số hiện tại.
        Integer price = deal(rep, vn, "100");
        lose(price, rep, "PRICE");
        jdbc.update("UPDATE crm_deal_stage_events SET value = 120 WHERE deal_id = ? AND to_stage = 'LOST'", price);
        times(price, at(1, 9), at(10, 9));

        // Không có event: fallback cột crm_deals.lost_reason_code.
        Integer budget = deal(rep, sg, "50");
        lose(budget, rep, "NO_BUDGET");
        jdbc.update("DELETE FROM crm_deal_stage_events WHERE deal_id = ?", budget);
        jdbc.update("UPDATE crm_deals SET lost_reason_code = 'NO_BUDGET' WHERE id = ?", budget);
        times(budget, at(2, 9), at(11, 9));

        // Không event, không cột: UNKNOWN.
        Integer unknown = deal(rep, vnUnknown, "30");
        lose(unknown, rep, "OTHER");
        jdbc.update("DELETE FROM crm_deal_stage_events WHERE deal_id = ?", unknown);
        jdbc.update("UPDATE crm_deals SET lost_reason_code = NULL WHERE id = ?", unknown);
        times(unknown, at(3, 9), at(12, 9));

        // Kỳ trước: không được lẫn vào kỳ này.
        Integer old = deal(rep, previous, "10");
        lose(old, rep, "PRICE");
        times(old, LocalDateTime.of(2026, 2, 1, 9, 0), LocalDateTime.of(2026, 2, 10, 9, 0));

        // Sales khác: không được lọt vào phạm vi REP.
        Integer excluded = deal(other, hidden, "999");
        lose(excluded, other, "PRICE");
        times(excluded, at(4, 9), at(13, 9));

        LostReasonsReport report = reportService.lostReasons(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        assertEquals(3, report.totals().deals());
        assertEquals(new BigDecimal("150.00"), amount(report.totals().value(), "VND"));
        assertEquals(new BigDecimal("50.00"), amount(report.totals().value(), "USD"));
        assertEquals(2, report.totals().value().size(), "VND/USD tách riêng");
        assertEquals(9.0, report.totals().averageDays(), 1e-9);

        Map<String, LostReason> reasons = reasons(report);
        assertEquals(3, reasons.size());
        assertEquals(1, reasons.get("PRICE").deals());
        assertEquals(new BigDecimal("120.00"), amount(reasons.get("PRICE").value(), "VND"),
                "giá trị lúc mất lấy từ event");
        assertEquals(1.0 / 3, reasons.get("PRICE").share(), 1e-9);
        assertEquals(1, reasons.get("NO_BUDGET").deals());
        assertEquals(new BigDecimal("50.00"), amount(reasons.get("NO_BUDGET").value(), "USD"));
        assertTrue(reasons.containsKey("UNKNOWN"));
        assertEquals(new BigDecimal("30.00"), amount(reasons.get("UNKNOWN").value(), "VND"));
        assertEquals(9.0, reasons.get("UNKNOWN").averageDays(), 1e-9);

        Map<String, LostBreakdown> byCountry = report.byCountry().stream()
                .collect(Collectors.toMap(LostBreakdown::key, b -> b));
        assertEquals(2, byCountry.get("VN").deals());
        assertEquals(new BigDecimal("150.00"), amount(byCountry.get("VN").value(), "VND"));
        assertEquals(1, byCountry.get("SG").deals());
        assertEquals(new BigDecimal("50.00"), amount(byCountry.get("SG").value(), "USD"));

        assertEquals(1, report.byOwner().size());
        assertEquals(rep.getId().toString(), report.byOwner().get(0).key());
        assertEquals(3, report.byOwner().get(0).deals());

        assertEquals(1, report.previous().deals());
        assertEquals(new BigDecimal("10.00"), amount(report.previous().value(), "VND"));
        assertEquals(2, report.deltas().deals().absolute());
        assertEquals(2.0, report.deltas().deals().percent(), 1e-9);

        var filtered = reportService.lostReasons(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, "SG");
        assertEquals(1, filtered.totals().deals());
        assertEquals(new BigDecimal("50.00"), amount(filtered.totals().value(), "USD"));
        var crossOwner = reportService.lostReasons(rep, guard.scopeOf(rep), MAR_1, MAR_31, other.getId(), null);
        assertEquals(0, crossOwner.totals().deals(), "filter owner không vượt phạm vi");
        assertTrue(crossOwner.reasons().isEmpty());
        assertNull(crossOwner.deltas().averageDaysChange());
    }

    @Test
    @DisplayName("Không có deal LOST: tổng 0, mảng tiền rỗng, tỷ lệ/ngày trung bình null")
    void emptyLostReportDoesNotDivideByZero() {
        User rep = user("Rep lost empty", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);

        LostReasonsReport report = reportService.lostReasons(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null);
        assertEquals(0, report.totals().deals());
        assertTrue(report.totals().value().isEmpty());
        assertNull(report.totals().averageDays());
        assertTrue(report.reasons().isEmpty());
        assertTrue(report.byCountry().isEmpty());
        assertTrue(report.byOwner().isEmpty());
        assertNull(report.previous().averageDays());
        assertNull(report.deltas().averageDaysChange());
    }
}
