package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.crm.CrmMetaLeadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Quyền của API vận hành Meta Lead Ads: chỉ admin xem trạng thái và subscribe; marketing/sales/ngoài CRM bị chặn.
 * Token/page id đầy đủ không được lọt ra response hay nhật ký.
 */
@TestPropertySource(properties = {
        "app.crm.meta.enabled=true",
        "app.crm.meta.page-id=" + CrmAccessMetaIT.PAGE_ID,
        "app.crm.meta.page-token=" + CrmAccessMetaIT.PAGE_TOKEN
})
class CrmAccessMetaIT extends RoleAuditTestSupport {

    static final String PAGE_ID = "900000000000123";
    static final String PAGE_TOKEN = "EAA-secret-page-token";

    private static final String BASE = "/api/admin/crm/meta";

    @MockBean MetaGraphClient meta;
    @Autowired JdbcTemplate jdbc;
    @Autowired CrmMetaLeadService metaLeadService;

    @BeforeEach
    void configured() {
        when(meta.isConfigured()).thenReturn(true);
    }

    private int status(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, User as) throws Exception {
        if (as != null) request.header("Authorization", bearer(as));
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Status: admin 200, marketing/sales/ngoài CRM 403, chưa đăng nhập bị chặn; page id che, không lộ token")
    void statusIsAdminOnlyAndMasked() throws Exception {
        User admin = user("meta-admin", UserRole.SYSTEM_ADMIN);
        User marketing = user("meta-mkt", UserRole.SYSTEM_MARKETING);
        User sales = user("meta-sales", UserRole.SYSTEM_SALES);

        assertEquals(200, status(get(BASE + "/status"), admin));
        assertEquals(403, status(get(BASE + "/status"), marketing));
        assertEquals(403, status(get(BASE + "/status"), sales));
        assertEquals(403, status(get(BASE + "/status"), user("meta-teacher", UserRole.TEACHER)));
        assertTrue(java.util.Set.of(401, 403).contains(status(get(BASE + "/status"), null)));

        String body = mockMvc.perform(get(BASE + "/status").header("Authorization", bearer(admin)))
                .andReturn().getResponse().getContentAsString();
        assertTrue(body.contains("\"configured\":true"), body);
        assertTrue(body.contains("\"enabled\":true"), body);
        assertFalse(body.contains(PAGE_ID), body);
        assertFalse(body.contains(PAGE_TOKEN), body);
        assertTrue(body.contains("9000****0123") || body.contains("****"), body);
    }

    @Test
    @DisplayName("Subscribe: admin 200 + gọi Graph + audit không chứa token; marketing 403, không gọi Graph")
    void subscribeIsAdminOnlyAndAudited() throws Exception {
        User admin = user("meta-admin2", UserRole.SYSTEM_ADMIN);
        User marketing = user("meta-mkt2", UserRole.SYSTEM_MARKETING);

        assertEquals(200, status(post(BASE + "/subscribe"), admin));
        verify(meta).subscribePage(PAGE_ID, PAGE_TOKEN, "leadgen");

        Long audits = jdbc.queryForObject(
                "SELECT count(*) FROM crm_audit_events WHERE action = ? AND actor_user_id = ?",
                Long.class, "META_PAGE_SUBSCRIBED", admin.getId());
        assertEquals(1L, audits);
        String detail = jdbc.queryForObject(
                "SELECT detail FROM crm_audit_events WHERE action = ? AND actor_user_id = ? ORDER BY id DESC LIMIT 1",
                String.class, "META_PAGE_SUBSCRIBED", admin.getId());
        assertFalse(detail.contains(PAGE_TOKEN), detail);
        assertFalse(detail.contains(PAGE_ID), detail);

        clearInvocations(meta);
        assertEquals(403, status(post(BASE + "/subscribe"), marketing));
        verify(meta, never()).subscribePage(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Subscribe Graph lỗi: 400 thông báo an toàn, không lộ token thô hay URL-encoded")
    void subscribeFailureDoesNotLeakToken() throws Exception {
        User admin = user("meta-admin-err", UserRole.SYSTEM_ADMIN);
        String encoded = URLEncoder.encode(PAGE_TOKEN, StandardCharsets.UTF_8);
        doThrow(new IllegalStateException(
                "POST https://graph.facebook.com/v21.0/" + PAGE_ID + "/subscribed_apps?access_token=" + PAGE_TOKEN
                        + "&copy=" + encoded))
                .when(meta).subscribePage(anyString(), anyString(), anyString());

        var response = mockMvc.perform(post(BASE + "/subscribe").header("Authorization", bearer(admin)))
                .andReturn().getResponse();
        String body = response.getContentAsString();

        assertEquals(400, response.getStatus());
        assertFalse(body.contains(PAGE_TOKEN), body);
        assertFalse(body.contains(encoded), body);
        assertFalse(body.contains(PAGE_ID), body);
        String lastError = metaLeadService.status().lastError();
        assertFalse(lastError.contains(PAGE_TOKEN), lastError);
        assertFalse(lastError.contains(encoded), lastError);
        assertFalse(lastError.contains(PAGE_ID), lastError);
    }

    @Test
    @DisplayName("Feature metaLeads bật theo app.crm.meta.enabled")
    void featureFlagIsExposed() throws Exception {
        User admin = user("meta-admin3", UserRole.SYSTEM_ADMIN);

        String body = mockMvc.perform(get("/api/admin/crm/config").header("Authorization", bearer(admin)))
                .andReturn().getResponse().getContentAsString();

        assertTrue(body.contains("\"metaLeads\":true"), body);
    }
}
