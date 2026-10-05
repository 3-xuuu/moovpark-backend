package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.points.PointsAccessGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm cho chuỗi trung tâm Hyper License (docs/WALLET_POINTS_PLAN.md §6 Q1, §7.10): một ví cho cả chuỗi,
 * chi nhánh trực thuộc bán và nhận nạp, chi nhánh nhượng quyền không tham gia.
 */
class PointCenterChainFlowIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;
    @Autowired PointsAccessGuard accessGuard;

    /** {@code RoleAuditTestSupport} mock {@code PlanQuotaValidator} — xem {@code PointTopupFlowIT}. */
    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Chỉ CENTER gói Hyper License có ví điểm; CENTER gói khác thì không")
    void onlyHyperCentersHavePoints() throws Exception {
        Partner hyper = hyperCenter("PtHyper");
        Partner pro = rootCenter("PtPro");

        assertThat(accessGuard.isAvailable(hyper.getId())).isTrue();
        assertThat(accessGuard.isAvailable(pro.getId())).isFalse();
        call(put("/api/partner/points/program").content(PROGRAM), ownerUserOf(pro), 403);
    }

    @Test
    @DisplayName("Chi nhánh trực thuộc bán và nhận nạp; chi nhánh nhượng quyền không tham gia")
    void ownBranchesSellAndTopUpFranchiseBranchesDoNot() throws Exception {
        Partner center = hyperCenter("PtChain");
        User owner = ownerUserOf(center);
        call(put("/api/partner/points/program").content(PROGRAM), owner, 200);
        int pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 200k\",\"paidPoints\":200,\"bonusPoints\":20}"), owner, 201)).get("id").asInt();

        Partner branchA = branch(center, "Cơ sở A", OperatedBy.ROOT);
        Partner branchB = branch(center, "Cơ sở B", OperatedBy.ROOT);
        Partner franchise = branch(center, "Nhượng quyền", OperatedBy.THIRD_PARTY);

        int book = item(owner, branchB.getId(), "Sách", 50, 201);
        item(owner, franchise.getId(), "Đồng phục", 80, 403);
        item(ownerUserOf(franchise), franchise.getId(), "Đồng phục", 80, 403);

        // Phụ huynh học ở cơ sở A, nạp tại lễ tân cơ sở A (thu hộ trụ sở).
        User parent = parentOf(branchA);
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        User receptionA = staffOf(branchA, StaffRole.RECEPTION);
        String q = parentRepository.findByUserId(parent.getId()).orElseThrow().getFullName();
        call(get("/api/partner/points/customers").param("q", q), receptionA, 200);
        call(get("/api/partner/points/customers").param("q", q), staffOf(franchise, StaffRole.RECEPTION), 403);
        topUp(receptionA, parentId, pkg, 201);
        topUp(staffOf(franchise, StaffRole.RECEPTION), parentId, pkg, 403);

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertEquals(200, wallet.get("paidBalance").asInt());
        assertEquals(20, wallet.get("bonusBalance").asInt());
        assertThat(json(call(get("/api/app/points/catalog"), parent, 200))).hasSize(1);

        // Tiêu ở cơ sở B: một ví cho cả chuỗi.
        String token = json(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":100}"), parent, 201))
                .get("token").asText();
        call(post("/api/partner/points/pos/orders").header("Idempotency-Key", "o-" + uid())
                .content("{\"token\":\"" + token + "\",\"sellerNodeId\":" + branchB.getId()
                        + ",\"items\":[{\"itemId\":" + book + ",\"quantity\":1}]}"),
                staffOf(branchB, StaffRole.RECEPTION), 201);
        JsonNode after = json(call(get("/api/app/points/wallet"), parent, 200));
        assertEquals(170, after.get("paidBalance").asInt() + after.get("bonusBalance").asInt());

        // Quầy nhượng quyền không trừ điểm.
        String second = json(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":10}"), parent, 201))
                .get("token").asText();
        JsonNode refused = json(call(post("/api/partner/points/pos/resolve")
                .content("{\"token\":\"" + second + "\",\"sellerNodeId\":" + franchise.getId() + "}"),
                staffOf(franchise, StaffRole.RECEPTION), 400));
        assertEquals("POINT_FRANCHISE_NOT_SUPPORTED", refused.get("errorCode").asText());
    }

    // ─────────────────────────── helpers ───────────────────────────

    private static final String PROGRAM = "{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
            + "\"bonusExpiryDays\":90,\"noPinLimitPoints\":300}";

    private Partner hyperCenter(String name) {
        Partner center = rootCenter(name);
        center.setPlanName("Hyper License");
        center.setCountry("VN");
        return partnerRepository.save(center);
    }

    private Partner branch(Partner root, String name, OperatedBy operatedBy) {
        Partner branch = branchOf(root, name);
        branch.setOperatedBy(operatedBy);
        return partnerRepository.save(branch);
    }

    private int item(User as, Integer sellerNodeId, String name, int points, int expectedStatus) throws Exception {
        MvcResult result = call(post("/api/partner/points/catalog").content("{\"sellerNodeId\":" + sellerNodeId
                + ",\"name\":\"" + name + "\",\"category\":\"OTHER\",\"pricePoints\":" + points + "}"), as, expectedStatus);
        return expectedStatus == 201 ? json(result).get("id").asInt() : -1;
    }

    private void topUp(User staff, Integer parentId, int packageId, int expectedStatus) throws Exception {
        call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + parentId
                + ",\"packageId\":" + packageId + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                staff, expectedStatus);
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
