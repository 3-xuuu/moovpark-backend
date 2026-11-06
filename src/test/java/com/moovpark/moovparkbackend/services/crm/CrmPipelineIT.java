package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask;
import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.DealRow;
import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.StageSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.services.crm.CrmPipelineService.DealFilter;
import com.moovpark.moovparkbackend.services.crm.CrmPipelineService.DealSort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Phễu deal (Phase 4): tóm tắt, bảng có lọc, nguội, chưa có bước tiếp theo, phạm vi. Mỗi test tạo một sales riêng và lọc theo người đó. */
class CrmPipelineIT extends CrmScopeTestSupport {

    @Autowired CrmDealService dealService;
    @Autowired CrmPipelineService pipelineService;
    @Autowired CrmActivityService activityService;
    @Autowired CrmAccountRepository accountRepository;

    /** Tạo khách + trung tâm riêng ở {@code country}, rồi một deal của {@code rep} ở {@code stage}. */
    private Integer deal(User rep, String country, String center, BigDecimal value, CrmStage stage) {
        Integer contactId = contactService.create(new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact(
                "pl-" + uid() + "@example.com", center, "Lan", null, null, country, "test")).id();
        var account = accountRepository.findById(contactRepository.findById(contactId).orElseThrow().getAccountId()).orElseThrow();
        Integer dealId = dealService.create(account, new CreateDeal(contactId, rep.getId(), value, null, null), rep.getId(), CrmScope.global(null)).deal().id();
        if (stage != CrmStage.NEW) {
            dealService.changeStage(dealId, new ChangeDealStage(stage, stage == CrmStage.LOST ? "PRICE" : null, null, null), rep.getId());
        }
        return dealId;
    }

    private DealFilter ofOwner(User rep) {
        return new DealFilter(null, rep.getId(), false, false, null, false, false, null);
    }

    private StageSummary stage(com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.PipelineSummary s, CrmStage st) {
        return s.stages().stream().filter(x -> x.stage() == st).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Tóm tắt: số deal, tiền tách VND/USD (không cộng lẫn), trọng số theo xác suất giai đoạn")
    void summaryKeepsCurrenciesApart() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        deal(rep, "VN", "TT a " + uid(), new BigDecimal("100"), CrmStage.NEW);
        deal(rep, "NZ", "TT b " + uid(), new BigDecimal("50"), CrmStage.NEW);
        deal(rep, "VN", "TT c " + uid(), new BigDecimal("200"), CrmStage.DEMO);
        deal(rep, "VN", "TT d " + uid(), new BigDecimal("300"), CrmStage.WON);

        var summary = pipelineService.summary(ofOwner(rep), CrmScope.global(null));
        var neu = stage(summary, CrmStage.NEW);
        assertEquals(2, neu.deals());
        assertEquals(2, neu.totals().size(), "VND và USD là hai dòng riêng");
        assertEquals(0, new BigDecimal("100").compareTo(neu.totals().stream().filter(t -> t.currency().equals("VND")).findFirst().orElseThrow().total()));
        assertEquals(0, new BigDecimal("50").compareTo(neu.totals().stream().filter(t -> t.currency().equals("USD")).findFirst().orElseThrow().total()));
        var demo = stage(summary, CrmStage.DEMO);
        assertEquals(1, demo.deals());
        assertEquals(0, new BigDecimal("100.00").compareTo(demo.totals().get(0).weighted()), "200 × 50% = 100");
        assertEquals(1, stage(summary, CrmStage.WON).deals());
        assertEquals(0, stage(summary, CrmStage.LOST).deals());
    }

    @Test
    @DisplayName("Nguội: quá số ngày của giai đoạn thì tính; khách chính có hoạt động thì đồng hồ chạy lại; WON không nguội")
    void rottingResetsOnActivity() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer old = deal(rep, "VN", "TT nguội " + uid(), new BigDecimal("10"), CrmStage.DEMO);
        deal(rep, "VN", "TT tươi " + uid(), new BigDecimal("10"), CrmStage.DEMO);
        Integer won = deal(rep, "VN", "TT thắng " + uid(), new BigDecimal("10"), CrmStage.WON);
        jdbc.update("UPDATE crm_deals SET stage_entered_at = now() - interval '30 days' WHERE id IN (?, ?)", old, won);

        assertEquals(1, stage(pipelineService.summary(ofOwner(rep), CrmScope.global(null)), CrmStage.DEMO).rotting());
        assertEquals(0, stage(pipelineService.summary(ofOwner(rep), CrmScope.global(null)), CrmStage.WON).rotting(), "WON không nguội");
        var rottingOnly = pipelineService.list(new DealFilter(null, rep.getId(), false, false, null, true, false, null),
                CrmScope.global(null), 0, 25, DealSort.UPDATED, Sort.Direction.DESC);
        assertEquals(List.of(old), rottingOnly.items().stream().map(DealRow::dealId).toList());
        assertTrue(rottingOnly.items().get(0).rotting());

        // Khách chính vừa có hoạt động: đồng hồ chạy lại.
        jdbc.update("UPDATE crm_contacts SET last_activity_at = now() WHERE id = (SELECT primary_contact_id FROM crm_deals WHERE id = ?)", old);
        assertEquals(0, stage(pipelineService.summary(ofOwner(rep), CrmScope.global(null)), CrmStage.DEMO).rotting());
    }

    @Test
    @DisplayName("Chưa có bước tiếp theo: không có việc mở và không có hẹn liên hệ lại; có việc hoặc hẹn thì hết cờ")
    void noNextStep() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer bare = deal(rep, "VN", "TT trống " + uid(), new BigDecimal("1"), CrmStage.NEW);
        Integer withTask = deal(rep, "VN", "TT việc " + uid(), new BigDecimal("1"), CrmStage.NEW);
        Integer withFollowUp = deal(rep, "VN", "TT hẹn " + uid(), new BigDecimal("1"), CrmStage.NEW);
        Integer contactOfTask = contactIdOf(withTask);
        activityService.createTask(contactOfTask, new CreateTask("Gọi lại", LocalDateTime.now().plusDays(2), rep.getId()), rep.getId());
        jdbc.update("UPDATE crm_contacts SET next_follow_up_at = now() + interval '3 days' WHERE id = ?", contactIdOf(withFollowUp));

        var only = pipelineService.list(new DealFilter(null, rep.getId(), false, false, null, false, true, null),
                CrmScope.global(null), 0, 25, DealSort.UPDATED, Sort.Direction.DESC);
        assertEquals(List.of(bare), only.items().stream().map(DealRow::dealId).toList());
        assertEquals(1, stage(pipelineService.summary(ofOwner(rep), CrmScope.global(null)), CrmStage.NEW).noNextStep());

        var all = pipelineService.list(ofOwner(rep), CrmScope.global(null), 0, 25, DealSort.UPDATED, Sort.Direction.DESC).items();
        DealRow task = all.stream().filter(r -> r.dealId().equals(withTask)).findFirst().orElseThrow();
        assertFalse(task.noNextStep());
        assertTrue(task.nextStepAt() != null);
    }

    @Test
    @DisplayName("Bảng: lọc giai đoạn và tên trung tâm, sắp theo giá trị, phân trang có tổng; cột sắp xếp lạ bị từ chối")
    void listFiltersSortsAndPages() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String tag = uid();
        deal(rep, "VN", "Sao Mai " + tag, new BigDecimal("300"), CrmStage.DEMO);
        deal(rep, "VN", "Sao Mai " + tag + " 2", new BigDecimal("100"), CrmStage.DEMO);
        deal(rep, "VN", "Khác " + uid(), new BigDecimal("200"), CrmStage.NEW);

        var byName = pipelineService.list(new DealFilter(Set.of(CrmStage.DEMO), rep.getId(), false, false, null, false, false, "sao mai " + tag),
                CrmScope.global(null), 0, 25, DealSort.VALUE, Sort.Direction.ASC);
        assertEquals(2, byName.total());
        assertEquals(List.of(new BigDecimal("100.00"), new BigDecimal("300.00")), byName.items().stream().map(DealRow::value).toList());

        var page = pipelineService.list(ofOwner(rep), CrmScope.global(null), 0, 2, DealSort.VALUE, Sort.Direction.DESC);
        assertEquals(3, page.total());
        assertEquals(2, page.items().size());
        assertEquals(0, new BigDecimal("300").compareTo(page.items().get(0).value()));

        assertThrows(BusinessException.class, () -> CrmPipelineService.parseSort("password"));
        assertEquals(DealSort.VALUE, CrmPipelineService.parseSort("value"));
    }

    @Test
    @DisplayName("Phạm vi: sales khác không thấy deal của người này trong tóm tắt lẫn bảng; mine chỉ lấy deal của mình")
    void scopeHidesOtherRepsDeals() {
        User a = user("A", UserRole.SYSTEM_SALES);
        User b = user("B", UserRole.SYSTEM_SALES);
        Integer ofA = deal(a, "VN", "TT của A " + uid(), new BigDecimal("5"), CrmStage.NEW);
        Integer ofB = deal(b, "VN", "TT của B " + uid(), new BigDecimal("7"), CrmStage.NEW);

        // Không có vùng nào: chỉ thấy deal do chính mình phụ trách.
        var forA = pipelineService.list(new DealFilter(null, null, false, false, Set.of("VN"), false, false, null),
                guard.scopeOf(a), 0, 100, DealSort.UPDATED, Sort.Direction.DESC).items().stream().map(DealRow::dealId).toList();
        assertTrue(forA.contains(ofA));
        assertFalse(forA.contains(ofB));

        var summaryForA = pipelineService.summary(new DealFilter(null, null, false, false, Set.of("VN"), false, false, null), guard.scopeOf(a));
        assertEquals(1, stage(summaryForA, CrmStage.NEW).deals());

        var mine = pipelineService.list(new DealFilter(null, null, true, false, null, false, false, null),
                guard.scopeOf(b), 0, 100, DealSort.UPDATED, Sort.Direction.DESC).items().stream().map(DealRow::dealId).toList();
        assertEquals(List.of(ofB), mine);
    }

    @Test
    @DisplayName("PATCH stage WON kèm wonValue ghi đè giá trị dự kiến")
    void wonValueOverridesExpected() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer id = deal(rep, "VN", "TT chốt " + uid(), new BigDecimal("100"), CrmStage.PROPOSAL);
        var won = dealService.changeStage(id, new ChangeDealStage(CrmStage.WON, null, null, null, new BigDecimal("150")), rep.getId());
        assertEquals(0, new BigDecimal("150").compareTo(won.deal().value()));
        assertEquals(CrmStage.WON, won.deal().stage());
        // Sự kiện giai đoạn mang giá trị THỰC CHỐT (báo cáo đọc số này), không phải giá trị dự kiến cũ.
        assertEquals(0, new BigDecimal("150").compareTo(jdbc.queryForObject(
                "SELECT value FROM crm_deal_stage_events WHERE deal_id = ? AND to_stage = 'WON'", BigDecimal.class, id)));
        // Bấm lại trên deal đã WON với giá trị khác: không lặng lẽ đổi giá trị đã chốt.
        var again = dealService.changeStage(id, new ChangeDealStage(CrmStage.WON, null, null, null, new BigDecimal("999")), rep.getId());
        assertEquals(0, new BigDecimal("150").compareTo(again.deal().value()));
    }

    @Test
    @DisplayName("Tóm tắt theo cờ nguội: số trên đầu cột khớp với các deal nguội trong cột")
    void summaryHonoursRottingFlag() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer stale = deal(rep, "VN", "TT nguội " + uid(), new BigDecimal("10"), CrmStage.DEMO);
        deal(rep, "VN", "TT tươi " + uid(), new BigDecimal("20"), CrmStage.DEMO);
        jdbc.update("UPDATE crm_deals SET stage_entered_at = now() - interval '30 days' WHERE id = ?", stale);

        var all = pipelineService.summary(ofOwner(rep), CrmScope.global(null));
        var onlyStale = pipelineService.summary(new DealFilter(null, rep.getId(), false, false, null, true, false, null), CrmScope.global(null));
        assertEquals(2, stage(all, CrmStage.DEMO).deals());
        assertEquals(1, stage(onlyStale, CrmStage.DEMO).deals());
        assertEquals(0, new BigDecimal("10").compareTo(stage(onlyStale, CrmStage.DEMO).totals().get(0).total()));
    }

    private Integer contactIdOf(Integer dealId) {
        return jdbc.queryForObject("SELECT primary_contact_id FROM crm_deals WHERE id = ?", Integer.class, dealId);
    }
}
