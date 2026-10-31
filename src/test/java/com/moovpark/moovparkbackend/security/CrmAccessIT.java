package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Quyền của các thao tác nhạy cảm của CRM, đi qua toàn bộ filter chain với JWT thật. */
class CrmAccessIT extends RoleAuditTestSupport {

    private static final String RESUME = "/api/admin/crm/campaigns/health/resume";

    private int resume(String bearer, String json) throws Exception {
        var request = post(RESUME).contentType(MediaType.APPLICATION_JSON).content(json);
        if (bearer != null) request.header("Authorization", bearer);
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Mở lại gửi chiến dịch: chỉ SYSTEM_ADMIN; marketing, sales và người chưa đăng nhập bị chặn")
    void resumeIsAdminOnly() throws Exception {
        String json = "{\"reason\":\"Đã lọc danh sách địa chỉ xấu\"}";

        assertEquals(403, resume(bearer(user("mkt", UserRole.SYSTEM_MARKETING)), json));
        assertEquals(403, resume(bearer(user("sales", UserRole.SYSTEM_SALES)), json));
        assertTrue(Set.of(401, 403).contains(resume(null, json)), "chưa đăng nhập");
    }

    @Test
    @DisplayName("Admin mở lại: thiếu hoặc quá ngắn lý do là 400; không bị dừng thì 400 CRM_NOT_PAUSED")
    void adminMustGiveReasonAndOnlyWhenPaused() throws Exception {
        String admin = bearer(user("admin", UserRole.SYSTEM_ADMIN));

        assertEquals(400, resume(admin, "{}"));
        assertEquals(400, resume(admin, "{\"reason\":\"ngắn\"}"));

        var result = mockMvc.perform(post(RESUME).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Đã lọc danh sách địa chỉ xấu\"}")).andReturn();
        assertEquals(400, result.getResponse().getStatus());
        assertTrue(body(result).contains("CRM_NOT_PAUSED"), body(result));
    }
}
