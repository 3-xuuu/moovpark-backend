package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Đợt F2 (23/09/2026) — {@code /api/partner/custom-domain/**} và
 * {@code /api/partner/tenant-map/**} trước đây nằm trong {@code STAFF_ONLY_ROUTES}
 * (mọi role staff: CENTER/COMPLEX/PARTNER/RECEPTION/SALES/ACADEMIC/ACCOUNTANT/HR).
 * Đây là cấu hình hạ tầng/thương hiệu CẢ CHUỖI (domain riêng, bản đồ 2D), không
 * phải việc vận hành hàng ngày — tách sang {@link Endpoints#TENANT_INFRA_ROUTES},
 * hẹp còn CENTER/COMPLEX. PARTNER (chi nhánh) cũng bị loại — service layer
 * ({@code CustomDomainServiceImpl.ALLOWED_TYPES}) vốn đã chỉ cho phép
 * {@code PartnerType.CENTER}/{@code COMPLEX} gán domain, role-layer giờ khớp
 * đúng ý đó thay vì để lọt xuống service mới báo lỗi.
 */
class TenantInfraOwnerOnlyIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("CENTER (owner) xem custom-domain -> vẫn được (không đổi hành vi)")
    void owner_getCustomDomain_stillAllowed() throws Exception {
        Partner root = rootCenter("F2A");
        MvcResult r = mockMvc.perform(get("/api/partner/custom-domain")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("CENTER (owner) xem tenant-map -> vẫn được (không đổi hành vi)")
    void owner_getTenantMap_stillAllowed() throws Exception {
        Partner root = rootCenter("F2B");
        MvcResult r = mockMvc.perform(get("/api/partner/tenant-map")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("RECEPTION xem custom-domain -> 403 (trước đây thuộc STAFF_ONLY_ROUTES, xem được)")
    void reception_getCustomDomain_forbidden() throws Exception {
        Partner root = rootCenter("F2C");
        User reception = staffOf(root, StaffRole.RECEPTION);
        MvcResult r = mockMvc.perform(get("/api/partner/custom-domain")
                        .header("Authorization", bearer(reception)))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("ACCOUNTANT xem tenant-map -> 403 (trước đây thuộc STAFF_ONLY_ROUTES, xem được)")
    void accountant_getTenantMap_forbidden() throws Exception {
        Partner root = rootCenter("F2D");
        User accountant = staffOf(root, StaffRole.ACCOUNTANT);
        MvcResult r = mockMvc.perform(get("/api/partner/tenant-map")
                        .header("Authorization", bearer(accountant)))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("PARTNER (chủ chi nhánh) xem custom-domain -> 403 (chưa có cơ chế uỷ quyền cho việc này)")
    void branchOwner_getCustomDomain_forbidden() throws Exception {
        Partner root = rootCenter("F2E");
        Partner branch = branchOf(root, "F2E-branch");
        MvcResult r = mockMvc.perform(get("/api/partner/custom-domain")
                        .header("Authorization", bearer(ownerUserOf(branch))))
                .andReturn();
        assertEquals(403, r.getResponse().getStatus());
    }
}
