package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P3 (docs/ROLE_FUNCTION_MAP.md §10) — ai vào được trang Đối soát, và ai đặt được tỷ lệ
 * hoa hồng.
 *
 * <p>Chạy trên SecurityFilterChain thật vì cái cần chốt là THỨ TỰ rule URL: route
 * {@code /api/partner/settlements} phải khớp {@code SETTLEMENT_ROUTES} TRƯỚC khi
 * {@code /api/partner/**} của CHAIN_MANAGEMENT_ROUTES kịp khớp — cùng loại bẫy đã làm L8
 * phải sửa. Unit test service không nhìn thấy lỗi kiểu này.</p>
 */
class P3SettlementRouteIT extends RoleAuditTestSupport {

    private static final String SETTLEMENTS = "/api/partner/settlements";

    @Test
    @DisplayName("P3: chủ root xem được đối soát root ↔ chi nhánh")
    void rootOwnerCanReadSettlement() throws Exception {
        Partner center = rootCenter("S1");
        User owner = ownerUserOf(center);

        MvcResult r = mockMvc.perform(get(SETTLEMENTS).param("period", "2026-09")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(), "Chủ root phải xem được đối soát. body=" + body(r));
    }

    @Test
    @DisplayName("P3: kế toán xem được đối soát — cùng tập role với Doanh thu (L8)")
    void accountantCanReadSettlement() throws Exception {
        Partner center = rootCenter("S2");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);

        MvcResult r = mockMvc.perform(get(SETTLEMENTS).param("period", "2026-09")
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(), "Kế toán phải xem được đối soát. body=" + body(r));
    }

    @Test
    @DisplayName("P3: chủ chi nhánh xem được, và chỉ thấy dòng của chính mình")
    void branchOwnerSeesOnlyItsOwnRow() throws Exception {
        Partner center = rootCenter("S3");
        Partner branch = branchOf(center, "Zone S3");
        User branchOwner = ownerUserOf(branch);

        MvcResult r = mockMvc.perform(get(SETTLEMENTS).param("period", "2026-09")
                        .header("Authorization", bearer(branchOwner)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(), "Chủ chi nhánh phải xem được. body=" + body(r));
        String body = body(r);
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("\"scope\":\"BRANCH\""),
                "Chi nhánh phải nhận scope BRANCH (1 dòng của chính nó), body=" + body);
    }

    @Test
    @DisplayName("P3: lễ tân không xem được đối soát — 403")
    void receptionCannotReadSettlement() throws Exception {
        Partner center = rootCenter("S4");
        User reception = staffOf(center, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(get(SETTLEMENTS).param("period", "2026-09")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus(),
                "Đối soát là số liệu tài chính — lễ tân không xem (cùng luật với Doanh thu, P1-6).");
    }

    @Test
    @DisplayName("P3: kế toán gắn root CHỐT được kỳ đối soát — đó là việc giữ sổ chuỗi")
    void accountantAtRootCanClosePeriod() throws Exception {
        Partner center = rootCenter("S10");
        Partner branch = branchOf(center, "Zone S10");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);

        MvcResult r = mockMvc.perform(post(SETTLEMENTS + "/branches/" + branch.getId() + "/close")
                        .param("period", "2026-09")
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(), "Kế toán gắn root phải chốt được kỳ. body=" + body(r));
    }

    @Test
    @DisplayName("P3: chủ chi nhánh KHÔNG chốt được kỳ — chi nhánh chỉ xem (§4)")
    void branchOwnerCannotClosePeriod() throws Exception {
        Partner center = rootCenter("S11");
        Partner branch = branchOf(center, "Zone S11");
        User branchOwner = ownerUserOf(branch);

        MvcResult r = mockMvc.perform(post(SETTLEMENTS + "/branches/" + branch.getId() + "/close")
                        .param("period", "2026-09")
                        .header("Authorization", bearer(branchOwner)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus(),
                "Chi nhánh chỉ xem đối soát, không chốt kỳ. body=" + body(r));
    }

    @Test
    @DisplayName("P3: lễ tân không chốt được kỳ — chặn ngay ở tầng route")
    void receptionCannotClosePeriod() throws Exception {
        Partner center = rootCenter("S12");
        Partner branch = branchOf(center, "Zone S12");
        User reception = staffOf(center, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(post(SETTLEMENTS + "/branches/" + branch.getId() + "/close")
                        .param("period", "2026-09")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus(), "body=" + body(r));
    }

    @Test
    @DisplayName("P3: chốt hai lần cùng một kỳ bị từ chối")
    void closingTheSamePeriodTwiceIsRefused() throws Exception {
        Partner center = rootCenter("S13");
        Partner branch = branchOf(center, "Zone S13");
        User owner = ownerUserOf(center);

        mockMvc.perform(post(SETTLEMENTS + "/branches/" + branch.getId() + "/close")
                .param("period", "2026-09").header("Authorization", bearer(owner)));

        MvcResult again = mockMvc.perform(post(SETTLEMENTS + "/branches/" + branch.getId() + "/close")
                        .param("period", "2026-09")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        assertEquals(400, again.getResponse().getStatus(),
                "Kỳ đã chốt thì không chốt lại. body=" + body(again));
    }

    @Test
    @DisplayName("P3: kế toán KHÔNG đặt được tỷ lệ hoa hồng — đó là điều khoản hợp đồng, chỉ chủ root")
    void accountantCannotSetCommissionRate() throws Exception {
        Partner center = rootCenter("S5");
        Partner branch = branchOf(center, "Zone S5");
        User accountant = staffOf(center, StaffRole.ACCOUNTANT);

        MvcResult r = mockMvc.perform(patch("/api/partners/" + center.getId()
                        + "/sub-partners/" + branch.getId() + "/commission")
                        .contentType("application/json")
                        .content("{\"commissionPercent\":7.5}")
                        .header("Authorization", bearer(accountant)))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus(),
                "Chỉ chủ root đặt được % hoa hồng. body=" + body(r));
    }

    @Test
    @DisplayName("P3: chủ root đặt được tỷ lệ hoa hồng cho chi nhánh con của mình")
    void rootOwnerCanSetCommissionRate() throws Exception {
        Partner center = rootCenter("S6");
        Partner branch = branchOf(center, "Zone S6");
        User owner = ownerUserOf(center);

        MvcResult r = mockMvc.perform(patch("/api/partners/" + center.getId()
                        + "/sub-partners/" + branch.getId() + "/commission")
                        .contentType("application/json")
                        .content("{\"commissionPercent\":7.5}")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        assertEquals(204, r.getResponse().getStatus(), "Chủ root phải đặt được. body=" + body(r));
    }

    @Test
    @DisplayName("P3: tỷ lệ ngoài khoảng 0-100 bị từ chối")
    void outOfRangeCommissionIsRejected() throws Exception {
        Partner center = rootCenter("S7");
        Partner branch = branchOf(center, "Zone S7");
        User owner = ownerUserOf(center);

        MvcResult r = mockMvc.perform(patch("/api/partners/" + center.getId()
                        + "/sub-partners/" + branch.getId() + "/commission")
                        .contentType("application/json")
                        .content("{\"commissionPercent\":150}")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        assertEquals(400, r.getResponse().getStatus(), "150% không phải tỷ lệ hợp lệ. body=" + body(r));
    }

    @Test
    @DisplayName("P3: root không đặt được tỷ lệ cho chi nhánh của chuỗi khác")
    void rootCannotSetCommissionForAnotherChainBranch() throws Exception {
        Partner mine = rootCenter("S8");
        Partner other = rootCenter("S9");
        Partner otherBranch = branchOf(other, "Zone S9");
        User owner = ownerUserOf(mine);

        MvcResult r = mockMvc.perform(patch("/api/partners/" + mine.getId()
                        + "/sub-partners/" + otherBranch.getId() + "/commission")
                        .contentType("application/json")
                        .content("{\"commissionPercent\":10}")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        org.junit.jupiter.api.Assertions.assertNotEquals(204, r.getResponse().getStatus(),
                "Guard cha-con phải chặn set chéo chuỗi. body=" + body(r));
    }
}
