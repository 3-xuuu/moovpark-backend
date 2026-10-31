package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Vùng nhân sự (staff_territories) cho marketing, kiểm mã nước và tài khoản khoá, đi qua toàn bộ filter chain với JWT
 * thật. Phase Q.1 của docs/CRM_EMAIL_PLAN.md.
 */
class AdminStaffTerritoryIT extends RoleAuditTestSupport {

    private static final String URL = "/api/admin/staff-territories";

    @Autowired StaffTerritoryRepository territoryRepository;

    private int add(String bearer, long userId, String country, String role) throws Exception {
        var request = post(URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"userId\":" + userId + ",\"country\":\"" + country + "\",\"role\":\"" + role + "\"}");
        if (bearer != null) request.header("Authorization", bearer);
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Admin thêm được vùng cho marketing; thêm lại cùng vùng không tạo dòng thứ hai")
    void adminCanAssignMarketingTerritory() throws Exception {
        String admin = bearer(user("admin", UserRole.SYSTEM_ADMIN));
        User mkt = user("mkt", UserRole.SYSTEM_MARKETING);

        assertEquals(201, add(admin, mkt.getId(), "sg", "SYSTEM_MARKETING"));
        assertTrue(territoryRepository.existsByUserIdAndCountryAndRole(mkt.getId().longValue(), "SG", "SYSTEM_MARKETING"),
                "mã nước được lưu viết hoa");

        assertEquals(200, add(admin, mkt.getId(), "SG", "SYSTEM_MARKETING"));
    }

    @Test
    @DisplayName("Mã nước không phải ISO-2 (VNM, XX) bị từ chối 400 và không lưu gì")
    void countryMustBeIsoAlpha2() throws Exception {
        String admin = bearer(user("admin", UserRole.SYSTEM_ADMIN));
        User sales = user("sales", UserRole.SYSTEM_SALES);

        assertEquals(400, add(admin, sales.getId(), "VNM", "SYSTEM_SALES"));
        assertEquals(400, add(admin, sales.getId(), "XX", "SYSTEM_SALES"));
        assertEquals(false, territoryRepository.existsByUserIdAndCountryAndRole(sales.getId().longValue(), "VNM", "SYSTEM_SALES"));
    }

    @Test
    @DisplayName("Tài khoản bị khoá và tài khoản thiếu vai trò bị từ chối 400")
    void lockedOrWrongRoleAccountIsRejected() throws Exception {
        String admin = bearer(user("admin", UserRole.SYSTEM_ADMIN));
        User locked = user("mkt-locked", UserRole.SYSTEM_MARKETING);
        locked.setIsActive(false);
        userRepository.save(locked);
        User salesOnly = user("sales", UserRole.SYSTEM_SALES);

        assertEquals(400, add(admin, locked.getId(), "VN", "SYSTEM_MARKETING"));
        assertEquals(400, add(admin, salesOnly.getId(), "VN", "SYSTEM_MARKETING"));
    }

    @Test
    @DisplayName("Chỉ SYSTEM_ADMIN được gán vùng; marketing tự gán cho mình bị 403")
    void onlyAdminMayAssign() throws Exception {
        User mkt = user("mkt", UserRole.SYSTEM_MARKETING);

        assertEquals(403, add(bearer(mkt), mkt.getId(), "VN", "SYSTEM_MARKETING"));
    }

    @Test
    @DisplayName("Giám đốc nước: bật/tắt cờ qua PATCH .../manager (đi qua filter chain); kế toán không được làm giám đốc; người không phải admin bị chặn")
    void adminCanToggleCountryManager() throws Exception {
        String admin = bearer(user("admin", UserRole.SYSTEM_ADMIN));
        User sales = user("sales", UserRole.SYSTEM_SALES);
        User accountant = user("acc", UserRole.SYSTEM_ACCOUNTANT);
        assertEquals(201, add(admin, sales.getId(), "VN", "SYSTEM_SALES"));
        assertEquals(201, add(admin, accountant.getId(), "VN", "SYSTEM_ACCOUNTANT"));
        String url = URL + "/" + sales.getId() + "/VN/SYSTEM_SALES/manager";
        String body = "{\"manager\":true}";

        assertEquals(200, mockMvc.perform(patch(url).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getStatus());
        assertTrue(territoryRepository.findById(new com.moovpark.moovparkbackend.models.StaffTerritory.Key(
                sales.getId().longValue(), "VN", "SYSTEM_SALES")).orElseThrow().isManager());
        assertEquals(200, mockMvc.perform(patch(url).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"manager\":false}")).andReturn().getResponse().getStatus());
        assertTrue(!territoryRepository.findById(new com.moovpark.moovparkbackend.models.StaffTerritory.Key(
                sales.getId().longValue(), "VN", "SYSTEM_SALES")).orElseThrow().isManager());

        assertEquals(400, mockMvc.perform(patch(URL + "/" + accountant.getId() + "/VN/SYSTEM_ACCOUNTANT/manager")
                .header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus());
        assertEquals(403, mockMvc.perform(patch(url).header("Authorization", bearer(sales)).contentType(MediaType.APPLICATION_JSON)
                .content(body)).andReturn().getResponse().getStatus());
    }
}
