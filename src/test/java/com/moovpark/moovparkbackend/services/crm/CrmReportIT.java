package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.FunnelReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LifecycleCount;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.MoneyTotal;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineFlow;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ResponseTimeReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.SlaTotals;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.StageTouch;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Báo cáo 3 tầng (Phase 6, slice 1): phạm vi, kỳ/múi giờ, tiền tách loại, phễu, hoạt động, SLA. */
class CrmReportIT extends CrmScopeTestSupport {

    private static final LocalDate MAR_1 = LocalDate.of(2026, 3, 1);
    private static final LocalDate MAR_31 = LocalDate.of(2026, 3, 31);
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired CrmReportService reportService;
    @Autowired CrmDealService dealService;
    @Autowired CrmAccountRepository accountRepository;

    private void sql(String statement, Object... args) {
        jdbc.update(statement, args);
    }

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 3, day, hour, 0);
    }

    /** Tạo deal cho khách; trả id. */
    private Integer deal(User owner, Integer contactId, String value, CrmStage stage) {
        Integer accountId = contactRepository.findById(contactId).orElseThrow().getAccountId();
        CrmAccount account = accountRepository.findById(accountId).orElseThrow();
        Integer id = dealService.create(account, new CreateDeal(contactId, owner.getId(), new BigDecimal(value), null, null),
                owner.getId(), CrmScope.global(null)).deal().id();
        if (stage != CrmStage.NEW) {
            dealService.changeStage(id, new ChangeDealStage(stage, stage == CrmStage.LOST ? "PRICE" : null, null, null),
                    owner.getId());
        }
        return id;
    }

    /** Deal chưa có chủ: dùng để test kho vùng của sales (dealVisibleTo xét account.subdivision_code). */
    private Integer unownedDeal(User actor, Integer contactId, String value) {
        Integer accountId = contactRepository.findById(contactId).orElseThrow().getAccountId();
        CrmAccount account = accountRepository.findById(accountId).orElseThrow();
        return dealService.create(account, new CreateDeal(contactId, null, new BigDecimal(value), null, null),
                actor.getId(), CrmScope.global(null)).deal().id();
    }

    /** Đi qua từng giai đoạn để funnel có đủ "chạm" trong lịch sử. */
    private void advance(Integer dealId, User actor, CrmStage... stages) {
        for (CrmStage stage : stages) {
            dealService.changeStage(dealId, new ChangeDealStage(stage, stage == CrmStage.LOST ? "PRICE" : null, null, null),
                    actor.getId());
        }
    }

    private void dealTimes(Integer dealId, LocalDateTime created, LocalDateTime closed) {
        sql("UPDATE crm_deals SET created_at = ?, updated_at = ?, closed_at = ?, stage_entered_at = ? WHERE id = ?",
                ts(created), ts(created), ts(closed), ts(closed == null ? created : closed), dealId);
    }

    private static java.sql.Timestamp ts(LocalDateTime value) {
        return value == null ? null : java.sql.Timestamp.valueOf(value);
    }

    private static BigDecimal amount(List<MoneyTotal> money, String currency) {
        return money.stream().filter(m -> currency.equals(m.currency())).map(MoneyTotal::amount).findFirst().orElse(null);
    }

    private static Map<String, Long> stageCounts(FunnelReport report) {
        return report.cohort().stages().stream().collect(Collectors.toMap(StageTouch::stage, StageTouch::deals));
    }

    private void assignment(Integer contactId, User to, String status, LocalDateTime createdAt) {
        LocalDateTime decided = "PENDING".equals(status) ? null : createdAt.plusMinutes(10);
        sql("INSERT INTO crm_lead_assignments (contact_id, to_user_id, via, status, created_at, decided_at) "
                + "VALUES (?, ?, 'ROUTING', ?, ?, ?)", contactId, to.getId(), status, ts(createdAt), ts(decided));
    }

    private void note(Integer contactId, User author, String type, LocalDateTime occurredAt) {
        sql("INSERT INTO crm_notes (contact_id, type, content, author_user_id, occurred_at) VALUES (?, ?, 'x', ?, ?)",
                contactId, type, author.getId(), ts(occurredAt));
    }

    private void taskDone(Integer contactId, User assignee, LocalDateTime doneAt) {
        sql("INSERT INTO crm_tasks (contact_id, title, due_at, assignee_user_id, created_by_user_id, done_at) "
                + "VALUES (?, 'x', ?, ?, ?, ?)", contactId, ts(doneAt.minusDays(1)), assignee.getId(),
                assignee.getId(), ts(doneAt));
    }

    private Integer campaign(User creator) {
        Integer templateId = jdbc.queryForObject("INSERT INTO crm_templates (name, kind, subject, body_markdown, "
                + "created_by_user_id) VALUES (?, 'CAMPAIGN', 's', 'b', ?) RETURNING id", Integer.class,
                "rp-" + uid(), creator.getId());
        return jdbc.queryForObject("INSERT INTO crm_campaigns (name, template_id, filters, status, created_by_user_id) "
                + "VALUES (?, ?, '{}', 'DONE', ?) RETURNING id", Integer.class, "rp-" + uid(), templateId, creator.getId());
    }

    private void message(Integer contactId, Integer campaignId, String direction, String status, LocalDateTime sentAt,
                         LocalDateTime createdAt, Integer sentBy, LocalDateTime repliedAt) {
        sql("INSERT INTO crm_messages (contact_id, campaign_id, direction, status, from_address, subject, "
                        + "sent_by_user_id, sent_at, created_at, replied_at) VALUES (?, ?, ?, ?, 'a@b.c', 's', ?, ?, ?, ?)",
                contactId, campaignId, direction, status, sentBy, ts(sentAt), ts(createdAt), ts(repliedAt));
    }

    // ───────────────────────── phạm vi ─────────────────────────

    @Test
    @DisplayName("Phạm vi 3 tầng: REP chỉ thấy của mình, giám đốc thấy nước, admin/global thấy hết; scope null trả rỗng")
    void scopeHasThreeTiersAndNullIsEmpty() {
        String tag = "rp" + uid();
        User repVn = user("Rep VN", UserRole.SYSTEM_SALES);
        User repSg = user("Rep SG", UserRole.SYSTEM_SALES);
        territory(repVn, "VN", UserRole.SYSTEM_SALES, false);
        territory(repSg, "SG", UserRole.SYSTEM_SALES, false);
        User director = user("GĐ VN", UserRole.SYSTEM_SALES);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);

        Integer cVn = contact(tag, "VN", "Hà Nội", repVn.getId());
        Integer cSg = contact(tag, "SG", null, repSg.getId());
        Integer vnDeal = deal(repVn, cVn, "100", CrmStage.NEW);
        Integer sgDeal = deal(repSg, cSg, "50", CrmStage.NEW);
        dealTimes(vnDeal, at(5, 9), null);
        dealTimes(sgDeal, at(5, 9), null);

        var rep = reportService.pipeline(repVn, guard.scopeOf(repVn), MAR_1, MAR_31, repVn.getId(), null);
        assertEquals(1, rep.open().deals());
        assertEquals(new BigDecimal("100.00"), amount(rep.open().value(), "VND"));

        var repCross = reportService.pipeline(repVn, guard.scopeOf(repVn), MAR_1, MAR_31, repSg.getId(), null);
        assertEquals(0, repCross.open().deals(), "filter owner không vượt được phạm vi");
        assertTrue(repCross.open().value().isEmpty());

        var directorVn = reportService.pipeline(director, guard.scopeOf(director), MAR_1, MAR_31, repVn.getId(), null);
        assertEquals(1, directorVn.open().deals());
        var directorCross = reportService.pipeline(director, guard.scopeOf(director), MAR_1, MAR_31, repSg.getId(), null);
        assertEquals(0, directorCross.open().deals(), "giám đốc VN không thấy deal SG");

        var adminSg = reportService.pipeline(admin, guard.scopeOf(admin), MAR_1, MAR_31, repSg.getId(), null);
        assertEquals(1, adminSg.open().deals());
        assertEquals(new BigDecimal("50.00"), amount(adminSg.open().value(), "USD"));

        var global = reportService.pipeline(repVn, CrmScope.global(null), MAR_1, MAR_31, repSg.getId(), null);
        assertEquals(1, global.open().deals(), "job nền/global thấy hết");

        // country là bộ lọc TUỲ CHỌN, không thay phạm vi: giám đốc VN lọc SG vẫn rỗng; admin lọc VN thấy deal VN.
        assertEquals(0, reportService.pipeline(director, guard.scopeOf(director), MAR_1, MAR_31, repVn.getId(), "SG")
                .open().deals());
        assertEquals(1, reportService.pipeline(admin, guard.scopeOf(admin), MAR_1, MAR_31, repVn.getId(), "VN")
                .open().deals());
        BusinessException badCountry = assertThrows(BusinessException.class,
                () -> reportService.pipeline(admin, guard.scopeOf(admin), MAR_1, MAR_31, null, "NOT-A-COUNTRY"));
        assertEquals("CRM_FILTER_INVALID", badCountry.getErrorCode());

        var none = reportService.pipeline(repVn, null, MAR_1, MAR_31, null, null);
        assertEquals(0, none.open().deals());
        assertTrue(none.open().value().isEmpty());
        assertNull(none.meta().scopeLevel(), "scope null không được mặc định GLOBAL");
        assertEquals(0, reportService.funnel(repVn, null, MAR_1, MAR_31, null, null).cohort().deals());
        assertEquals(0, reportService.activity(repVn, null, MAR_1, MAR_31, null, null, "DAY").totals().contactsNew());
        assertEquals(0, reportService.responseTime(repVn, null, MAR_1, MAR_31, null, null).totals().sample());
    }

    @Test
    @DisplayName("Kho vùng của sales: deal chưa chủ thấy theo subdivision của account; account thiếu subdivision thì không")
    void coverageUsesAccountSubdivisionForUnownedDeals() {
        String tag = "rp" + uid();
        User rep = user("Rep Đà Nẵng", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        rule("VN", "DA-NANG", rep);

        Integer inDaNang = contact(tag, "VN", "Đà Nẵng", null);
        Integer noSubdivision = contact(tag, "VN", null, null);
        Integer visibleAccount = contactRepository.findById(inDaNang).orElseThrow().getAccountId();
        Integer hiddenAccount = contactRepository.findById(noSubdivision).orElseThrow().getAccountId();
        assertEquals("DA-NANG", accountRepository.findById(visibleAccount).orElseThrow().getSubdivisionCode(),
                "fixture phải có account subdivision");
        assertNull(accountRepository.findById(hiddenAccount).orElseThrow().getSubdivisionCode());
        // Tạo khách có thể đã chia chủ cho account (routing); xoá để deal thật sự chưa có chủ.
        sql("UPDATE crm_accounts SET owner_user_id = NULL WHERE id IN (?, ?)", visibleAccount, hiddenAccount);

        LocalDate day = LocalDate.of(2026, 4, 15);
        Integer visibleDeal = unownedDeal(rep, inDaNang, "10");
        Integer hiddenDeal = unownedDeal(rep, noSubdivision, "20");
        LocalDateTime when = LocalDateTime.of(day, LocalTime.of(9, 0));
        dealTimes(visibleDeal, when, null);
        dealTimes(hiddenDeal, when, null);

        var repScope = reportService.pipeline(rep, guard.scopeOf(rep), day, day, null, null);
        assertEquals(1, repScope.open().deals(), "chỉ deal chưa chủ khớp tỉnh của quy tắc vùng");
        assertEquals(new BigDecimal("10.00"), amount(repScope.open().value(), "VND"));
        var global = reportService.pipeline(rep, CrmScope.global(null), day, day, null, null);
        assertTrue(global.open().deals() >= repScope.open().deals() + 1,
                "global phải thấy thêm deal không có subdivision mà REP không thấy");
    }

    // ───────────────────────── kỳ + múi giờ ─────────────────────────

    @Test
    @DisplayName("Kỳ theo ngày ở múi giờ người xem: to bao gồm ngày cuối, biên nửa đêm VN; from>to và quá 366 ngày trả 400")
    void periodFollowsViewerZoneAndValidates() {
        String tag = "rp" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer contactId = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer dealId = deal(rep, contactId, "10", CrmStage.NEW);
        Integer contactEnd = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer dealEnd = deal(rep, contactEnd, "11", CrmStage.NEW);

        // 00:30 và 23:59 ngày 1/3 giờ VN: dùng đúng CrmViewerZone.startOfDay để fixture không tự đoán múi giờ máy chủ.
        LocalDateTime justAfterMidnightVn = CrmViewerZone.startOfDay(MAR_1, VN).plusMinutes(30);
        LocalDateTime endOfDayVn = CrmViewerZone.startOfDay(MAR_1, VN).plusHours(23).plusMinutes(59);
        dealTimes(dealId, justAfterMidnightVn, null);
        dealTimes(dealEnd, endOfDayVn, null);

        var march1 = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1, MAR_1, rep.getId(), null);
        assertEquals(2, march1.flow().created(), "00:30 và 23:59 ngày 1/3 VN đều nằm trong kỳ");
        var feb28 = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1.minusDays(1), MAR_1.minusDays(1),
                rep.getId(), null);
        assertEquals(0, feb28.flow().created(), "không rơi sang ngày 28/2");
        var march2 = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1.plusDays(1), MAR_1.plusDays(1),
                rep.getId(), null);
        assertEquals(0, march2.flow().created(), "23:59 không tràn sang ngày 2/3");

        // Ngày DST 23/25 giờ: khoảng nửa đêm phải dài đúng 23/25 giờ, không cứng 24.
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        ReportWindow spring = new ReportWindow(LocalDate.of(2026, 3, 29), LocalDate.of(2026, 3, 29), berlin);
        ReportWindow autumn = new ReportWindow(LocalDate.of(2026, 10, 25), LocalDate.of(2026, 10, 25), berlin);
        assertEquals(23, Duration.between(spring.fromInclusive(), spring.toExclusive()).toHours());
        assertEquals(25, Duration.between(autumn.fromInclusive(), autumn.toExclusive()).toHours());

        BusinessException reversed = assertThrows(BusinessException.class,
                () -> reportService.pipeline(rep, guard.scopeOf(rep), MAR_31, MAR_1, null, null));
        assertEquals("CRM_REPORT_PERIOD_INVALID", reversed.getErrorCode());

        BusinessException tooLong = assertThrows(BusinessException.class,
                () -> reportService.pipeline(rep, guard.scopeOf(rep), LocalDate.of(2024, 1, 1), LocalDate.of(2025, 12, 31),
                        null, null));
        assertEquals("CRM_REPORT_PERIOD_INVALID", tooLong.getErrorCode(), "731 ngày > 366 phải trả 400");

        LocalDate today = LocalDate.now(VN);
        var defaults = reportService.pipeline(rep, guard.scopeOf(rep), null, null, null, null);
        assertEquals(today.withDayOfMonth(1), defaults.meta().period().from(), "mặc định đầu tháng");
        assertEquals(today, defaults.meta().period().to(), "mặc định tới hôm nay");
        long days = ChronoUnit.DAYS.between(defaults.meta().period().from(),
                defaults.meta().period().to()) + 1;
        assertEquals(defaults.meta().period().from().minusDays(1), defaults.meta().period().previousTo());
        assertEquals(defaults.meta().period().previousTo().minusDays(days - 1), defaults.meta().period().previousFrom(),
                "kỳ trước cùng số ngày");
    }

    // ───────────────────────── tiền + dòng chảy + kỳ trước ─────────────────────────

    @Test
    @DisplayName("Tiền VND/USD tách riêng; flow tạo/WON/LOST, win rate, vòng đời trung bình và previous đúng")
    void moneyAndFlowStaySeparateAndPreviousWorks() {
        String tag = "rp" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer cVn = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer cSg = contact(tag, "SG", null, rep.getId());

        Integer openVnd = deal(rep, cVn, "100", CrmStage.NEW);
        Integer openUsd = deal(rep, cSg, "50", CrmStage.NEW);
        Integer wonVnd = deal(rep, cVn, "200", CrmStage.WON);
        Integer wonUsd = deal(rep, cSg, "300", CrmStage.WON);
        Integer lostVnd = deal(rep, cVn, "70", CrmStage.LOST);
        dealTimes(openVnd, at(1, 9), null);
        dealTimes(openUsd, at(1, 9), null);
        dealTimes(wonVnd, at(5, 9), at(15, 9));      // 10 ngày
        dealTimes(wonUsd, at(1, 9), at(11, 9));      // 10 ngày
        dealTimes(lostVnd, at(2, 9), at(22, 9));     // 20 ngày

        Integer prevOpen = deal(rep, cVn, "5", CrmStage.CONTACTED);
        Integer prevWon = deal(rep, cVn, "90", CrmStage.WON);
        dealTimes(prevOpen, LocalDateTime.of(2026, 2, 1, 9, 0), null);
        dealTimes(prevWon, LocalDateTime.of(2026, 1, 30, 9, 0), LocalDateTime.of(2026, 2, 10, 9, 0)); // 11 ngày

        PipelineReport report = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);

        assertEquals(3, report.open().deals(), "2 deal mở của kỳ này + 1 deal mở còn sót từ kỳ trước");
        assertEquals(new BigDecimal("105.00"), amount(report.open().value(), "VND"));
        assertEquals(new BigDecimal("50.00"), amount(report.open().value(), "USD"));
        assertEquals(2, report.open().value().size(), "không cộng VND với USD");
        var newStage = report.open().stages().stream().filter(s -> s.stage().equals("NEW")).findFirst().orElseThrow();
        assertEquals(new BigDecimal("10.00"), amount(newStage.weighted(), "VND"), "100 × 10%");
        assertEquals(new BigDecimal("5.00"), amount(newStage.weighted(), "USD"), "50 × 10%");

        PipelineFlow flow = report.flow();
        assertEquals(5, flow.created(), "5 deal tạo trong tháng 3");
        assertEquals(2, flow.won());
        assertEquals(1, flow.lost());
        assertEquals(0.666666, flow.winRate().rate(), 1e-6, "2 / (2+1)");
        assertEquals(13.33, flow.averageCycleDays(), 0.01, "(10+10+20)/3");
        assertEquals(new BigDecimal("200.00"), amount(flow.wonValue(), "VND"));
        assertEquals(new BigDecimal("300.00"), amount(flow.wonValue(), "USD"));
        assertEquals(new BigDecimal("70.00"), amount(flow.lostValue(), "VND"));

        assertEquals(2, report.previous().created(), "2 deal tạo trong kỳ trước");
        assertEquals(1, report.previous().won());
        assertEquals(0, report.previous().lost());
        assertEquals(11.0, report.previous().averageCycleDays(), 0.01);
        assertEquals(3, report.deltas().created().absolute(), "5 - 2");
        assertEquals(1.5, report.deltas().created().percent(), 1e-9);
        assertEquals(1, report.deltas().lost().absolute(), "1 - 0");
        assertNull(report.deltas().lost().percent(), "kỳ trước 0 thì phần trăm null");
    }

    // ───────────────────────── funnel ─────────────────────────

    @Test
    @DisplayName("Funnel: cohort theo ngày tạo, chạm đủ giai đoạn, conversion, WON/LOST value, lifecycle snapshot, previous")
    void funnelCountsCohortTouchesAndLifecycle() {
        String tag = "rp" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer cWon = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer cLost = contact(tag, "VN", "Hà Nội", rep.getId());

        Integer won = deal(rep, cWon, "100", CrmStage.NEW);
        advance(won, rep, CrmStage.CONTACTED, CrmStage.DEMO, CrmStage.PROPOSAL, CrmStage.WON);
        dealTimes(won, at(1, 9), at(20, 9));

        Integer lost = deal(rep, cLost, "40", CrmStage.NEW);
        advance(lost, rep, CrmStage.CONTACTED, CrmStage.DEMO);
        dealService.changeStage(lost, new ChangeDealStage(CrmStage.LOST, "PRICE", null, null), rep.getId());
        dealTimes(lost, at(2, 9), at(10, 9));

        Integer prev = deal(rep, cWon, "80", CrmStage.WON);
        dealTimes(prev, LocalDateTime.of(2026, 2, 3, 9, 0), LocalDateTime.of(2026, 2, 20, 9, 0));

        FunnelReport report = reportService.funnel(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        assertEquals(2, report.cohort().deals());
        Map<String, Long> stages = stageCounts(report);
        assertEquals(2, stages.get("NEW"));
        assertEquals(2, stages.get("CONTACTED"));
        assertEquals(2, stages.get("DEMO"));
        assertEquals(1, stages.get("PROPOSAL"));
        assertEquals(1, stages.get("WON"));
        assertEquals(1.0, report.cohort().conversions().stream().filter(c -> c.from().equals("NEW") && c.to().equals("CONTACTED"))
                .findFirst().orElseThrow().rate().rate(), 1e-9);
        assertEquals(0.5, report.cohort().conversions().stream().filter(c -> c.from().equals("DEMO") && c.to().equals("PROPOSAL"))
                .findFirst().orElseThrow().rate().rate(), 1e-9);
        assertEquals(0.5, report.cohort().winRate().rate(), 1e-9);
        assertEquals(new BigDecimal("100.00"), amount(report.cohort().wonValue(), "VND"));
        assertEquals(new BigDecimal("40.00"), amount(report.cohort().lostValue(), "VND"));

        Map<String, Long> lifecycle = report.lifecycle().stream().collect(Collectors.toMap(
                LifecycleCount::lifecycle, LifecycleCount::contacts));
        assertEquals(5, lifecycle.size(), "luôn đủ 5 mức vòng đời");
        assertTrue(lifecycle.get(CrmLifecycle.CUSTOMER.name()) >= 1, "deal WON nâng khách lên CUSTOMER");

        assertEquals(1, report.previous().deals());
        assertEquals(1, report.previous().stages().stream().filter(s -> s.stage().equals("WON")).findFirst().orElseThrow().deals());
        assertEquals(1, report.deltas().deals().absolute());
        assertEquals(1, report.deltas().contacted().absolute(),
                "kỳ trước WON trực tiếp vẫn tính đã chạm CONTACTED theo cumulative highest");
    }

    @Test
    @DisplayName("Funnel cộng dồn: deal nhảy giai đoạn không làm conversion > 1; WON mở lại vẫn tính chạm nhưng không tính winRate/value")
    void funnelCumulativeStagesNeverExceedOneAndWonReopenIsConsistent() {
        String tag = "rp" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);

        Integer skipContact = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer wonContact = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer reopenContact = contact(tag, "VN", "Hà Nội", rep.getId());

        Integer skip = deal(rep, skipContact, "100", CrmStage.NEW);
        advance(skip, rep, CrmStage.PROPOSAL);
        dealTimes(skip, at(1, 9), null);

        Integer won = deal(rep, wonContact, "200", CrmStage.NEW);
        advance(won, rep, CrmStage.CONTACTED, CrmStage.DEMO, CrmStage.PROPOSAL, CrmStage.WON);
        dealTimes(won, at(1, 9), at(20, 9));

        Integer reopen = deal(rep, reopenContact, "300", CrmStage.NEW);
        advance(reopen, rep, CrmStage.WON, CrmStage.PROPOSAL);
        dealTimes(reopen, at(1, 9), null);

        FunnelReport report = reportService.funnel(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        Map<String, Long> stages = stageCounts(report);
        assertEquals(3, stages.get("NEW"));
        assertEquals(3, stages.get("CONTACTED"), "cumulative highest: deal nhảy PROPOSAL tính cả các mốc dưới");
        assertEquals(3, stages.get("DEMO"));
        assertEquals(3, stages.get("PROPOSAL"), "deal nhảy thẳng PROPOSAL vẫn tính");
        assertEquals(2, stages.get("WON"), "deal WON mở lại vẫn đã từng chạm WON");

        for (var conversion : report.cohort().conversions()) {
            assertNotNull(conversion.rate().rate());
            assertTrue(conversion.rate().rate() <= 1.0,
                    conversion.from() + "->" + conversion.to() + " không được vượt 1");
        }
        assertEquals(2.0 / 3, report.cohort().conversions().stream()
                .filter(c -> c.from().equals("NEW") && c.to().equals("WON")).findFirst().orElseThrow()
                .rate().rate(), 1e-9);
        assertEquals(1.0 / 3, report.cohort().winRate().rate(), 1e-9,
                "winRate chỉ tính deal ĐANG WON");
        assertEquals(new BigDecimal("200.00"), amount(report.cohort().wonValue(), "VND"),
                "wonValue cùng định nghĩa với winRate: chỉ deal đang WON");
        assertTrue(report.cohort().lostValue().isEmpty());
    }

    // ───────────────────────── hoạt động ─────────────────────────

    @Test
    @DisplayName("Activity: khách mới, lead gán/nhận/từ chối/quá hạn, thư 1:1/campaign/reply, note/call, task, deal; snapshot và series")
    void activityTotalsSnapshotByOwnerAndSeries() {
        String tag = "rp" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);

        Integer newContact = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer assign1 = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer assign2 = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer assign3 = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer claimed = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer pending = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer stale = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer messageContact = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer dealContact = contact(tag, "VN", "Hà Nội", rep.getId());

        sql("UPDATE crm_contacts SET created_at = ? WHERE id = ?", ts(at(5, 9)), newContact);
        assignment(assign1, rep, "ACCEPTED", at(2, 9));
        assignment(assign2, rep, "DECLINED", at(3, 9));
        assignment(assign3, rep, "EXPIRED", at(4, 9));
        // CLAIM = sales tự nhận, ACCEPTED ngay và không có hạn nhận. Không được làm phồng mẫu số tỷ lệ nhận.
        sql("INSERT INTO crm_lead_assignments (contact_id, to_user_id, via, status, created_at, decided_at) "
                + "VALUES (?, ?, 'CLAIM', 'ACCEPTED', ?, ?)", claimed, rep.getId(), ts(at(2, 9)), ts(at(2, 10)));
        sql("UPDATE crm_contacts SET assignment_status = 'PENDING', accept_expires_at = ? WHERE id = ?",
                ts(LocalDateTime.now().minusHours(1)), pending);
        sql("UPDATE crm_contacts SET assignment_status = 'ACCEPTED', last_activity_at = ?, stage = 'NEW' WHERE id = ?",
                ts(LocalDateTime.now().minusDays(30)), stale);

        note(messageContact, rep, "NOTE", at(6, 10));
        note(messageContact, rep, "CALL", at(6, 11));
        taskDone(messageContact, rep, at(7, 9));

        Integer campaignId = campaign(rep);
        message(messageContact, null, "OUT", "SENT", at(8, 9), at(8, 9), rep.getId(), null);
        message(messageContact, campaignId, "OUT", "DELIVERED", at(9, 9), at(9, 9), rep.getId(), null);
        message(messageContact, null, "IN", "RECEIVED", null, at(10, 9), null, null);

        Integer created = deal(rep, dealContact, "10", CrmStage.NEW);
        Integer won = deal(rep, dealContact, "20", CrmStage.WON);
        dealTimes(created, at(11, 9), null);
        dealTimes(won, at(12, 9), at(25, 9));

        ActivityReport report = reportService.activity(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null, "DAY");
        var t = report.totals();
        assertEquals(1, t.contactsNew());
        assertEquals(3, t.leadsAssigned(), "CLAIM không phải lần giao có hạn nhận");
        assertEquals(1, t.leadsAccepted(), "CLAIM ACCEPTED không được tính vào tỷ lệ nhận");
        assertEquals(1, t.leadsDeclined());
        assertEquals(1, t.leadsExpired());
        assertEquals(1, t.oneToOne());
        assertEquals(1, t.campaign());
        assertEquals(1, t.replies());
        assertEquals(1, t.notes());
        assertEquals(1, t.calls());
        assertEquals(1, t.tasksDone());
        assertEquals(2, t.dealsCreated());
        assertEquals(1, t.dealsWon());

        assertEquals(1.0 / 3, report.rates().leadAcceptance().rate(), 1e-9);
        assertEquals(1.0 / 3, report.rates().leadDecline().rate(), 1e-9);
        assertEquals(1.0 / 3, report.rates().leadExpiry().rate(), 1e-9);
        assertEquals(1.0, report.rates().reply().rate(), 1e-9,
                "1 khách có thư đến / 1 khách có thư đi, không chia theo số thư");

        assertEquals(1, report.snapshot().pending());
        assertEquals(1, report.snapshot().overdue());
        assertEquals(1, report.snapshot().stale());

        assertEquals(1, report.byOwner().size());
        assertEquals(rep.getId(), report.byOwner().get(0).userId());
        assertEquals(1, report.byOwner().get(0).counts().dealsWon());

        assertEquals(31, report.series().size(), "DAY trả đủ 31 ngày của tháng 3");
        long seriesContacts = report.series().stream().mapToLong(p -> p.counts().contactsNew()).sum();
        assertEquals(1, seriesContacts);
        assertEquals(0, report.previous().contactsNew());
        assertEquals(1, report.deltas().contactsNew().absolute());
        assertNull(report.deltas().contactsNew().percent(), "kỳ trước 0 thì phần trăm null");
    }

    @Test
    @DisplayName("Tỷ lệ trả lời = khách vừa IN vừa OUT / khách có OUT: 2 khách IN (1 IN-only) / 1 khách OUT = 1.0")
    void replyRateIsIntersectionOfInboundAndOutboundContacts() {
        String tag = "rp" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer replied = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer inboundOnly = contact(tag, "VN", "Hà Nội", rep.getId());

        // Khách A vừa nhận vừa trả lời (2 thư đến để chứng minh không đếm theo số thư).
        message(replied, null, "IN", "RECEIVED", null, at(3, 9), null, null);
        message(replied, null, "IN", "RECEIVED", null, at(3, 10), null, null);
        message(replied, null, "OUT", "SENT", at(2, 9), at(2, 9), rep.getId(), null);
        // Khách B chỉ có thư đến, không có thư đi trong kỳ: không được vào tử số.
        message(inboundOnly, null, "IN", "RECEIVED", null, at(3, 11), null, null);

        ActivityReport report = reportService.activity(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null, "DAY");
        assertEquals(3, report.totals().replies());
        assertEquals(1, report.totals().oneToOne());
        assertEquals(1, report.rates().reply().part(), "chỉ khách A vừa IN vừa OUT");
        assertEquals(1, report.rates().reply().whole(), "chỉ khách A có OUT");
        assertEquals(1.0, report.rates().reply().rate(), 1e-9);
        assertTrue(report.rates().reply().rate() <= 1.0, "reply rate không được vượt 1");
    }

    // ───────────────────────── SLA / response time ─────────────────────────

    @Test
    @DisplayName("SLA: MET/BREACHED, tỷ lệ đạt, p50/p90 bỏ mẫu null, đang chạy/quá hạn, theo sales/nước, reply chiến dịch")
    void responseTimeComputesPercentilesAndSnapshot() {
        String tag = "rp" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);

        Integer met10 = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer met20 = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer breached40 = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer breachedNull = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer runningOverdue = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer runningFuture = contact(tag, "VN", "Hà Nội", rep.getId());

        sla(met10, "MET", at(1, 9), at(1, 9).plusMinutes(10), null);
        sla(met20, "MET", at(1, 9), at(1, 9).plusMinutes(20), null);
        sla(breached40, "BREACHED", at(1, 9), at(1, 9).plusMinutes(40), at(1, 9).plusMinutes(40));
        sla(breachedNull, "BREACHED", at(1, 9), null, at(2, 9));
        sql("UPDATE crm_contacts SET sla_status = 'RUNNING', sla_started_at = ?, sla_due_at = ? WHERE id = ?",
                ts(LocalDateTime.now().minusHours(2)), ts(LocalDateTime.now().minusHours(1)), runningOverdue);
        sql("UPDATE crm_contacts SET sla_status = 'RUNNING', sla_started_at = ?, sla_due_at = ? WHERE id = ?",
                ts(LocalDateTime.now()), ts(LocalDateTime.now().plusHours(6)), runningFuture);

        Integer prevMet = contact(tag, "VN", "Hà Nội", rep.getId());
        sla(prevMet, "MET", LocalDateTime.of(2026, 2, 1, 9, 0),
                LocalDateTime.of(2026, 2, 1, 9, 5), null);

        Integer campaignId = campaign(rep);
        message(met10, campaignId, "OUT", "DELIVERED", at(3, 10), at(3, 10), rep.getId(), at(3, 10).plusMinutes(30));
        message(met20, campaignId, "OUT", "DELIVERED", at(3, 10), at(3, 10), rep.getId(), at(3, 11));

        ResponseTimeReport report = reportService.responseTime(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        SlaTotals totals = report.totals();
        assertEquals(4, totals.sample());
        assertEquals(2, totals.met());
        assertEquals(2, totals.breached());
        assertEquals(0.5, totals.passRate().rate(), 1e-9);
        assertEquals(20.0, totals.p50Minutes(), 1e-9, "mẫu null không được tính thành 0");
        assertEquals(36.0, totals.p90Minutes(), 1e-9);
        assertEquals(2, totals.running());
        assertEquals(1, totals.overdue());

        assertEquals(1, report.byOwner().size());
        assertEquals(rep.getId().toString(), report.byOwner().get(0).key());
        assertEquals(4, report.byOwner().get(0).sample());
        assertEquals(20.0, report.byOwner().get(0).p50Minutes(), 1e-9);
        assertEquals(1, report.byCountry().size());
        assertEquals("VN", report.byCountry().get(0).key());
        assertEquals(20.0, report.byCountry().get(0).p50Minutes(), 1e-9);

        assertEquals(2, report.campaignReplies().sample());
        assertEquals(45.0, report.campaignReplies().p50Minutes(), 1e-9);
        assertEquals(57.0, report.campaignReplies().p90Minutes(), 1e-9);

        assertEquals(1, report.previous().sample());
        assertEquals(5.0, report.previous().p50Minutes(), 1e-9);
        assertEquals(3, report.deltas().sample().absolute());
        assertEquals(15.0, report.deltas().p50Change(), 1e-9);
    }

    private void sla(Integer contactId, String status, LocalDateTime started, LocalDateTime firstResponse,
                     LocalDateTime breachedAt) {
        sql("UPDATE crm_contacts SET sla_status = ?, sla_started_at = ?, sla_due_at = ?, first_response_at = ?, "
                        + "sla_breached_at = ? WHERE id = ?", status, ts(started), ts(started.plusHours(6)),
                ts(firstResponse), ts(breachedAt), contactId);
    }

    // ───────────────────────── rỗng ─────────────────────────

    @Test
    @DisplayName("Không có dữ liệu: mảng tiền rỗng, tỷ lệ null, không chia cho 0")
    void emptyReportsUseEmptyArraysAndNullRates() {
        String tag = "rp" + uid();
        User rep = user("Rep rỗng", UserRole.SYSTEM_SALES);
        User other = user("Rep khác", UserRole.SYSTEM_SALES);
        territory(other, "SG", UserRole.SYSTEM_SALES, false);
        Integer otherContact = contact(tag, "SG", null, other.getId());
        Integer otherDeal = deal(other, otherContact, "99", CrmStage.WON);
        dealTimes(otherDeal, at(2, 9), at(3, 9));

        var pipeline = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        assertEquals(0, pipeline.open().deals());
        assertTrue(pipeline.open().value().isEmpty());
        assertTrue(pipeline.flow().wonValue().isEmpty());
        assertNull(pipeline.flow().winRate().rate());
        assertNull(pipeline.flow().averageCycleDays());

        var funnel = reportService.funnel(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        assertEquals(0, funnel.cohort().deals());
        assertTrue(funnel.cohort().wonValue().isEmpty());
        assertNull(funnel.cohort().winRate().rate());
        assertEquals(5, funnel.cohort().stages().size());
        assertTrue(funnel.lifecycle().stream().allMatch(l -> l.contacts() == 0));

        var activity = reportService.activity(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null, "MONTH");
        assertEquals(0, activity.totals().contactsNew());
        assertNull(activity.rates().leadAcceptance().rate());
        assertNull(activity.rates().reply().rate());
        assertTrue(activity.byOwner().isEmpty());
        assertEquals(1, activity.series().size(), "MONTH: một điểm cho tháng 3");

        var response = reportService.responseTime(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        assertEquals(0, response.totals().sample());
        assertNull(response.totals().passRate().rate());
        assertNull(response.totals().p50Minutes());
        assertTrue(response.byOwner().isEmpty());
        assertFalse(response.meta().period().from().isAfter(response.meta().period().to()));
    }

    @Test
    @DisplayName("Nhóm thời gian lạ bị từ chối thay vì rơi về mặc định")
    void invalidGranularityIsRejected() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        BusinessException e = assertThrows(BusinessException.class,
                () -> reportService.activity(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null, "YEAR"));
        assertEquals("CRM_REPORT_GRANULARITY_INVALID", e.getErrorCode());
    }
}
