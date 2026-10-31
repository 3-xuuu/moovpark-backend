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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Quyền của các thao tác nhạy cảm của CRM, đi qua toàn bộ filter chain với JWT thật. */
class CrmAccessIT extends RoleAuditTestSupport {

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
    @DisplayName("Form liên hệ công khai: 5 lần mỗi 10 phút mỗi IP, lần thứ 6 bị 429")
    void contactFormIsRateLimitedPerIp() throws Exception {
        for (int i = 1; i <= 5; i++) {
            assertEquals(200, submitContact(i), "lần " + i);
        }
        assertEquals(429, submitContact(6));
    }

    private int submitContact(int n) throws Exception {
        String json = "{\"fullName\":\"Chị Mai\",\"email\":\"lien-he-" + uid() + "@example.com\",\"country\":\"VN\","
                + "\"company\":\"TT Sao Mai\",\"inquiryType\":\"Hỏi giá\",\"message\":\"Lần " + n + "\"}";
        return mockMvc.perform(post("/api/contact").contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getStatus();
    }
}
