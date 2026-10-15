package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointRewardRule;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PointRewardRuleType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PointRewardRuleRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.points.PointRewardJob;
import com.moovpark.moovparkbackend.services.points.PointRewardService.GrantOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm §7.15: đóng ví điểm (hoàn hàng loạt + bảng kê hoàn tiền) và luật thưởng theo báo cáo học tập.
 */
class PointCloseOutFlowIT extends RoleAuditTestSupport {

    private static final String PROGRAM = "\"unitName\":\"điểm\",\"faceValue\":1000,\"bonusExpiryDays\":90";

    @Autowired ObjectMapper objectMapper;
    @Autowired PointWalletRepository walletRepository;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
    @Autowired PointRewardRuleRepository ruleRepository;
    @Autowired PointRewardJob rewardJob;
    @Autowired ReportRepository reportRepository;
    @Autowired ReportTemplateRepository templateRepository;

    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Đóng ví: phải tắt chương trình trước, chỉ chủ; hoàn mọi ví, huỷ lần nạp chờ, bảng kê có dòng hoàn; bấm lại không hoàn lần hai")
    void closeOut() throws Exception {
        Shop s = shop("PtClose");
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + parentId
                + ",\"packageId\":" + s.packageId() + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                s.owner(), 201);
        call(post("/api/app/points/topups").content("{\"packageId\":" + s.packageId() + "}"), parent, 201);

        String reason = "{\"reason\":\"Tổ hợp đóng cửa\"}";
        assertEquals("POINT_CLOSEOUT_PROGRAM_ON",
                json(call(post("/api/partner/points/close-out").content(reason), s.owner(), 400)).get("errorCode").asText());
        call(put("/api/partner/points/program").content("{\"enabled\":false," + PROGRAM + "}"), s.owner(), 200);

        JsonNode preview = json(call(get("/api/partner/points/close-out"), s.owner(), 200));
        assertThat(preview.get("programEnabled").asBoolean()).isFalse();
        assertEquals(1, preview.get("walletsWithBalance").asInt());
        assertEquals(500, preview.get("paidPoints").asInt());
        assertEquals(50, preview.get("bonusPoints").asInt());
        assertEquals(1, preview.get("pendingTopups").asInt());

        User accountant = staffOf(s.complex(), StaffRole.ACCOUNTANT);
        call(post("/api/partner/points/close-out").content(reason), accountant, 403);

        JsonNode result = json(call(post("/api/partner/points/close-out").content(reason), s.owner(), 200));
        assertEquals(1, result.get("refundedWallets").asInt());
        assertEquals(500, result.get("refundedPaidPoints").asInt());
        assertEquals(0, result.get("refundAmount").decimalValue().compareTo(new java.math.BigDecimal("500000")));
        assertEquals(50, result.get("cancelledBonusPoints").asInt());
        assertEquals(1, result.get("cancelledTopups").asInt());
        assertThat(walletRepository.findAll().stream().filter(w -> w.getRootPartnerId().equals(s.complex().getId())))
                .allMatch(w -> w.getPaidBalance() == 0 && w.getBonusBalance() == 0);

        // §7.17: doanh thu đã ghi lúc nạp — hoàn tiền ghi dòng âm.
        assertEquals(0, new java.math.BigDecimal("-500000").compareTo(jdbcTemplate.queryForObject(
                "SELECT SUM(gross_amount) FROM revenue_ledger WHERE complex_id = ? AND source_type = 'POINT_REFUND'",
                java.math.BigDecimal.class, s.complex().getId())));

        JsonNode again = json(call(post("/api/partner/points/close-out").content(reason), s.owner(), 200));
        assertEquals(0, again.get("refundedWallets").asInt());

        MvcResult csv = call(get("/api/partner/points/refunds/export"), accountant, 200);
        String body = csv.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(body.lines().count()).isEqualTo(2);
        assertThat(body).contains("PARENT").contains(",500,500000.00,VND,50,").contains("Đóng ví điểm: Tổ hợp đóng cửa");
    }

    @Test
    @DisplayName("Thưởng theo báo cáo học tập: chỉ báo cáo đã duyệt, điểm chung đạt ngưỡng; chạy lại không thưởng lần hai")
    void reportRule() throws Exception {
        Shop s = shop("PtReport");
        call(post("/api/partner/points/rewards/rules")
                .content("{\"ruleType\":\"REPORT_SCORE\",\"points\":15,\"minScorePercent\":80}"), s.owner(), 200);
        PointRewardRule rule = ruleRepository.findByRootPartnerIdOrderByIdAsc(s.complex().getId()).stream()
                .filter(r -> r.getRuleType() == PointRewardRuleType.REPORT_SCORE).findFirst().orElseThrow();
        assertEquals(80, rule.getMinScorePercent());

        ReportTemplate template = template(s.complex());
        List<ReportTemplateCriterion> c = template.getSections().get(0).getCriteria();
        ClassEntity clazz = classOf(s.complex());
        // 2 sao 5/5 + ô tick = 100%; 4/5 + 4/5 + không tick = 53%; chưa duyệt thì không xét.
        Student good = reported(s, clazz, template, "APPROVED", c, "5", "5", "1");
        Student weak = reported(s, clazz, template, "APPROVED", c, "4", "4", null);
        Student pending = reported(s, clazz, template, "PENDING", c, "5", "5", "1");

        Map<GrantOutcome, Integer> first = new EnumMap<>(GrantOutcome.class);
        rewardJob.runReport(rule, LocalDateTime.now().minusDays(7), first);
        assertEquals(1, first.get(GrantOutcome.GRANTED));
        Map<GrantOutcome, Integer> again = new EnumMap<>(GrantOutcome.class);
        rewardJob.runReport(rule, LocalDateTime.now().minusDays(7), again);
        assertEquals(1, again.get(GrantOutcome.ALREADY_GRANTED));
        assertEquals(15, bonusOfParent(good));
        assertEquals(0, bonusOfParent(weak));
        assertEquals(0, bonusOfParent(pending));
    }

    // ─────────────────────────── helpers ───────────────────────────

    private record Shop(Partner complex, User owner, int packageId) {}

    private Shop shop(String name) throws Exception {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true," + PROGRAM + "}"), owner, 200);
        int pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}"), owner, 201)).get("id").asInt();
        return new Shop(complex, owner, pkg);
    }

    private ReportTemplate template(Partner root) {
        ReportTemplateSection section = ReportTemplateSection.builder().heading("Kỹ năng").sortOrder(0)
                .criteria(new ArrayList<>(List.of(
                        ReportTemplateCriterion.builder().label("Dẫn bóng").ratingType("STARS").sortOrder(0).build(),
                        ReportTemplateCriterion.builder().label("Chuyền bóng").ratingType("SCALE_1_5").sortOrder(1).build(),
                        ReportTemplateCriterion.builder().label("Đúng giờ").ratingType("CHECK").sortOrder(2).build(),
                        ReportTemplateCriterion.builder().label("Nhận xét").ratingType("TEXT").sortOrder(3).build())))
                .build();
        return templateRepository.save(ReportTemplate.builder().rootTenantId(root.getId()).title("Báo cáo kỳ")
                .sections(new ArrayList<>(List.of(section))).build());
    }

    private Student reported(Shop s, ClassEntity clazz, ReportTemplate template, String status,
                             List<ReportTemplateCriterion> c, String v0, String v1, String v2) {
        Student st = studentOf(s.complex(), parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId());
        List<ReportDetailInfo> results = new ArrayList<>();
        results.add(new ReportDetailInfo(null, null, c.get(0).getId(), null, "Dẫn bóng", v0));
        results.add(new ReportDetailInfo(null, null, c.get(1).getId(), null, "Chuyền bóng", v1));
        if (v2 != null) results.add(new ReportDetailInfo(null, null, c.get(2).getId(), null, "Đúng giờ", v2));
        results.add(new ReportDetailInfo(null, null, c.get(3).getId(), null, "Nhận xét", "Tốt"));
        reportRepository.save(Report.builder().rootTenantId(s.complex().getId()).classId(clazz.getId())
                .studentId(st.getId()).reportTemplateId(template.getId()).status(status)
                .approvedAt("APPROVED".equals(status) ? LocalDateTime.now().minusHours(1) : null)
                .results(results).build());
        return st;
    }

    private int bonusOfParent(Student s) {
        return walletRepository.findAll().stream()
                .filter(w -> w.getRootPartnerId().equals(s.getRootTenantId()))
                .filter(w -> w.getOwnerType() == PointWalletOwnerType.PARENT)
                .filter(w -> w.getOwnerId().equals(s.getParentId()))
                .mapToInt(w -> w.getBonusBalance()).sum();
    }

    private MvcResult call(MockHttpServletRequestBuilder request, User as, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(request
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON))
                .andReturn();
        String content = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(expectedStatus, result.getResponse().getStatus(), () -> "Response body: " + content);
        return result;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
}
