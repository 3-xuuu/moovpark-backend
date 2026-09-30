package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.PayrollPeriod;
import com.moovpark.moovparkbackend.models.StaffCompensation;
import com.moovpark.moovparkbackend.models.TeacherZoneAssignment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.PayrollPeriodRepository;
import com.moovpark.moovparkbackend.repositories.StaffCompensationRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * P4.10 (docs/ROLE_FUNCTION_MAP.md §11.13) — lương theo đơn vị vận hành: chi nhánh bật "Tự
 * chạy bảng lương" có kỳ lương riêng (ký hợp đồng, tính, chốt, chi), TRỤ SỞ duyệt; trụ sở
 * không trả nhân viên / buổi dạy của chi nhánh đó nữa.
 */
class P410BranchPayrollIT extends RoleAuditTestSupport {

    @Autowired PayrollPeriodRepository payrollPeriodRepository;
    @Autowired PayrollItemRepository payrollItemRepository;
    @Autowired StaffCompensationRepository compensationRepository;
    @Autowired TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
    @Autowired ObjectMapper objectMapper;

    private static final LocalDate MONTH = YearMonth.now().atDay(1);

    private Partner selfPaid(Partner branch) {
        branch.setDelegatedCapabilities(new ArrayList<>(List.of(DelegatedCapability.PREPARE_BRANCH_PAYROLL)));
        return partnerRepository.save(branch);
    }

    private Integer staffIdOf(User user) {
        return staffRepository.findByUserId(user.getId()).orElseThrow().getId();
    }

    private MvcResult signContract(User as, Integer subjectId, PayrollSubjectType type, long amount, String payType)
            throws Exception {
        String json = """
                {"staffId":%d,"subjectType":"%s","baseAmount":%d,"payType":"%s","effectiveFrom":"%s"}"""
                .formatted(subjectId, type, amount, payType, MONTH);
        return mockMvc.perform(post("/api/partner/payroll/compensations")
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
    }

    private MvcResult generate(User as) throws Exception {
        return mockMvc.perform(post("/api/partner/payroll/periods/generate")
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"period\":\"" + YearMonth.from(MONTH) + "\"}"))
                .andReturn();
    }

    private int action(User as, PayrollPeriod period, String step) throws Exception {
        return mockMvc.perform(post("/api/partner/payroll/periods/" + period.getId() + "/" + step)
                        .header("Authorization", bearer(as)))
                .andReturn().getResponse().getStatus();
    }

    private PayrollPeriod periodOf(Partner node) {
        return payrollPeriodRepository.findByPartnerIdAndPeriod(node.getId(), MONTH).orElseThrow();
    }

    private List<PayrollItem> baseLines(PayrollPeriod period) {
        return payrollItemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(period.getId()).stream()
                .filter(i -> i.getItemType() == PayrollItemType.BASE)
                .toList();
    }

    private void taught(ClassEntity clazz, Integer teacherId, Partner node) {
        ClassSchedule schedule = scheduleOf(clazz, teacherId, node.getId());
        schedule.setStatus(ScheduleStatus.COMPLETED);
        classScheduleRepository.save(schedule);
    }

    private MvcResult getAs(User as, String path) throws Exception {
        return mockMvc.perform(get(path).header("Authorization", bearer(as))).andReturn();
    }

    /** "STAFF:12" / "TEACHER:5" — người {@code as} được chọn khi ký hợp đồng lương. */
    private Set<String> subjectKeys(User as) throws Exception {
        MvcResult result = getAs(as, "/api/partner/payroll/subjects");
        assertEquals(200, result.getResponse().getStatus(), body(result));
        Set<String> keys = new HashSet<>();
        objectMapper.readTree(body(result))
                .forEach(n -> keys.add(n.get("subjectType").asText() + ":" + n.get("id").asInt()));
        return keys;
    }

    /** periodId → cờ writable trong danh sách kỳ mà {@code as} thấy. */
    private Map<Integer, Boolean> writableById(User as) throws Exception {
        MvcResult result = getAs(as, "/api/partner/payroll/periods");
        assertEquals(200, result.getResponse().getStatus(), body(result));
        Map<Integer, Boolean> out = new HashMap<>();
        objectMapper.readTree(body(result)).forEach(n -> out.put(n.get("id").asInt(), n.get("writable").asBoolean()));
        return out;
    }

    private PayrollPeriod draftPeriodOf(Partner node) {
        return payrollPeriodRepository.save(PayrollPeriod.builder()
                .partnerId(node.getId()).period(MONTH).status(PayrollPeriodStatus.DRAFT).currency("VND").build());
    }

    @Test
    @DisplayName("P4.10a: chi nhánh tự tính + chốt; chỉ trụ sở duyệt; chỉ chi nhánh xác nhận chi")
    void branchRunsItsPayrollAndHeadquartersApproves() throws Exception {
        Partner root = rootCenter("P410a");
        Partner branch = selfPaid(branchOf(root, "hcm"));
        User rootOwner = ownerUserOf(root);
        User branchOwner = ownerUserOf(branch);
        Integer cashierId = staffIdOf(staffOf(branch, StaffRole.RECEPTION));

        assertEquals(200, signContract(branchOwner, cashierId, PayrollSubjectType.STAFF, 8_000_000, "MONTHLY")
                .getResponse().getStatus());
        MvcResult generated = generate(branchOwner);
        assertEquals(200, generated.getResponse().getStatus(), body(generated));

        PayrollPeriod period = periodOf(branch);
        List<PayrollItem> base = baseLines(period);
        assertEquals(1, base.size());
        assertEquals(0, base.get(0).getAmount().compareTo(BigDecimal.valueOf(8_000_000)));
        assertEquals(branch.getId(), base.get(0).getPartnerId(), "Chi phí lương ghi về chi nhánh (Ma trận CEO).");
        assertTrue(payrollPeriodRepository.findByPartnerIdAndPeriod(root.getId(), MONTH).isEmpty(),
                "Chi nhánh tạo kỳ không được đẻ ra kỳ của trụ sở.");

        assertEquals(200, action(branchOwner, period, "lock"));
        assertEquals(403, action(branchOwner, period, "approve"), "Chi nhánh không tự duyệt kỳ của mình.");
        assertEquals(200, action(rootOwner, period, "approve"));
        assertEquals(403, action(rootOwner, period, "mark-paid"), "Chi nhánh tự chạy lương thì chi nhánh chi.");
        assertEquals(200, action(branchOwner, period, "mark-paid"));
        assertEquals(PayrollPeriodStatus.PAID, periodOf(branch).getStatus());
    }

    @Test
    @DisplayName("P4.10b: kỳ trụ sở bỏ nhân viên chi nhánh tự chạy lương, vẫn trả chi nhánh tắt công tắc")
    void headquartersPayrollSkipsSelfPaidBranch() throws Exception {
        Partner root = rootCenter("P410b");
        Partner selfPaidBranch = selfPaid(branchOf(root, "hn"));
        Partner hqPaidBranch = branchOf(root, "dn");
        User rootOwner = ownerUserOf(root);
        Integer rootStaff = staffIdOf(staffOf(root, StaffRole.RECEPTION));
        Integer selfPaidStaff = staffIdOf(staffOf(selfPaidBranch, StaffRole.RECEPTION));
        Integer hqPaidStaff = staffIdOf(staffOf(hqPaidBranch, StaffRole.RECEPTION));

        assertEquals(200, signContract(rootOwner, rootStaff, PayrollSubjectType.STAFF, 9_000_000, "MONTHLY")
                .getResponse().getStatus());
        assertEquals(200, signContract(rootOwner, hqPaidStaff, PayrollSubjectType.STAFF, 7_000_000, "MONTHLY")
                .getResponse().getStatus());
        assertEquals(404, signContract(rootOwner, selfPaidStaff, PayrollSubjectType.STAFF, 7_000_000, "MONTHLY")
                .getResponse().getStatus(), "Trụ sở không ký lương cho nhân viên chi nhánh đã tự trả.");

        assertEquals(200, generate(rootOwner).getResponse().getStatus());
        List<Integer> paid = baseLines(periodOf(root)).stream().map(PayrollItem::getStaffId).toList();
        assertTrue(paid.contains(rootStaff));
        assertTrue(paid.contains(hqPaidStaff));
        assertFalse(paid.contains(selfPaidStaff));

        int hqPaidBranchOwnerStatus = mockMvc.perform(get("/api/partner/payroll/periods")
                        .header("Authorization", bearer(ownerUserOf(hqPaidBranch))))
                .andReturn().getResponse().getStatus();
        assertEquals(403, hqPaidBranchOwnerStatus, "Chi nhánh chưa bật công tắc thì trụ sở chạy lương.");
    }

    @Test
    @DisplayName("P4.10c: giáo viên dạy 2 đơn vị có 2 hợp đồng, mỗi đơn vị chỉ đếm buổi ở lớp của mình")
    void teacherHasOneContractPerUnit() throws Exception {
        Partner root = rootCenter("P410c");
        Partner branch = selfPaid(branchOf(root, "q1"));
        Integer teacherId = teacherIdOf(teacherOf(root));
        teacherZoneAssignmentRepository.save(TeacherZoneAssignment.builder()
                .teacherId(teacherId).zoneId(branch.getId()).build());
        ClassEntity rootClass = classOf(root);
        ClassEntity branchClass = classOf(branch);
        taught(rootClass, teacherId, root);
        taught(branchClass, teacherId, branch);
        taught(branchClass, teacherId, branch);

        assertEquals(200, signContract(ownerUserOf(root), teacherId, PayrollSubjectType.TEACHER, 100_000, "PER_SESSION")
                .getResponse().getStatus());
        MvcResult branchContract =
                signContract(ownerUserOf(branch), teacherId, PayrollSubjectType.TEACHER, 200_000, "PER_SESSION");
        assertEquals(200, branchContract.getResponse().getStatus(), body(branchContract));

        long open = compensationRepository.findByPartnerIdInOrderByEffectiveFromDesc(List.of(root.getId(), branch.getId()))
                .stream()
                .filter(c -> c.getEffectiveTo() == null && c.getSubjectType() == PayrollSubjectType.TEACHER)
                .map(StaffCompensation::getStaffId)
                .filter(teacherId::equals)
                .count();
        assertEquals(2, open, "Ký ở chi nhánh không được đóng hợp đồng của trụ sở (V12).");

        assertEquals(200, generate(ownerUserOf(root)).getResponse().getStatus());
        assertEquals(200, generate(ownerUserOf(branch)).getResponse().getStatus());
        assertEquals(0, baseLines(periodOf(root)).get(0).getAmount().compareTo(BigDecimal.valueOf(100_000)),
                "Trụ sở chỉ trả 1 buổi dạy ở lớp trụ sở.");
        assertEquals(0, baseLines(periodOf(branch)).get(0).getAmount().compareTo(BigDecimal.valueOf(400_000)),
                "Chi nhánh trả 2 buổi × đơn giá của chi nhánh.");
    }

    @Test
    @DisplayName("P4.10d: chi nhánh không thấy kỳ chi nhánh khác; trụ sở xem được nhưng không sửa")
    void branchPeriodsAreIsolated() throws Exception {
        Partner root = rootCenter("P410d");
        Partner a = selfPaid(branchOf(root, "a"));
        Partner b = selfPaid(branchOf(root, "b"));
        PayrollPeriod periodA = payrollPeriodRepository.save(PayrollPeriod.builder()
                .partnerId(a.getId()).period(MONTH).status(PayrollPeriodStatus.DRAFT).currency("VND").build());

        int siblingRead = mockMvc.perform(get("/api/partner/payroll/periods/" + periodA.getId())
                        .header("Authorization", bearer(ownerUserOf(b))))
                .andReturn().getResponse().getStatus();
        assertEquals(403, siblingRead);

        MvcResult rootList = mockMvc.perform(get("/api/partner/payroll/periods")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();
        assertEquals(200, rootList.getResponse().getStatus());
        assertTrue(body(rootList).contains("\"partnerId\":" + a.getId()), "Trụ sở thấy kỳ của chi nhánh để duyệt.");

        assertEquals(403, action(ownerUserOf(root), periodA, "lock"), "Trụ sở không chốt thay chi nhánh tự chạy lương.");

        // Tắt công tắc → trụ sở tiếp quản kỳ dở dang, kẻo không còn ai chốt được.
        a.setDelegatedCapabilities(new ArrayList<>());
        partnerRepository.save(a);
        assertEquals(200, action(ownerUserOf(root), periodA, "lock"));
    }

    @Test
    @DisplayName("P4.10e: mỗi chi nhánh tự đặt quy định khấu trừ; tỷ lệ hoa hồng tái tục chỉ trụ sở đặt")
    void deductionRulesArePerBranch() throws Exception {
        Partner root = rootCenter("P410e");
        Partner branch = selfPaid(branchOf(root, "ct"));
        User branchOwner = ownerUserOf(branch);
        Integer staffId = staffIdOf(staffOf(branch, StaffRole.RECEPTION));

        MvcResult rule = mockMvc.perform(post("/api/partner/payroll/deduction-rules")
                        .header("Authorization", bearer(branchOwner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"BHXH\",\"percent\":8}"))
                .andReturn();
        assertEquals(200, rule.getResponse().getStatus(), body(rule));

        MvcResult rootRules = mockMvc.perform(get("/api/partner/payroll/deduction-rules")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();
        assertFalse(body(rootRules).contains("BHXH"), "Quy định của chi nhánh không lọt sang trụ sở.");

        signContract(branchOwner, staffId, PayrollSubjectType.STAFF, 10_000_000, "MONTHLY");
        assertEquals(200, generate(branchOwner).getResponse().getStatus());
        BigDecimal deducted = payrollItemRepository.findByPeriodIdOrderByStaffIdAscItemTypeAsc(periodOf(branch).getId())
                .stream()
                .filter(i -> i.getItemType() == PayrollItemType.DEDUCTION && i.getRuleId() != null)
                .map(PayrollItem::getAmount)
                .findFirst().orElseThrow();
        assertEquals(0, deducted.compareTo(BigDecimal.valueOf(800_000)));

        int commission = mockMvc.perform(put("/api/partner/payroll/renewal-commission")
                        .header("Authorization", bearer(branchOwner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"percent\":5}"))
                .andReturn().getResponse().getStatus();
        assertEquals(403, commission);
    }

    @Test
    @DisplayName("P4.10f: nhân viên chi nhánh thấy phiếu lương của kỳ chi nhánh sau khi trụ sở duyệt")
    void branchStaffSeesBranchPayslip() throws Exception {
        Partner root = rootCenter("P410f");
        Partner branch = selfPaid(branchOf(root, "vt"));
        User branchOwner = ownerUserOf(branch);
        User cashier = staffOf(branch, StaffRole.RECEPTION);

        signContract(branchOwner, staffIdOf(cashier), PayrollSubjectType.STAFF, 6_000_000, "MONTHLY");
        generate(branchOwner);
        PayrollPeriod period = periodOf(branch);
        assertEquals(200, action(branchOwner, period, "lock"));
        assertEquals(200, action(ownerUserOf(root), period, "approve"));

        MvcResult mine = mockMvc.perform(get("/api/partner/payroll/me/periods")
                        .header("Authorization", bearer(cashier)))
                .andReturn();
        assertEquals(200, mine.getResponse().getStatus());
        assertTrue(body(mine).contains("\"periodId\":" + period.getId()), body(mine));
    }

    @Test
    @DisplayName("P4.10g: danh sách ký lương theo đơn vị trả — kế toán đọc được, bỏ người đơn vị không trả")
    void payrollSubjectsFollowThePayingUnit() throws Exception {
        Partner root = rootCenter("P410g");
        Partner selfPaidBranch = selfPaid(branchOf(root, "hp"));
        Partner hqPaidBranch = branchOf(root, "qn");
        Integer rootStaff = staffIdOf(staffOf(root, StaffRole.RECEPTION));
        Integer selfPaidStaff = staffIdOf(staffOf(selfPaidBranch, StaffRole.RECEPTION));
        Integer hqPaidStaff = staffIdOf(staffOf(hqPaidBranch, StaffRole.RECEPTION));
        Integer teacherId = teacherIdOf(teacherOf(root));
        teacherZoneAssignmentRepository.save(TeacherZoneAssignment.builder()
                .teacherId(teacherId).zoneId(selfPaidBranch.getId()).build());

        // Kế toán trụ sở: danh bạ nhân viên/giáo viên trả 403 cho họ — đây là đường duy nhất.
        Set<String> atRoot = subjectKeys(staffOf(root, StaffRole.ACCOUNTANT));
        assertTrue(atRoot.contains("STAFF:" + rootStaff));
        assertTrue(atRoot.contains("STAFF:" + hqPaidStaff), "Trụ sở vẫn trả lương chi nhánh tắt công tắc.");
        assertFalse(atRoot.contains("STAFF:" + selfPaidStaff), "Chi nhánh tự chạy lương thì trụ sở không ký.");
        assertTrue(atRoot.contains("TEACHER:" + teacherId), "Trụ sở ký được với mọi giáo viên trong pool.");

        assertEquals(Set.of("STAFF:" + selfPaidStaff, "TEACHER:" + teacherId), subjectKeys(ownerUserOf(selfPaidBranch)),
                "Chi nhánh chỉ thấy người của mình + giáo viên dạy ở mình.");
        assertEquals(403, getAs(ownerUserOf(hqPaidBranch), "/api/partner/payroll/subjects").getResponse().getStatus(),
                "Chi nhánh chưa bật công tắc thì không quản lương.");
    }

    @Test
    @DisplayName("P4.10h: cờ writable khớp quyền ghi — trụ sở chỉ xem kỳ chi nhánh tự chạy, tiếp quản khi tắt công tắc")
    void periodWritableFlagMirrorsWriteAccess() throws Exception {
        Partner root = rootCenter("P410h");
        Partner branch = selfPaid(branchOf(root, "bd"));
        PayrollPeriod rootPeriod = draftPeriodOf(root);
        PayrollPeriod branchPeriod = draftPeriodOf(branch);

        Map<Integer, Boolean> asRoot = writableById(ownerUserOf(root));
        assertTrue(asRoot.get(rootPeriod.getId()));
        assertFalse(asRoot.get(branchPeriod.getId()), "Kỳ chi nhánh tự chạy: trụ sở chỉ xem và duyệt.");
        assertTrue(writableById(ownerUserOf(branch)).get(branchPeriod.getId()));

        branch.setDelegatedCapabilities(new ArrayList<>());
        partnerRepository.save(branch);
        assertTrue(writableById(ownerUserOf(root)).get(branchPeriod.getId()),
                "Tắt công tắc: trụ sở tiếp quản kỳ dở dang (cùng luật với findWritablePeriod).");
        MvcResult detail = getAs(ownerUserOf(root), "/api/partner/payroll/periods/" + branchPeriod.getId());
        assertEquals(200, detail.getResponse().getStatus(), body(detail));
        assertTrue(objectMapper.readTree(body(detail)).get("period").get("writable").asBoolean(),
                "Màn chi tiết đọc cùng cờ với danh sách.");
    }
}
