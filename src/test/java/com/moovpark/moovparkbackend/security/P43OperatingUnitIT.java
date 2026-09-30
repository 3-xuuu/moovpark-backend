package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.StaffCompensation;
import com.moovpark.moovparkbackend.models.TeacherZoneAssignment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffCompensationRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.OperatingUnitService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * P4.3 (docs/ROLE_FUNCTION_MAP.md §11.3 luật 2 + 5) — đơn vị vận hành (ĐVVH) và khu tự vận hành:
 * khu tự vận hành của tổ hợp không cầm tiền, không hoa hồng, không lương riêng; tiền của nó về
 * tổ hợp. Chi nhánh nhượng quyền mặc định tự thu; root không trả lương giáo viên của đối tác.
 */
class P43OperatingUnitIT extends RoleAuditTestSupport {

    @Autowired OperatingUnitService operatingUnitService;
    @Autowired BankAccountService bankAccountService;
    @Autowired StaffCompensationRepository compensationRepository;
    @Autowired TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
    @Autowired ObjectMapper objectMapper;

    private Partner rootComplex(String name) {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        return partnerRepository.save(Partner.builder()
                .name(name + "-" + uid())
                .type(PartnerType.COMPLEX)
                .userId(owner.getId())
                .status(PartnerStatus.ACTIVATE)
                .planName("PRO")
                .build());
    }

    private Partner operated(Partner node, OperatedBy operatedBy, DelegatedCapability... caps) {
        node.setOperatedBy(operatedBy);
        node.setDelegatedCapabilities(new ArrayList<>(List.of(caps)));
        return partnerRepository.save(node);
    }

    private int send(MvcResult r) {
        return r.getResponse().getStatus();
    }

    private MvcResult setCaps(Partner root, Partner zone, DelegatedCapability... caps) throws Exception {
        String json = java.util.Arrays.stream(caps).map(c -> "\"" + c.name() + "\"")
                .collect(Collectors.joining(",", "{\"capabilities\":[", "]}"));
        return mockMvc.perform(put("/api/partners/" + root.getId() + "/sub-partners/" + zone.getId() + "/capabilities")
                        .header("Authorization", bearer(ownerUserOf(root)))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
    }

    private MvcResult setCommission(Partner root, Partner zone, String percent) throws Exception {
        return mockMvc.perform(patch("/api/partners/" + root.getId() + "/sub-partners/" + zone.getId() + "/commission")
                        .header("Authorization", bearer(ownerUserOf(root)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"commissionPercent\":" + percent + "}"))
                .andReturn();
    }

    private MvcResult setOperator(Partner root, Partner zone, OperatedBy operatedBy) throws Exception {
        return mockMvc.perform(patch("/api/partners/" + root.getId() + "/sub-partners/" + zone.getId() + "/operator")
                        .header("Authorization", bearer(ownerUserOf(root)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operatedBy\":\"" + operatedBy + "\"}"))
                .andReturn();
    }

    private Partner reload(Partner p) {
        return partnerRepository.findById(p.getId()).orElseThrow();
    }

    @Test
    @DisplayName("P4.3a: operatingUnitOf theo §11.3 luật 5")
    void operatingUnitFollowsRuleFive() {
        Partner center = rootCenter("P43a");
        Partner ownBranch = branchOf(center, "own");
        Partner franchise = operated(branchOf(center, "fr"), OperatedBy.THIRD_PARTY);
        Partner complex = rootComplex("P43a-x");
        Partner ownZone = branchOf(complex, "robotics");
        Partner leased = operated(branchOf(complex, "kids"), OperatedBy.THIRD_PARTY);

        assertNull(operatingUnitService.operatingUnitOf(center), "Trụ sở CENTER không bán gì — không phải ĐVVH.");
        assertEquals(ownBranch.getId(), operatingUnitService.operatingUnitOf(ownBranch));
        assertEquals(franchise.getId(), operatingUnitService.operatingUnitOf(franchise));
        assertEquals(complex.getId(), operatingUnitService.operatingUnitOf(complex));
        assertEquals(complex.getId(), operatingUnitService.operatingUnitOf(ownZone), "Khu tự vận hành thuộc tổ hợp.");
        assertEquals(leased.getId(), operatingUnitService.operatingUnitOf(leased));
    }

    @Test
    @DisplayName("P4.3b: tiền của khu tự vận hành luôn về tổ hợp, kể cả khi còn sót công tắc + STK riêng")
    void selfOperatedZoneMoneyGoesToTheComplex() {
        Partner complex = rootComplex("P43b");
        BankAccount own = new BankAccount("0011", "VCB", "KHU", null, true, "970436");
        Partner ownZone = operated(branchOf(complex, "own"), OperatedBy.ROOT, DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        ownZone.setBankAccounts(new ArrayList<>(List.of(own)));
        partnerRepository.save(ownZone);
        Partner leased = operated(branchOf(complex, "leased"), OperatedBy.THIRD_PARTY,
                DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        leased.setBankAccounts(new ArrayList<>(List.of(own)));
        partnerRepository.save(leased);

        assertEquals(complex.getId(), bankAccountService.resolvePaymentBankOwnerId(ownZone.getId()),
                "Khu tự vận hành không cầm tiền (§11.3 luật 2).");
        assertEquals(leased.getId(), bankAccountService.resolvePaymentBankOwnerId(leased.getId()),
                "Khu cho thuê tự thu khi hợp đồng cho phép (công tắc bật).");
    }

    @Test
    @DisplayName("P4.3c: khu tự vận hành không nhận quyền STK/cổng/lương và không có hoa hồng; khu cho thuê thì được")
    void selfOperatedZoneRejectsMoneyAndPayroll() throws Exception {
        Partner complex = rootComplex("P43c");
        Partner ownZone = branchOf(complex, "own");
        Partner leased = operated(branchOf(complex, "leased"), OperatedBy.THIRD_PARTY,
                DelegatedCapability.thirdPartyLocked().toArray(DelegatedCapability[]::new));

        assertEquals(400, send(setCaps(complex, ownZone, DelegatedCapability.MANAGE_BANK_ACCOUNTS)));
        assertEquals(400, send(setCaps(complex, ownZone, DelegatedCapability.PREPARE_BRANCH_PAYROLL)));
        assertEquals(200, send(setCaps(complex, ownZone, DelegatedCapability.MANAGE_REPORTS)),
                "Luật 2 chỉ nói về tiền và lương.");
        assertEquals(400, send(setCommission(complex, ownZone, "5")));
        assertEquals(204, send(setCommission(complex, ownZone, "0")));

        List<DelegatedCapability> leasedCaps = new ArrayList<>(DelegatedCapability.thirdPartyLocked());
        leasedCaps.add(DelegatedCapability.MANAGE_BANK_ACCOUNTS);
        assertEquals(200, send(setCaps(complex, leased, leasedCaps.toArray(DelegatedCapability[]::new))));
        assertEquals(204, send(setCommission(complex, leased, "12")));
    }

    @Test
    @DisplayName("P4.3d: khu về tự vận hành thì bỏ quyền tiền/lương và % thuê; chi nhánh thành nhượng quyền thì tự thu")
    void operatorSwitchAppliesMoneyRules() throws Exception {
        Partner complex = rootComplex("P43d");
        List<DelegatedCapability> caps = new ArrayList<>(DelegatedCapability.thirdPartyLocked());
        caps.addAll(DelegatedCapability.franchiseMoneyDefaults());
        Partner leased = operated(branchOf(complex, "leased"), OperatedBy.THIRD_PARTY,
                caps.toArray(DelegatedCapability[]::new));
        leased.setCommissionPercent(new BigDecimal("12.00"));
        partnerRepository.save(leased);

        assertEquals(204, send(setOperator(complex, leased, OperatedBy.ROOT)));
        Partner nowOwn = reload(leased);
        assertTrue(DelegatedCapability.notForSelfOperatedZone().stream().noneMatch(nowOwn.getDelegatedCapabilities()::contains));
        assertTrue(nowOwn.getDelegatedCapabilities().contains(DelegatedCapability.MANAGE_STAFF),
                "Quyền không thuộc luật 2 giữ nguyên — root tự tắt.");
        assertEquals(0, nowOwn.getCommissionPercent().signum());

        Partner center = rootCenter("P43d-c");
        Partner branch = branchOf(center, "q7");
        assertEquals(204, send(setOperator(center, branch, OperatedBy.THIRD_PARTY)));
        assertTrue(reload(branch).getDelegatedCapabilities().containsAll(DelegatedCapability.franchiseMoneyDefaults()),
                "Nhượng quyền mặc định tự thu (§11.3 luật 3).");
    }

    @Test
    @DisplayName("P4.3e: bảng lương root bỏ giáo viên chỉ dạy cho đối tác, trừ khi root đã ký hợp đồng")
    void rootPayrollSkipsPartnerOnlyTeachers() throws Exception {
        Partner center = rootCenter("P43e");
        Partner franchise = operated(branchOf(center, "fr"), OperatedBy.THIRD_PARTY,
                DelegatedCapability.thirdPartyLocked().toArray(DelegatedCapability[]::new));
        Partner own = branchOf(center, "own");
        Integer partnerOnly = teacherIdOf(teacherOf(center));
        Integer shared = teacherIdOf(teacherOf(center));
        Integer unassigned = teacherIdOf(teacherOf(center));
        teacherZoneAssignmentRepository.save(TeacherZoneAssignment.builder().teacherId(partnerOnly).zoneId(franchise.getId()).build());
        teacherZoneAssignmentRepository.save(TeacherZoneAssignment.builder().teacherId(shared).zoneId(franchise.getId()).build());
        teacherZoneAssignmentRepository.save(TeacherZoneAssignment.builder().teacherId(shared).zoneId(own.getId()).build());

        Set<String> atRoot = subjectKeys(ownerUserOf(center));
        assertFalse(atRoot.contains("TEACHER:" + partnerOnly), "Giáo viên của đối tác do đối tác trả.");
        assertTrue(atRoot.contains("TEACHER:" + shared), "Còn dạy ở đơn vị của root.");
        assertTrue(atRoot.contains("TEACHER:" + unassigned));
        assertEquals(404, send(signTeacher(ownerUserOf(center), partnerOnly)));

        compensationRepository.save(StaffCompensation.builder()
                .partnerId(center.getId()).staffId(partnerOnly).subjectType(PayrollSubjectType.TEACHER)
                .effectiveFrom(LocalDate.now().withDayOfMonth(1)).baseAmount(new BigDecimal("1000000"))
                .currency("VND").build());
        assertTrue(subjectKeys(ownerUserOf(center)).contains("TEACHER:" + partnerOnly),
                "Root đã ký thì root trả — không âm thầm rơi khỏi kỳ lương.");
    }

    private MvcResult signTeacher(User as, Integer teacherId) throws Exception {
        return mockMvc.perform(post("/api/partner/payroll/compensations")
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"staffId\":%d,\"subjectType\":\"TEACHER\",\"baseAmount\":1000000}".formatted(teacherId)))
                .andReturn();
    }

    private Set<String> subjectKeys(User as) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/partner/payroll/subjects").header("Authorization", bearer(as)))
                .andReturn();
        assertEquals(200, send(result), body(result));
        Set<String> keys = new HashSet<>();
        objectMapper.readTree(body(result))
                .forEach(n -> keys.add(n.get("subjectType").asText() + ":" + n.get("id").asInt()));
        return keys;
    }
}
