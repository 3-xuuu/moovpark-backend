package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointRewardRule;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PointRewardRuleType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.AssignmentRepository;
import com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.PointRewardRuleRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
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
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm W6 đợt 3 (docs/WALLET_POINTS_PLAN.md §7.14): chiến dịch thưởng khi nạp, giáo viên thưởng tay, thưởng theo
 * điểm chấm bài.
 */
class PointRewardsW6bFlowIT extends RoleAuditTestSupport {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Autowired ObjectMapper objectMapper;
    @Autowired PointRewardJob rewardJob;
    @Autowired PointRewardRuleRepository ruleRepository;
    @Autowired AssignmentRepository assignmentRepository;
    @Autowired AssignmentSubmissionRepository submissionRepository;
    @Autowired PointWalletRepository walletRepository;

    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Chiến dịch: +20% khi đang chạy, chỉ lần nạp đầu cho chiến dịch 'lần đầu', lấy cái có lợi nhất, hết hạn thì thôi")
    void topupCampaigns() throws Exception {
        Shop s = shop("PtCamp");
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        LocalDateTime now = LocalDateTime.now();

        call(post("/api/partner/points/campaigns").content(campaign("Tuần lễ vàng", "\"bonusPercent\":20", false,
                now.minusDays(1), now.plusDays(1))), s.owner(), 200);
        call(post("/api/partner/points/campaigns").content(campaign("Lần đầu", "\"bonusPoints\":150", true,
                now.minusDays(1), now.plusDays(1))), s.owner(), 200);
        call(post("/api/partner/points/campaigns").content(campaign("Đã qua", "\"bonusPercent\":200", false,
                now.minusDays(10), now.minusDays(5))), s.owner(), 200);
        call(post("/api/partner/points/campaigns").content(campaign("Sai", "\"bonusPercent\":20,\"bonusPoints\":5", false,
                now, now.plusDays(1))), s.owner(), 400);

        // Lần đầu: "Lần đầu" (+150) có lợi hơn 20% của 500 (+100).
        JsonNode pkg = json(call(get("/api/app/points/packages"), parent, 200)).get(0);
        assertEquals(150, pkg.get("campaignBonusPoints").asInt());
        call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + parentId
                + ",\"packageId\":" + s.packageId() + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                s.owner(), 201);
        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertEquals(500, wallet.get("paidBalance").asInt());
        assertEquals(50 + 150, wallet.get("bonusBalance").asInt());

        // Lần sau: chỉ còn 20%.
        assertEquals(100, json(call(get("/api/app/points/packages"), parent, 200)).get(0).get("campaignBonusPoints").asInt());
        JsonNode topup = json(call(post("/api/app/points/topups").content("{\"packageId\":" + s.packageId() + "}"), parent, 201));
        assertEquals(50 + 100, topup.get("bonusPoints").asInt());

        JsonNode list = json(call(get("/api/partner/points/campaigns"), s.owner(), 200));
        assertThat(list).hasSize(3);
    }

    @Test
    @DisplayName("Giáo viên thưởng tay: chỉ bé mình dạy, trong hạn mức tháng và tối đa mỗi lần; tắt thì không thưởng được")
    void teacherRewards() throws Exception {
        Shop s = shop("PtTeach");
        User teacherUser = teacherOf(s.complex());
        Integer teacherId = teacherIdOf(teacherUser);
        Student mine = studentOf(s.complex(), parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId());
        Student other = studentOf(s.complex(), parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId());
        ClassEntity clazz = classOf(s.complex());
        enrollStudent(mine, clazz);
        scheduleOf(clazz, teacherId, s.complex().getId());   // dạy một buổi của lớp

        assertThat(json(call(get("/api/app/points/teacher-rewards"), teacherUser, 200)).get("enabled").asBoolean()).isFalse();
        call(put("/api/partner/points/rewards/settings").content("{\"teacherMonthlyPoints\":20,\"teacherMaxPoints\":10}"),
                s.owner(), 200);

        JsonNode view = json(call(get("/api/app/points/teacher-rewards"), teacherUser, 200));
        assertThat(view.get("enabled").asBoolean()).isTrue();
        assertThat(view.get("students")).hasSize(1);

        assertEquals("POINT_TEACHER_REWARD_MAX", json(call(post("/api/app/points/teacher-rewards")
                .content(give(mine, 11, "Phát biểu hay")), teacherUser, 400)).get("errorCode").asText());
        call(post("/api/app/points/teacher-rewards").content(give(other, 5, "Giúp bạn")), teacherUser, 403);
        call(post("/api/app/points/teacher-rewards").content(give(mine, 10, "Phát biểu hay")), teacherUser, 200);
        JsonNode after = json(call(post("/api/app/points/teacher-rewards").content(give(mine, 10, "Tiến bộ")), teacherUser, 200));
        assertEquals(20, after.get("usedThisMonth").asInt());
        assertEquals("POINT_TEACHER_ALLOWANCE", json(call(post("/api/app/points/teacher-rewards")
                .content(give(mine, 1, "Thêm")), teacherUser, 400)).get("errorCode").asText());

        assertEquals(20, bonusOfParent(mine));
        JsonNode admin = json(call(get("/api/partner/points/rewards"), s.owner(), 200));
        assertThat(admin.get("recentGrants").get(0).get("teacherName").asText()).isNotBlank();
    }

    @Test
    @DisplayName("Thưởng theo điểm chấm: quy chữ / thang 10 / x/y về %, đạt ngưỡng mới thưởng, chấm lại không thưởng lần hai")
    void scoreRule() throws Exception {
        Shop s = shop("PtScore");
        call(post("/api/partner/points/rewards/rules")
                .content("{\"ruleType\":\"HOMEWORK_SCORE\",\"points\":10,\"minScorePercent\":90}"), s.owner(), 200);
        PointRewardRule rule = ruleRepository.findByRootPartnerIdOrderByIdAsc(s.complex().getId()).stream()
                .filter(r -> r.getRuleType() == PointRewardRuleType.HOMEWORK_SCORE).findFirst().orElseThrow();
        assertEquals(90, rule.getMinScorePercent());

        ClassEntity clazz = classOf(s.complex());
        ClassSchedule schedule = scheduleOf(clazz, teacherIdOf(teacherOf(s.complex())), s.complex().getId());
        Assignment hw = assignmentRepository.save(Assignment.builder().classScheduleId(schedule.getId())
                .teacherId(schedule.getTeacherId()).title("Bài 2").assignedAt(LocalDateTime.now().minusDays(2))
                .dueAt(LocalDateTime.now().plusDays(1)).build());
        Student a = graded(s, hw, "A");      // 93 ≥ 90
        Student b = graded(s, hw, "B+");     // 87 < 90
        Student c = graded(s, hw, "9/10");   // 90 ≥ 90
        Student d = graded(s, hw, "Giỏi");   // không đọc được

        Map<GrantOutcome, Integer> first = new EnumMap<>(GrantOutcome.class);
        rewardJob.runScore(rule, LocalDateTime.now().minusDays(7), first);
        assertEquals(2, first.get(GrantOutcome.GRANTED));
        Map<GrantOutcome, Integer> again = new EnumMap<>(GrantOutcome.class);
        rewardJob.runScore(rule, LocalDateTime.now().minusDays(7), again);
        assertEquals(2, again.get(GrantOutcome.ALREADY_GRANTED));
        assertEquals(10, bonusOfParent(a));
        assertEquals(0, bonusOfParent(b));
        assertEquals(10, bonusOfParent(c));
        assertEquals(0, bonusOfParent(d));
    }

    // ─────────────────────────── helpers ───────────────────────────

    private record Shop(Partner complex, User owner, int packageId) {}

    private Shop shop(String name) throws Exception {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
                + "\"bonusExpiryDays\":90}"), owner, 200);
        int pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}"), owner, 201)).get("id").asInt();
        return new Shop(complex, owner, pkg);
    }

    private static String campaign(String name, String bonus, boolean firstOnly, LocalDateTime from, LocalDateTime to) {
        return "{\"name\":\"" + name + "\"," + bonus + ",\"firstTopupOnly\":" + firstOnly
                + ",\"startsAt\":\"" + from.withNano(0).format(ISO) + "\",\"endsAt\":\"" + to.withNano(0).format(ISO) + "\"}";
    }

    private static String give(Student s, int points, String reason) {
        return "{\"studentId\":" + s.getId() + ",\"points\":" + points + ",\"reason\":\"" + reason + "\"}";
    }

    private Student graded(Shop s, Assignment hw, String grade) {
        Student st = studentOf(s.complex(), parentRepository.findByUserId(parentOf(s.complex()).getId()).orElseThrow().getId());
        submissionRepository.save(AssignmentSubmission.builder().assignmentId(hw.getId()).studentId(st.getId())
                .submittedAt(LocalDateTime.now().minusHours(3)).isLate(false)
                .grade(grade).gradedAt(LocalDateTime.now().minusHours(1)).build());
        return st;
    }

    private int bonusOfParent(Student s) {
        return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(
                        s.getRootTenantId(), PointWalletOwnerType.PARENT, s.getParentId())
                .map(w -> w.getBonusBalance()).orElse(0);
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
