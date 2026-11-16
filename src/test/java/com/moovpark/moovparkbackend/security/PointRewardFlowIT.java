package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointRewardRule;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PointRewardRuleType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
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
import java.time.YearMonth;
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
 * Thưởng học tập (W6, docs/WALLET_POINTS_PLAN.md §7.13): luật do chủ đặt, job cộng điểm thưởng vào ví phụ huynh,
 * không cộng trùng, tôn trọng trần mỗi bé và ngân sách tháng.
 */
class PointRewardFlowIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;
    @Autowired PointRewardJob rewardJob;
    @Autowired PointRewardRuleRepository ruleRepository;
    @Autowired AttendanceRepository attendanceRepository;
    @Autowired AssignmentSubmissionRepository submissionRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.AssignmentRepository assignmentRepository;
    @Autowired PointWalletRepository walletRepository;

    /** {@code RoleAuditTestSupport} mock {@code PlanQuotaValidator} — xem {@code PointTopupFlowIT}. */
    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Đi học đủ tháng + nộp bài đúng hạn: thưởng một lần, nghỉ có phép không mất thưởng, trần bé và ngân sách chặn")
    void learningRewards() throws Exception {
        User owner = user("owner-PtReward", UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name("PtReward-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
                + "\"bonusExpiryDays\":90}"), owner, 200);

        // Chỉ chủ sửa luật; kế toán gắn root xem được; lễ tân không.
        call(get("/api/partner/points/rewards"), staffOf(complex, StaffRole.ACCOUNTANT), 200);
        call(get("/api/partner/points/rewards"), staffOf(complex, StaffRole.RECEPTION), 403);
        call(post("/api/partner/points/rewards/rules").content("{\"ruleType\":\"ATTENDANCE_FULL_MONTH\",\"points\":50}"),
                staffOf(complex, StaffRole.ACCOUNTANT), 403);
        call(post("/api/partner/points/rewards/rules").content("{\"ruleType\":\"ATTENDANCE_FULL_MONTH\",\"points\":50}"), owner, 200);
        call(post("/api/partner/points/rewards/rules").content("{\"ruleType\":\"HOMEWORK_ON_TIME\",\"points\":5}"), owner, 200);
        call(put("/api/partner/points/rewards/settings").content("{\"monthlyBudgetPoints\":120,\"studentMonthlyCap\":52}"), owner, 200);

        User parentA = parentOf(complex);
        User parentB = parentOf(complex);
        User parentC = parentOf(complex);
        Student a = studentOf(complex, parentRepository.findByUserId(parentA.getId()).orElseThrow().getId());
        Student b = studentOf(complex, parentRepository.findByUserId(parentB.getId()).orElseThrow().getId());
        Student c = studentOf(complex, parentRepository.findByUserId(parentC.getId()).orElseThrow().getId());
        ClassEntity clazz = classOf(complex);
        ClassSchedule schedule = scheduleOf(clazz, teacherIdOf(teacherOf(complex)), complex.getId());
        // Mỗi ngày học là MỘT buổi riêng: một học viên chỉ có một dòng điểm danh cho một buổi (UNIQUE từ V157).
        ClassSchedule[] sessions = new ClassSchedule[6];
        for (int day = 1; day <= 5; day++) {
            sessions[day] = scheduleOf(clazz, teacherIdOf(teacherOf(complex)), complex.getId());
        }

        YearMonth last = YearMonth.now().minusMonths(1);
        for (int day = 1; day <= 4; day++) {
            attend(sessions[day], a, complex, last, day, AttendanceStatus.PRESENT);
            attend(sessions[day], b, complex, last, day, day == 2 ? AttendanceStatus.LATE : AttendanceStatus.PRESENT);
            attend(sessions[day], c, complex, last, day, AttendanceStatus.PRESENT);
        }
        attend(sessions[5], b, complex, last, 5, AttendanceStatus.LEAVE_APPROVED);   // nghỉ có phép: vẫn thưởng
        attend(sessions[5], c, complex, last, 5, AttendanceStatus.ABSENT);           // vắng không phép: mất thưởng

        PointRewardRule attendanceRule = rule(complex, PointRewardRuleType.ATTENDANCE_FULL_MONTH);
        PointRewardRule homeworkRule = rule(complex, PointRewardRuleType.HOMEWORK_ON_TIME);

        Map<GrantOutcome, Integer> first = new EnumMap<>(GrantOutcome.class);
        rewardJob.runAttendance(attendanceRule, last, first);
        assertEquals(2, first.get(GrantOutcome.GRANTED));
        Map<GrantOutcome, Integer> again = new EnumMap<>(GrantOutcome.class);
        rewardJob.runAttendance(attendanceRule, last, again);
        assertEquals(2, again.get(GrantOutcome.ALREADY_GRANTED));

        assertEquals(50, bonusOf(parentA));
        assertEquals(50, bonusOf(parentB));
        assertEquals(0, bonusOf(parentC));

        // Nộp bài: A nộp đúng hạn nhưng chạm trần bé (50 + 5 > 52); C nộp đúng hạn → +5; bài trễ không thưởng.
        Assignment hw = assignmentRepository.save(Assignment.builder().classScheduleId(schedule.getId())
                .teacherId(schedule.getTeacherId()).title("Bài 1").assignedAt(LocalDateTime.now().minusDays(3))
                .dueAt(LocalDateTime.now().plusDays(1)).build());
        submit(hw, a, false);
        submit(hw, c, false);
        submit(hw, b, true);
        Map<GrantOutcome, Integer> homework = new EnumMap<>(GrantOutcome.class);
        rewardJob.runHomework(homeworkRule, LocalDateTime.now().minusDays(7), homework);
        assertEquals(1, homework.get(GrantOutcome.GRANTED));
        assertEquals(1, homework.get(GrantOutcome.STUDENT_CAP_REACHED));
        assertEquals(5, bonusOf(parentC));
        assertEquals(50, bonusOf(parentA));

        JsonNode view = json(call(get("/api/partner/points/rewards"), owner, 200));
        assertEquals(105, view.get("grantedThisMonth").asInt());
        assertThat(view.get("rules")).hasSize(2);
        assertThat(view.get("recentGrants")).hasSize(3);

        // Ngân sách 120: còn 15 — một lần đi học đủ tháng nữa (50) phải bị chặn.
        Student d = studentOf(complex, parentRepository.findByUserId(parentOf(complex).getId()).orElseThrow().getId());
        for (int day = 1; day <= 4; day++) attend(sessions[day], d, complex, last, day, AttendanceStatus.PRESENT);
        Map<GrantOutcome, Integer> budget = new EnumMap<>(GrantOutcome.class);
        rewardJob.runAttendance(attendanceRule, last, budget);
        assertEquals(1, budget.get(GrantOutcome.BUDGET_REACHED));

        // App phụ huynh thấy luật đang bật; "Xét thưởng ngay": chỉ chủ, chỉ tháng đã kết thúc, không cộng trùng.
        assertThat(json(call(get("/api/app/points/reward-rules"), parentA, 200))).hasSize(2);
        call(post("/api/partner/points/rewards/run"), staffOf(complex, StaffRole.ACCOUNTANT), 403);
        assertEquals("POINT_REWARD_MONTH_NOT_OVER", json(call(post("/api/partner/points/rewards/run")
                .param("month", YearMonth.now().toString()), owner, 400)).get("errorCode").asText());
        JsonNode run = json(call(post("/api/partner/points/rewards/run").param("month", last.toString()), owner, 200));
        assertThat(run.has("GRANTED")).isFalse();
        assertThat(run.get("ALREADY_GRANTED").asInt()).isGreaterThanOrEqualTo(2);
    }

    // ─────────────────────────── helpers ───────────────────────────

    private PointRewardRule rule(Partner root, PointRewardRuleType type) {
        return ruleRepository.findByRootPartnerIdOrderByIdAsc(root.getId()).stream()
                .filter(r -> r.getRuleType() == type).findFirst().orElseThrow();
    }

    private void attend(ClassSchedule schedule, Student s, Partner node, YearMonth month, int day, AttendanceStatus status) {
        attendanceRepository.save(Attendance.builder().classScheduleId(schedule.getId()).studentId(s.getId())
                .partnerId(node.getId()).status(status).sessionDate(month.atDay(day)).build());
    }

    private void submit(Assignment hw, Student s, boolean late) {
        submissionRepository.save(AssignmentSubmission.builder().assignmentId(hw.getId()).studentId(s.getId())
                .submittedAt(LocalDateTime.now().minusHours(1)).isLate(late).build());
    }

    private int bonusOf(User parentUser) {
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        // Only PARENT wallets: a teacher wallet from another test can share the same numeric owner id.
        return walletRepository.findAll().stream()
                .filter(w -> w.getOwnerType() == PointWalletOwnerType.PARENT && w.getOwnerId().equals(parentId))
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
