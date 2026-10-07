package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.PayrollPeriod;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.PayrollPeriodRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Snapshot kết quả "tạo kỳ lương" (generatePeriod) cho 1 kịch bản đủ nhánh: lương tháng + phụ cấp/khấu trừ
 * cố định, giáo viên theo buổi, giáo viên dạy mà chưa ký hợp đồng (cảnh báo), quy tắc
 * khấu trừ % có trần và theo loại, rồi ký lại hợp đồng và tạo kỳ lần 2 (đồng bộ). Snapshot chụp từ code
 * trước khi đổi sang nạp theo lô (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.11) — code mới phải ra y hệt.
 */
class PayrollGenerateSnapshotIT extends RoleAuditTestSupport {

    @Autowired PayrollPeriodRepository payrollPeriodRepository;
    @Autowired PayrollItemRepository payrollItemRepository;
    @Autowired ObjectMapper objectMapper;

    private static final LocalDate MONTH = YearMonth.now().atDay(1);

    @Test
    @DisplayName("generatePeriod: dòng lương + cảnh báo khớp snapshot, cả lần tạo và lần đồng bộ")
    void generatePeriod_matchesSnapshot() throws Exception {
        Partner root = rootCenter("PGS");
        User owner = ownerUserOf(root);
        Map<String, String> alias = new HashMap<>();

        Integer staffA = staffIdOf(staffOf(root, StaffRole.RECEPTION));
        Integer staffB = staffIdOf(staffOf(root, StaffRole.RECEPTION));
        Integer staffC = staffIdOf(staffOf(root, StaffRole.RECEPTION));
        Integer teacher1 = teacherIdOf(teacherOf(root));
        Integer teacher2 = teacherIdOf(teacherOf(root));
        Integer teacher3 = teacherIdOf(teacherOf(root));
        alias.put("STAFF:" + staffA, "staffA");
        alias.put("STAFF:" + staffB, "staffB");
        alias.put("STAFF:" + staffC, "staffC");
        alias.put("TEACHER:" + teacher1, "teacher1");
        alias.put("TEACHER:" + teacher2, "teacher2");
        alias.put("TEACHER:" + teacher3, "teacher3");

        ClassEntity clazz = classOf(root);
        taught(clazz, teacher1, root, ScheduleStatus.COMPLETED);
        taught(clazz, teacher1, root, ScheduleStatus.SCHEDULED);
        taught(clazz, teacher1, root, ScheduleStatus.CANCELLED);
        taught(clazz, teacher2, root, ScheduleStatus.COMPLETED);
        taught(clazz, teacher2, root, ScheduleStatus.COMPLETED);

        rule("{\"label\":\"BHXH\",\"percent\":8,\"capAmount\":600000,\"appliesTo\":\"ALL\"}", owner);
        rule("{\"label\":\"Teacher fund\",\"percent\":5,\"appliesTo\":\"TEACHER\"}", owner);

        sign(owner, staffA, "STAFF", 10_000_000, "MONTHLY",
                "[{\"itemType\":\"ALLOWANCE\",\"label\":\"Lunch\",\"amount\":500000},"
                        + "{\"itemType\":\"DEDUCTION\",\"label\":\"Uniform\",\"amount\":200000}]");
        sign(owner, staffC, "STAFF", 4_000_000, "MONTHLY", "[]");
        sign(owner, teacher1, "TEACHER", 100_000, "PER_SESSION", "[]");
        sign(owner, teacher3, "TEACHER", 5_000_000, "MONTHLY",
                "[{\"itemType\":\"ALLOWANCE\",\"label\":\"Travel\",\"amount\":300000}]");

        String first = snapshot(owner, alias);

        // Ký lại: staffA lên lương, bỏ khoản khấu trừ đồng phục; teacher3 thôi phụ cấp.
        sign(owner, staffA, "STAFF", 12_000_000, "MONTHLY",
                "[{\"itemType\":\"ALLOWANCE\",\"label\":\"Lunch\",\"amount\":600000}]");
        sign(owner, teacher3, "TEACHER", 5_000_000, "MONTHLY", "[]");
        String second = snapshot(owner, alias);

        assertEquals(EXPECTED_FIRST, first, "first generate:\n" + first);
        assertEquals(EXPECTED_SECOND, second, "resync:\n" + second);
    }

    private static final String EXPECTED_FIRST = """
            staffA|STAFF|ALLOWANCE|Lunch|500000|SGD|null|null|null|COMPENSATION|-|allowance
            staffA|STAFF|BASE|null|10000000|SGD|null|MONTHLY|null|null|-|-
            staffA|STAFF|DEDUCTION|BHXH|600000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            staffA|STAFF|DEDUCTION|Uniform|200000|SGD|null|null|null|COMPENSATION|-|allowance
            staffC|STAFF|BASE|null|4000000|SGD|null|MONTHLY|null|null|-|-
            staffC|STAFF|DEDUCTION|BHXH|320000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher1|TEACHER|BASE|null|200000|SGD|2 x 100,000|PER_SESSION|2|null|-|-
            teacher1|TEACHER|DEDUCTION|BHXH|16000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher1|TEACHER|DEDUCTION|Teacher fund|10000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher3|TEACHER|ALLOWANCE|Travel|300000|SGD|null|null|null|COMPENSATION|-|allowance
            teacher3|TEACHER|BASE|null|5000000|SGD|null|MONTHLY|null|null|-|-
            teacher3|TEACHER|DEDUCTION|BHXH|400000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher3|TEACHER|DEDUCTION|Teacher fund|250000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            --warnings--
            <name>: taught 2 session(s) here but has no salary contract with this unit — not paid.
            --totals--
            4|18204000""";
    private static final String EXPECTED_SECOND = """
            staffA|STAFF|ALLOWANCE|Lunch|600000|SGD|null|null|null|COMPENSATION|-|allowance
            staffA|STAFF|BASE|null|12000000|SGD|null|MONTHLY|null|null|-|-
            staffA|STAFF|DEDUCTION|BHXH|600000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            staffC|STAFF|BASE|null|4000000|SGD|null|MONTHLY|null|null|-|-
            staffC|STAFF|DEDUCTION|BHXH|320000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher1|TEACHER|BASE|null|200000|SGD|2 x 100,000|PER_SESSION|2|null|-|-
            teacher1|TEACHER|DEDUCTION|BHXH|16000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher1|TEACHER|DEDUCTION|Teacher fund|10000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher3|TEACHER|BASE|null|5000000|SGD|null|MONTHLY|null|null|-|-
            teacher3|TEACHER|DEDUCTION|BHXH|400000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            teacher3|TEACHER|DEDUCTION|Teacher fund|250000|SGD|null|null|null|DEDUCTION_RULE|rule|-
            --warnings--
            <name>: taught 2 session(s) here but has no salary contract with this unit — not paid.
            --totals--
            4|20204000""";

    private String snapshot(User owner, Map<String, String> alias) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/partner/payroll/periods/generate")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"period\":\"" + YearMonth.from(MONTH) + "\"}"))
                .andReturn();
        assertEquals(200, result.getResponse().getStatus(), body(result));
        JsonNode detail = objectMapper.readTree(body(result));
        PayrollPeriod period = payrollPeriodRepository.findById(detail.get("period").get("id").asInt()).orElseThrow();

        List<String> lines = new ArrayList<>();
        for (PayrollItem i : payrollItemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId())) {
            lines.add(String.join("|", alias.getOrDefault(i.getSubjectType() + ":" + i.getStaffId(), "?"), String.valueOf(i.getSubjectType()),
                    String.valueOf(i.getItemType()), String.valueOf(i.getLabel()), i.getAmount().stripTrailingZeros().toPlainString(),
                    String.valueOf(i.getCurrency()), String.valueOf(i.getNote()), String.valueOf(i.getPayType()),
                    i.getWorkUnits() == null ? "null" : i.getWorkUnits().stripTrailingZeros().toPlainString(),
                    String.valueOf(i.getSourceType()), i.getRuleId() == null ? "-" : "rule",
                    i.getAllowanceId() == null ? "-" : "allowance"));
        }
        lines.sort(String::compareTo);
        List<String> warnings = new ArrayList<>();
        JsonNode w = detail.get("warnings");
        if (w != null) w.forEach(n -> {
            // Tên hiển thị sinh ngẫu nhiên theo uid() → bỏ phần tên trước dấu ':'.
            warnings.add(n.asText().replaceAll("^[^:]*:", "<name>:"));
        });
        warnings.sort(String::compareTo);
        return String.join("\n", lines) + "\n--warnings--\n" + String.join("\n", warnings)
                + "\n--totals--\n" + period.getStaffCount() + "|" + period.getTotalNet().stripTrailingZeros().toPlainString();
    }

    private void sign(User owner, Integer subjectId, String type, long amount, String payType, String allowances)
            throws Exception {
        String json = """
                {"staffId":%d,"subjectType":"%s","baseAmount":%d,"payType":"%s","effectiveFrom":"%s","allowances":%s}"""
                .formatted(subjectId, type, amount, payType, MONTH, allowances);
        MvcResult r = mockMvc.perform(post("/api/partner/payroll/compensations")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus(), body(r));
    }

    private void rule(String json, User owner) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/partner/payroll/deduction-rules")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus(), body(r));
    }

    private void taught(ClassEntity clazz, Integer teacherId, Partner node, ScheduleStatus status) {
        ClassSchedule schedule = scheduleOf(clazz, teacherId, node.getId());
        schedule.setStatus(status);
        classScheduleRepository.save(schedule);
    }

    private Integer staffIdOf(User user) {
        return staffRepository.findByUserId(user.getId()).orElseThrow().getId();
    }
}
