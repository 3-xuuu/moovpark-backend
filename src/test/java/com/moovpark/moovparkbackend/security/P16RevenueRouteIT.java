package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * P1-6 (ROLE-AUDIT PHẦN 4) — {@code GET /api/statistics/center/revenue} chuyển sang
 * {@code Endpoints.REVENUE_ROUTES} (CENTER/COMPLEX/PARTNER — chủ trường + chủ chi
 * nhánh, không nhân viên).
 *
 * <p>Trước sửa: path này chỉ khớp {@code CHAIN_MANAGEMENT_ROUTES} (comment gốc:
 * "read-only + service đã scope" — dùng cho cả {@code /center/dashboard}), cho
 * ACADEMIC/RECEPTION xem doanh thu y hệt chủ trường. {@code /center/dashboard} KHÔNG
 * đụng — vẫn ở {@code CHAIN_MANAGEMENT_ROUTES}, staff vẫn xem được (đúng phạm vi được
 * giao, chỉ đổi route doanh thu).</p>
 */
class P16RevenueRouteIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P1-6: RECEPTION không xem được GET /api/statistics/center/revenue — 403")
    void receptionCannotReadCenterRevenue() throws Exception {
        Partner center = rootCenter("A");
        User reception = staffOf(center, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(get("/api/statistics/center/revenue")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P1-6a] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "RECEPTION không được xem doanh thu trung tâm (P1-6) — chỉ CENTER/COMPLEX/PARTNER.");
    }

    @Test
    @DisplayName("P1-6: chủ trường (CENTER) vẫn xem được GET /api/statistics/center/revenue — không phải 403")
    void centerOwnerCanStillReadCenterRevenue() throws Exception {
        Partner center = rootCenter("B");
        User owner = ownerUserOf(center);

        MvcResult r = mockMvc.perform(get("/api/statistics/center/revenue")
                        .header("Authorization", bearer(owner)))
                .andReturn();

        System.out.println("[P1-6b] status=" + r.getResponse().getStatus());
        assertNotEquals(403, r.getResponse().getStatus(),
                "Chủ trường phải vẫn xem được doanh thu — P1-6 chỉ bỏ quyền của staff, không đụng chủ.");
    }

    @Test
    @DisplayName("P1-6: RECEPTION vẫn xem được GET /api/statistics/center/dashboard (KHÔNG thuộc phạm vi P1-6)")
    void receptionCanStillReadCenterDashboard() throws Exception {
        Partner center = rootCenter("C");
        User reception = staffOf(center, StaffRole.RECEPTION);

        MvcResult r = mockMvc.perform(get("/api/statistics/center/dashboard")
                        .header("Authorization", bearer(reception)))
                .andReturn();

        System.out.println("[P1-6c] status=" + r.getResponse().getStatus());
        assertNotEquals(403, r.getResponse().getStatus(),
                "/center/dashboard không thuộc phạm vi P1-6 — RECEPTION vẫn phải xem được như trước.");
    }
}
