package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.PayrollAdvanceStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.repositories.PayrollAdvanceRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.services.PayrollService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Nhận lương sớm theo buổi đã dạy: chỉ giáo viên trả theo buổi, chỉ buổi đã kết thúc có check-in, không xin quá phần đã kiếm,
 * mỗi lúc một yêu cầu chờ, trung tâm chi hoặc từ chối, và khoản đã chi bị trừ lại đúng một lần ở kỳ lương.
 */
class PayrollAdvanceIT extends RoleAuditTestSupport {

    @Autowired PayrollService payroll;
    @org.springframework.boot.test.mock.mockito.MockBean com.moovpark.moovparkbackend.services.NotificationService notificationService;
    @Autowired PayrollAdvanceRepository advanceRepository;
    @Autowired PayrollItemRepository itemRepository;
    @Autowired ObjectMapper objectMapper;

    private JsonNode call(org.springframework.test.web.servlet.RequestBuilder request, int expectedStatus) throws Exception {
        MvcResult r = mockMvc.perform(request).andReturn();
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(expectedStatus);
        String text = body(r);
        return text.isBlank() ? null : objectMapper.readTree(text);
    }

    private JsonNode myAdvance(User teacher) throws Exception {
        return call(get("/api/partner/payroll/me/advance").header("Authorization", bearer(teacher)), 200);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder requestAdvance(User teacher, String json) {
        return post("/api/partner/payroll/me/advance").header("Authorization", bearer(teacher))
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    @DisplayName("Giáo viên theo buổi: xin trong hạn mức buổi đã dạy, trung tâm chi, kỳ lương trừ lại một lần")
    void perSessionTeacherGetsPaidEarlyAndThePeriodDeductsItOnce() throws Exception {
        Partner root = rootCenter("ADV" + uid());
        User owner = ownerUserOf(root);
        User teacher = teacherOf(root);
        Integer teacherId = teacherIdOf(teacher);
        payroll.openTeacherContract(root.getId(), teacherId, new BigDecimal("100000"), root.getId());
        ClassEntity clazz = classOf(root);
        taughtSession(clazz, teacherId, root);
        taughtSession(clazz, teacherId, root);
        // Buổi chưa diễn ra không được ứng.
        ClassSchedule upcoming = scheduleOf(clazz, teacherId, root.getId());
        upcoming.setDate(upcoming.getDate().plusDays(1));
        classScheduleRepository.save(upcoming);

        JsonNode before = myAdvance(teacher);
        assertThat(before.get("eligible").asBoolean()).isTrue();
        assertThat(before.get("sessionsEarned").asLong()).isEqualTo(2);
        assertThat(before.get("available").decimalValue()).isEqualByComparingTo("200000");

        JsonNode tooMuch = call(requestAdvance(teacher, "{\"amount\":300000}"), 400);
        assertThat(tooMuch.toString()).contains("PAY_ADVANCE_AMOUNT");

        JsonNode after = call(requestAdvance(teacher, "{}"), 200);
        assertThat(after.get("available").decimalValue()).isEqualByComparingTo("0");
        assertThat(after.get("pending").asBoolean()).isTrue();
        // Chủ trung tâm và kế toán được báo có yêu cầu mới.
        org.mockito.Mockito.verify(notificationService).notifyStaffRole(
                org.mockito.ArgumentMatchers.eq(root.getId()),
                org.mockito.ArgumentMatchers.eq(com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT),
                org.mockito.ArgumentMatchers.eq(com.moovpark.moovparkbackend.services.StaffNotice.PAY_ADVANCE_REQUESTED),
                org.mockito.ArgumentMatchers.contains("200,000"), org.mockito.ArgumentMatchers.eq("/admin/payroll"));
        assertThat(call(requestAdvance(teacher, "{}"), 400).toString()).contains("PAY_ADVANCE_PENDING");

        // Danh sách quản lý không mở cho giáo viên.
        call(get("/api/partner/payroll/advances").header("Authorization", bearer(teacher)), 403);
        JsonNode list = call(get("/api/partner/payroll/advances").header("Authorization", bearer(owner)), 200);
        assertThat(list).hasSize(1);
        int advanceId = list.get(0).get("id").asInt();
        assertThat(list.get(0).get("status").asText()).isEqualTo("REQUESTED");

        JsonNode paid = call(post("/api/partner/payroll/advances/" + advanceId + "/paid").header("Authorization", bearer(owner))
                .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"CK 123\"}"), 200);
        assertThat(paid.get("status").asText()).isEqualTo("PAID");
        call(post("/api/partner/payroll/advances/" + advanceId + "/reject").header("Authorization", bearer(owner)), 400);

        for (int i = 0; i < 2; i++) {
            JsonNode detail = call(post("/api/partner/payroll/periods/generate").header("Authorization", bearer(owner))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"period\":\"" + YearMonth.now() + "\"}"), 200);
            int periodId = detail.get("period").get("id").asInt();
            List<PayrollItem> advances = itemRepository.findByPeriodIdAndSourceType(periodId, "PAY_ADVANCE");
            assertThat(advances).singleElement().satisfies(item -> {
                assertThat(item.getItemType()).isEqualTo(PayrollItemType.DEDUCTION);
                assertThat(item.getStaffId()).isEqualTo(teacherId);
                assertThat(item.getAmount()).isEqualByComparingTo("200000");
            });
            assertThat(advanceRepository.findById(advanceId).orElseThrow().getSettledPeriodId()).isEqualTo(periodId);
        }
    }

    @Test
    @DisplayName("Trung tâm từ chối thì giáo viên xin lại được; giáo viên không trả theo buổi thì không đủ điều kiện")
    void rejectionFreesTheAmountAndOtherPayTypesAreNotEligible() throws Exception {
        Partner root = rootCenter("ADR" + uid());
        User owner = ownerUserOf(root);
        User teacher = teacherOf(root);
        Integer teacherId = teacherIdOf(teacher);
        payroll.openTeacherContract(root.getId(), teacherId, new BigDecimal("150000"), root.getId());
        taughtSession(classOf(root), teacherId, root);

        call(requestAdvance(teacher, "{\"amount\":100000}"), 200);
        int advanceId = advanceRepository.findByTeacherIdOrderByRequestedAtDesc(teacherId).get(0).getId();
        call(post("/api/partner/payroll/advances/" + advanceId + "/reject").header("Authorization", bearer(owner)), 200);
        assertThat(advanceRepository.findById(advanceId).orElseThrow().getStatus()).isEqualTo(PayrollAdvanceStatus.REJECTED);
        assertThat(myAdvance(teacher).get("available").decimalValue()).isEqualByComparingTo("150000");

        User monthly = teacherOf(root);
        JsonNode none = myAdvance(monthly);
        assertThat(none.get("eligible").asBoolean()).isFalse();
        assertThat(call(requestAdvance(monthly, "{}"), 400).toString()).contains("PAY_ADVANCE_NOT_ELIGIBLE");
    }

    @Test
    @DisplayName("Hire cho lớp của chi nhánh tự chạy lương: hợp đồng ký ở chi nhánh nên buổi dạy ở đó được tính; ký ở trụ sở thì không")
    void contractOfSelfPaidBranchClassIsSignedAtTheBranch() throws Exception {
        Partner root = rootCenter("ADV" + uid());
        Partner branch = branchOf(root, "SelfPaid");
        branch.setDelegatedCapabilities(new ArrayList<>(List.of(DelegatedCapability.PREPARE_BRANCH_PAYROLL)));
        branch = partnerRepository.save(branch);

        User atRoot = teacherOf(root);
        Integer atRootId = teacherIdOf(atRoot);
        payroll.openTeacherContract(root.getId(), atRootId, new BigDecimal("100000"), root.getId());
        taughtSession(classOf(branch), atRootId, branch);
        assertThat(myAdvance(atRoot).get("sessionsEarned").asLong()).isZero();

        User atBranch = teacherOf(root);
        Integer atBranchId = teacherIdOf(atBranch);
        assertThat(payroll.openTeacherContract(root.getId(), atBranchId, new BigDecimal("100000"), branch.getId())).isTrue();
        taughtSession(classOf(branch), atBranchId, branch);
        JsonNode advance = myAdvance(atBranch);
        assertThat(advance.get("eligible").asBoolean()).isTrue();
        assertThat(advance.get("sessionsEarned").asLong()).isEqualTo(1);
    }
}
