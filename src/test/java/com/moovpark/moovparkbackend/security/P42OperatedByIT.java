package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * P4.2 (docs/ROLE_FUNCTION_MAP.md §11.2, §11.12) — người vận hành của node con: ROOT (chi nhánh
 * trực thuộc / khu tự vận hành) hoặc THIRD_PARTY (chi nhánh nhượng quyền / khu cho thuê). Đơn vị
 * của công ty khác luôn có công tắc nhân sự, tuyển dụng, giáo viên, lương — root không tắt được.
 */
class P42OperatedByIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;

    private MvcResult setOperator(User as, Partner root, Partner branch, String operatedBy) throws Exception {
        String value = operatedBy == null ? "null" : "\"" + operatedBy + "\"";
        return mockMvc.perform(patch("/api/partners/" + root.getId() + "/sub-partners/" + branch.getId() + "/operator")
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operatedBy\":" + value + "}"))
                .andReturn();
    }

    private MvcResult setCaps(User as, Partner root, Partner branch, List<DelegatedCapability> caps) throws Exception {
        String json = caps.stream().map(c -> "\"" + c.name() + "\"")
                .collect(Collectors.joining(",", "{\"capabilities\":[", "]}"));
        return mockMvc.perform(put("/api/partners/" + root.getId() + "/sub-partners/" + branch.getId() + "/capabilities")
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andReturn();
    }

    private int status(MvcResult result) {
        return result.getResponse().getStatus();
    }

    private Partner reload(Partner p) {
        return partnerRepository.findById(p.getId()).orElseThrow();
    }

    private Map<String, Object> claimsOf(User u) {
        return transactionTemplate.execute(tx -> tokenClaimsBuilder.buildClaims(u));
    }

    @Test
    @DisplayName("P4.2a: tạo chi nhánh nhượng quyền — lưu người vận hành, bật sẵn công tắc khoá, danh sách trả operatedBy")
    void rootCreatesThirdPartyBranch() throws Exception {
        Partner root = rootCenter("P42a");
        root.setPartnerQuota(5);
        partnerRepository.save(root);
        String email = "franchise-" + uid() + "@test.local";

        MvcResult created = mockMvc.perform(post("/api/partners/" + root.getId() + "/sub-partners")
                        .header("Authorization", bearer(ownerUserOf(root)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","name":"Nhượng quyền Q7","phone":"0900000002","operatedBy":"THIRD_PARTY"}"""
                                .formatted(email)))
                .andReturn();
        assertEquals(201, status(created), body(created));

        int branchId = objectMapper.readTree(body(created)).get("partnerId").asInt();
        Partner branch = partnerRepository.findById(branchId).orElseThrow();
        assertEquals(OperatedBy.THIRD_PARTY, branch.getOperatedBy());
        assertTrue(branch.getDelegatedCapabilities().containsAll(DelegatedCapability.thirdPartyLocked()));

        MvcResult list = mockMvc.perform(get("/api/partners/center/sub-partners")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();
        assertEquals(200, status(list), body(list));
        JsonNode row = StreamSupport.stream(objectMapper.readTree(body(list)).spliterator(), false)
                .filter(n -> n.get("id").asInt() == branchId)
                .findFirst().orElseThrow();
        assertEquals("THIRD_PARTY", row.get("operatedBy").asText());
    }

    @Test
    @DisplayName("P4.2b: sang THIRD_PARTY thì bật + khoá công tắc người/lương; về ROOT giữ nguyên và tắt được")
    void switchingOperatorLocksPeopleAndPayroll() throws Exception {
        Partner root = rootCenter("P42b");
        Partner branch = branchOf(root, "q7");
        User owner = ownerUserOf(root);

        assertEquals(204, status(setOperator(owner, root, branch, "THIRD_PARTY")));
        Partner franchise = reload(branch);
        assertEquals(OperatedBy.THIRD_PARTY, franchise.getOperatedBy());
        assertTrue(franchise.getDelegatedCapabilities().containsAll(DelegatedCapability.thirdPartyLocked()));

        assertEquals(400, status(setCaps(owner, root, branch, List.of(DelegatedCapability.MANAGE_STUDENTS))),
                "Không tắt được nhân sự/giáo viên/lương của đơn vị đối tác.");
        List<DelegatedCapability> withLocks = new ArrayList<>(DelegatedCapability.thirdPartyLocked());
        withLocks.add(DelegatedCapability.MANAGE_STUDENTS);
        assertEquals(200, status(setCaps(owner, root, branch, withLocks)));

        assertEquals(204, status(setOperator(owner, root, branch, "ROOT")));
        Partner own = reload(branch);
        assertEquals(OperatedBy.ROOT, own.getOperatedBy());
        assertTrue(own.getDelegatedCapabilities().containsAll(withLocks), "Về ROOT không tự tắt công tắc nào.");
        assertEquals(200, status(setCaps(owner, root, branch, List.of())), "Đơn vị của root thì root tắt được.");
    }

    @Test
    @DisplayName("P4.2c: chỉ chủ root của chính cây đổi được người vận hành")
    void onlyTheOwningRootSetsTheOperator() throws Exception {
        Partner root = rootCenter("P42c");
        Partner branch = branchOf(root, "hn");
        Partner otherRoot = rootCenter("P42c-other");

        assertEquals(403, status(setOperator(ownerUserOf(branch), root, branch, "THIRD_PARTY")),
                "Chủ chi nhánh không tự đổi người vận hành.");
        assertEquals(403, status(setOperator(staffOf(root, StaffRole.ACCOUNTANT), root, branch, "THIRD_PARTY")),
                "Kế toán không đổi điều khoản hợp đồng.");
        assertEquals(403, status(setOperator(ownerUserOf(otherRoot), root, branch, "THIRD_PARTY")),
                "Chủ cây khác không mượn path của cây này được.");
        assertEquals(400, status(setOperator(ownerUserOf(otherRoot), otherRoot, branch, "THIRD_PARTY")),
                "Chi nhánh không thuộc cây của người gọi.");
        assertEquals(400, status(setOperator(ownerUserOf(root), root, branch, null)), "Thiếu operatedBy.");
        assertEquals(400, status(setOperator(ownerUserOf(root), root, branch, "PARTNER")), "Giá trị lạ.");
        assertEquals(OperatedBy.ROOT, reload(branch).getOperatedBy());
    }

    @Test
    @DisplayName("P4.2d: claim operatedBy chỉ có ở node con do đối tác vận hành — cho cả chủ lẫn nhân viên")
    void operatedByClaimMarksThirdPartyNodes() {
        Partner root = rootCenter("P42d");
        Partner franchise = branchOf(root, "fr");
        franchise.setOperatedBy(OperatedBy.THIRD_PARTY);
        partnerRepository.save(franchise);
        Partner own = branchOf(root, "own");

        assertEquals("THIRD_PARTY", claimsOf(ownerUserOf(franchise)).get("operatedBy"));
        assertEquals("THIRD_PARTY", claimsOf(staffOf(franchise, StaffRole.RECEPTION)).get("operatedBy"));
        assertFalse(claimsOf(ownerUserOf(own)).containsKey("operatedBy"), "Thiếu claim = đơn vị của root.");
        assertFalse(claimsOf(staffOf(own, StaffRole.RECEPTION)).containsKey("operatedBy"));
        assertFalse(claimsOf(ownerUserOf(root)).containsKey("operatedBy"));
        assertFalse(claimsOf(staffOf(root, StaffRole.ACCOUNTANT)).containsKey("operatedBy"));
    }

    @Test
    @DisplayName("P4.2e: root không bao giờ mang THIRD_PARTY (CHECK của V13)")
    void rootCannotBeThirdParty() {
        Partner root = rootCenter("P42e");
        root.setOperatedBy(OperatedBy.THIRD_PARTY);
        assertThrows(DataIntegrityViolationException.class, () -> partnerRepository.saveAndFlush(root));
    }
}
