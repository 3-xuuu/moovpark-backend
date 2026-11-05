package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.services.crm.CrmAuditService;
import com.moovpark.moovparkbackend.services.crm.CrmContactService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Quyền của các thao tác CRM thêm ở phase 0 của v2 (mở lại cầu dao, hiện thông tin liên hệ, đồng ý, cấu hình, rate limit
 * form liên hệ), đi qua toàn bộ filter chain với JWT thật. Ma trận quyền gốc của CRM nằm ở {@link CrmAccessIT}.
 */
class CrmAccessV2IT extends RoleAuditTestSupport {

    private static final String RESUME = "/api/admin/crm/campaigns/health/resume";

    @Autowired CrmContactService contactService;
    @Autowired CrmAuditEventRepository auditRepository;

    private Integer newContact() {
        return contactService.create(new CreateContact("acc-" + uid() + "@example.com", "TT " + uid(), "Lan", "0901234567",
                "Hà Nội", "VN", "Khách đưa danh thiếp")).id();
    }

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

    @Test
    @DisplayName("Hiện thông tin liên hệ: mọi vai trò CRM được, kèm Cache-Control no-store và một dòng nhật ký; vai trò khác và người chưa đăng nhập bị chặn")
    void revealPermissionsAuditAndNoStore() throws Exception {
        Integer contactId = newContact();
        var sales = user("sales", UserRole.SYSTEM_SALES);
        String url = "/api/admin/crm/contacts/" + contactId + "/reveal";
        long before = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.CONTACT_REVEAL.equals(e.getAction()) && sales.getId().equals(e.getActorUserId())).count();

        var ok = mockMvc.perform(post(url).header("Authorization", bearer(sales))).andReturn();

        assertEquals(200, ok.getResponse().getStatus());
        assertTrue(ok.getResponse().getHeader("Cache-Control").contains("no-store"), ok.getResponse().getHeader("Cache-Control"));
        assertTrue(body(ok).contains("\"phoneE164\":\"84901234567\""), body(ok));
        long after = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.CONTACT_REVEAL.equals(e.getAction()) && sales.getId().equals(e.getActorUserId())).count();
        assertEquals(before + 1, after, "mỗi lần hiện ghi đúng một dòng nhật ký");

        assertEquals(200, mockMvc.perform(post(url).header("Authorization", bearer(user("mkt", UserRole.SYSTEM_MARKETING)))).andReturn().getResponse().getStatus());
        assertEquals(403, mockMvc.perform(post(url).header("Authorization", bearer(user("center", UserRole.CENTER)))).andReturn().getResponse().getStatus());
        assertTrue(Set.of(401, 403).contains(mockMvc.perform(post(url)).andReturn().getResponse().getStatus()), "chưa đăng nhập");
    }

    @Test
    @DisplayName("Ghi đồng ý GRANTED: marketing được, sales bị 403; vai trò ngoài CRM cũng bị chặn")
    void grantingConsentNeedsMarketingOrAdmin() throws Exception {
        Integer contactId = newContact();
        String url = "/api/admin/crm/contacts/" + contactId + "/consent";
        String json = "{\"status\":\"GRANTED\",\"basis\":\"Khách đồng ý qua điện thoại ngày 28/10\"}";

        assertEquals(403, mockMvc.perform(patch(url).header("Authorization", bearer(user("sales", UserRole.SYSTEM_SALES)))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn().getResponse().getStatus());
        assertEquals(403, mockMvc.perform(patch(url).header("Authorization", bearer(user("center", UserRole.CENTER)))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn().getResponse().getStatus());
        var ok = mockMvc.perform(patch(url).header("Authorization", bearer(user("mkt", UserRole.SYSTEM_MARKETING)))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
        assertEquals(200, ok.getResponse().getStatus());
        assertTrue(body(ok).contains("\"marketingConsent\":\"GRANTED\""), body(ok));

        // Sales vẫn ghi được việc khách rút lại đồng ý: đó là hướng an toàn.
        assertEquals(200, mockMvc.perform(patch(url).header("Authorization", bearer(user("sales", UserRole.SYSTEM_SALES)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"WITHDRAWN\"}")).andReturn().getResponse().getStatus());
    }

    @Test
    @DisplayName("Form liên hệ công khai: 5 lần mỗi 10 phút mỗi IP, lần thứ 6 bị 429; IP khác không bị ảnh hưởng")
    void contactFormIsRateLimitedPerIp() throws Exception {
        // IP riêng của test này: bộ giới hạn là bean dùng chung trong cả context, và các test form liên hệ khác (cùng
        // 127.0.0.1) cũng tiêu hao hạn mức, nên dùng IP mặc định sẽ làm kết quả phụ thuộc thứ tự chạy.
        String ip = "203.0.113." + (1 + (int) (Math.random() * 250));
        for (int i = 1; i <= 5; i++) {
            assertEquals(200, submitContact(i, ip), "lần " + i);
        }
        assertEquals(429, submitContact(6, ip));
        assertEquals(200, submitContact(7, "198.51.100." + (1 + (int) (Math.random() * 250))), "IP khác vẫn gửi được");
    }

    private int submitContact(int n, String clientIp) throws Exception {
        String json = "{\"fullName\":\"Chị Mai\",\"email\":\"lien-he-" + uid() + "@example.com\",\"country\":\"VN\","
                + "\"company\":\"TT Sao Mai\",\"inquiryType\":\"Hỏi giá\",\"message\":\"Lần " + n + "\"}";
        return mockMvc.perform(post("/api/contact").header("X-Forwarded-For", clientIp)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("GET /config: mọi nhân viên CRM đọc được; có giai đoạn kèm xác suất, múi giờ, hạn mức và cờ tính năng; người ngoài bị chặn")
    void configIsReadableByCrmStaffOnly() throws Exception {
        var ok = mockMvc.perform(get("/api/admin/crm/config").header("Authorization", bearer(user("sales", UserRole.SYSTEM_SALES)))).andReturn();

        assertEquals(200, ok.getResponse().getStatus());
        var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body(ok));
        assertEquals("Asia/Ho_Chi_Minh", json.path("zone").asText());
        assertEquals(6, json.path("stages").size());
        assertEquals(50, json.path("stages").get(2).path("probability").asInt(), "DEMO");
        assertEquals("DEMO", json.path("stages").get(2).path("stage").asText());
        assertTrue(json.path("stages").get(4).path("rottingDays").isNull(), "WON đã đóng nên không có số ngày nguội");
        assertEquals(10, json.path("undoSeconds").asInt());
        assertEquals(5000, json.path("limits").path("maxCampaignRecipients").asInt());
        assertTrue(json.path("features").path("reveal").asBoolean());
        assertTrue(json.path("features").path("sequences").asBoolean(), "sequence bật theo mặc định sản xuất (application.yml)");
        assertTrue(json.path("lostReasons").size() > 0 && json.path("callOutcomes").size() > 0);

        assertEquals(403, mockMvc.perform(get("/api/admin/crm/config").header("Authorization", bearer(user("center", UserRole.CENTER)))).andReturn().getResponse().getStatus());
        assertTrue(Set.of(401, 403).contains(mockMvc.perform(get("/api/admin/crm/config")).andReturn().getResponse().getStatus()));
    }

    @Test
    @DisplayName("GET /me: trả đúng quyền theo vai trò để web ẩn nút thay vì để người dùng nhận 403")
    void meReflectsRole() throws Exception {
        var admin = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body(mockMvc.perform(
                get("/api/admin/crm/me").header("Authorization", bearer(user("admin", UserRole.SYSTEM_ADMIN)))).andReturn()));
        var sales = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body(mockMvc.perform(
                get("/api/admin/crm/me").header("Authorization", bearer(user("sales", UserRole.SYSTEM_SALES)))).andReturn()));

        assertTrue(admin.path("canResume").asBoolean() && admin.path("canExport").asBoolean() && admin.path("canViewTeam").asBoolean());
        assertFalse(sales.path("canResume").asBoolean() || sales.path("canExport").asBoolean() || sales.path("canViewTeam").asBoolean());
        assertTrue(sales.path("canReveal").asBoolean() && sales.path("canOwn").asBoolean());
        assertFalse(sales.path("canGrantConsent").asBoolean());
        assertEquals("SYSTEM_SALES", sales.path("roles").get(0).asText());
    }

    @Test
    @DisplayName("GET /users: chỉ nhân viên CRM đang hoạt động, không lộ email; marketing xuất hiện nhưng canOwn = false")
    void usersListsActiveCrmStaffOnly() throws Exception {
        var sales = user("sales", UserRole.SYSTEM_SALES);
        var marketing = user("mkt", UserRole.SYSTEM_MARKETING);
        var outsider = user("outsider", UserRole.CENTER);
        var locked = userRepository.save(com.moovpark.moovparkbackend.models.User.builder()
                .username("locked-" + uid() + "@test.local").email("locked-" + uid() + "@test.local").password("{noop}x")
                .fullName("locked").isActive(false).roles(Set.of(UserRole.SYSTEM_SALES)).build());

        var result = mockMvc.perform(get("/api/admin/crm/users").header("Authorization", bearer(sales))).andReturn();

        assertEquals(200, result.getResponse().getStatus());
        var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body(result));
        java.util.Map<Integer, com.fasterxml.jackson.databind.JsonNode> byId = new java.util.HashMap<>();
        json.forEach(n -> byId.put(n.path("id").asInt(), n));
        assertTrue(byId.get(sales.getId()).path("canOwn").asBoolean());
        assertFalse(byId.get(marketing.getId()).path("canOwn").asBoolean());
        assertFalse(byId.containsKey(outsider.getId()));
        assertFalse(byId.containsKey(locked.getId()));
        assertFalse(body(result).contains("@test.local"), "danh bạ không trả email");
    }
}
