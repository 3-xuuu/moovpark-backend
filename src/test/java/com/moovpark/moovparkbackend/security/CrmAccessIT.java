package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import com.moovpark.moovparkbackend.services.crm.CrmContactService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import java.util.Set;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ma trận quyền của /api/admin/crm/** đi qua filter chain thật + JWT thật.
 *
 * <p>Ba điều cần giữ: (1) chỉ 3 role hệ thống Moov vào được, kể cả role SALES/CENTER của tenant —
 * khách CRM chính là các trung tâm, không để trung tâm tự đọc; (2) MKT không đổi giai đoạn bán, sales không soạn
 * template hay chạy đồng bộ; (3) webhook Resend không ký thì bị từ chối dù không cần đăng nhập.</p>
 */
// Mặc định sản xuất của sequence đã BẬT (application.yml); test này kiểm đường "cờ tắt" nên ghim tắt tại đây.
// WHY ghim thay vì bỏ test: ma trận quyền ở trạng thái tắt (400 CRM_SEQUENCE_DISABLED thay vì 403) vẫn phải đúng khi vận hành tắt cờ.
@org.springframework.test.context.TestPropertySource(properties = {
        "app.crm.sequence.enabled=false", "app.crm.sequence.auto-email-enabled=false"})
class CrmAccessIT extends RoleAuditTestSupport {

    @Autowired CrmContactService crmContactService;
    @Autowired com.moovpark.moovparkbackend.services.crm.UnsubscribeTokenService unsubscribeTokens;
    @Autowired CrmContactRepository crmContactRepository;
    @Autowired CrmTemplateRepository crmTemplateRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.CrmMessageRepository crmMessageRepository;

    private User admin() { return user("crm-admin", UserRole.SYSTEM_ADMIN); }
    private User sysSales() { return user("crm-sales", UserRole.SYSTEM_SALES); }
    private User sysMarketing() { return user("crm-mkt", UserRole.SYSTEM_MARKETING); }

    private CrmContact contact() {
        return crmContactService.upsert(new CrmContactService.UpsertCommand("acc-" + uid() + "@example.com",
                "Trung tâm", "Lan", null, null, null, CrmSource.MANUAL, null, null, "test")).contact();
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String body) {
        return b.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    @DisplayName("Danh sách khách: 3 role hệ thống Moov vào được")
    void internalRolesCanList() throws Exception {
        for (User u : new User[]{admin(), sysSales(), sysMarketing()}) {
            mockMvc.perform(get("/api/admin/crm/contacts").header("Authorization", bearer(u)))
                    .andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Danh sách khách: kế toán hệ thống, nhân viên và chủ trung tâm, giáo viên, phụ huynh đều bị 403; không token thì 401")
    void everyoneElseIsRejected() throws Exception {
        Partner center = rootCenter("CrmDeny");
        User[] outsiders = {
                user("crm-acct", UserRole.SYSTEM_ACCOUNTANT),
                ownerUserOf(center),
                staffOf(center, StaffRole.SALES),
                staffOf(center, StaffRole.RECEPTION),
                teacherOf(center),
                parentOf(center)
        };
        for (User u : outsiders) {
            mockMvc.perform(get("/api/admin/crm/contacts").header("Authorization", bearer(u)))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/admin/crm/contacts")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Đổi giai đoạn bán: sales và admin được, marketing bị 403")
    void onlySalesChangeStage() throws Exception {
        CrmContact c = contact();
        String path = "/api/admin/crm/contacts/" + c.getId() + "/stage";
        String body = "{\"stage\":\"DEMO\"}";

        mockMvc.perform(json(patch(path), body).header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(patch(path), body).header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        mockMvc.perform(json(patch(path), body).header("Authorization", bearer(admin())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Quy tắc vùng: giám đốc marketing mở được màn (không bị 403); quyền sửa theo nước do service quyết định")
    void marketingDirectorCanOpenTerritoryScreen() throws Exception {
        // WHY: menu hiện "Territory rules" cho giám đốc marketing nhưng endpoint từng chỉ cho admin/sales nên màn báo
        // "Could not load territory rules". Cổng vai trò ở đây chỉ cần là "nhân viên CRM"; ai được sửa nước nào do
        // CrmTerritoryRuleService kiểm theo danh sách nước người đó làm giám đốc.
        for (User u : new User[]{admin(), sysSales(), sysMarketing()}) {
            mockMvc.perform(get("/api/admin/crm/territory-rules").header("Authorization", bearer(u)))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/admin/crm/territory-rules/overview").header("Authorization", bearer(u)))
                    .andExpect(status().isOk());
        }
        // Nút Re-route: marketing qua được cổng vai trò, nhưng không phải giám đốc nên service trả 403 (không phải 500).
        mockMvc.perform(post("/api/admin/crm/contacts/route").header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/territory-rules")
                        .header("Authorization", bearer(user("crm-acct-terr", UserRole.SYSTEM_ACCOUNTANT))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Template và đồng bộ khách: marketing và admin được, sales bị 403")
    void onlyMarketingManagesTemplatesAndSync() throws Exception {
        String template = "{\"name\":\"Chào\",\"kind\":\"ONE_TO_ONE\",\"subject\":\"Chào {{center_name}}\",\"bodyMarkdown\":\"Xin chào\"}";

        mockMvc.perform(json(post("/api/admin/crm/templates"), template).header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(post("/api/admin/crm/templates"), template).header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/admin/crm/sync").header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/crm/sync").header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Mọi role CRM đọc được template và gửi thư 1-1")
    void everyCrmRoleCanReadTemplatesAndSend() throws Exception {
        CrmContact c = contact();
        String send = "{\"subject\":\"Chào\",\"bodyMarkdown\":\"Nội dung\"}";

        mockMvc.perform(get("/api/admin/crm/templates").header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        for (User u : new User[]{sysSales(), sysMarketing(), admin()}) {
            mockMvc.perform(json(post("/api/admin/crm/contacts/" + c.getId() + "/messages"), send)
                            .header("Authorization", bearer(u)))
                    .andExpect(status().isAccepted());
        }
    }

    @Test
    @DisplayName("Template v2: sales đọc variables/stats/layout thường, chỉ marketing được nhân bản")
    void templateV2RoutesFollowMarketingRule() throws Exception {
        CrmTemplate template = crmTemplateRepository.save(CrmTemplate.builder()
                .name("Access " + uid()).kind(CrmTemplateKind.CAMPAIGN).subject("s").bodyMarkdown("b")
                .layout(CrmTemplateLayout.NEWSLETTER).locale("vi").createdByUserId(1).build());

        mockMvc.perform(get("/api/admin/crm/templates/variables").header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/crm/templates/" + template.getId() + "/stats")
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/crm/templates?layout=newsletter&page=0")
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/crm/templates?kind=newsletter")
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/crm/templates/" + template.getId())
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/crm/templates/999999/test")
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/crm/templates/999999/test")
                        .header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/admin/crm/templates/999999/test")
                        .header("Authorization", bearer(admin())))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/admin/crm/templates/" + template.getId() + "/duplicate")
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/crm/templates/" + template.getId() + "/duplicate")
                        .header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/admin/crm/templates/variables"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Campaign v2: sales bị 403 ở mọi route MKT; marketing/admin qua cổng quyền (404/201)")
    void campaignV2RoutesFollowMarketingRule() throws Exception {
        CrmTemplate template = crmTemplateRepository.save(CrmTemplate.builder()
                .name("Campaign access " + uid()).kind(CrmTemplateKind.CAMPAIGN).subject("s").bodyMarkdown("b")
                .layout(CrmTemplateLayout.NEWSLETTER).locale("vi").createdByUserId(1).build());
        String draftBase = "{\"name\":\"Access\",\"templateId\":" + template.getId()
                + ",\"filter\":{},\"country\":\"VN\",\"expectedCount\":0,\"clientRequestId\":\"";
        String draftMarketing = draftBase + "access-mkt-" + uid() + "\"}";
        String draftAdmin = draftBase + "access-admin-" + uid() + "\"}";
        int missing = 999_999;

        String[] paths = {
                "/api/admin/crm/campaigns/" + missing + "/audience-preview",
                "/api/admin/crm/campaigns/" + missing + "/email-preview"
        };
        for (String path : paths) {
            mockMvc.perform(postOrGet(path).header("Authorization", bearer(sysSales())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(postOrGet(path).header("Authorization", bearer(sysMarketing())))
                    .andExpect(status().isNotFound());
            mockMvc.perform(postOrGet(path).header("Authorization", bearer(admin())))
                    .andExpect(status().isNotFound());
        }

        for (String path : new String[]{"/test", "/send"}) {
            String url = "/api/admin/crm/campaigns/" + missing + path;
            mockMvc.perform(post(url).header("Authorization", bearer(sysSales())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post(url).header("Authorization", bearer(sysMarketing())))
                    .andExpect(status().isNotFound());
            mockMvc.perform(post(url).header("Authorization", bearer(admin())))
                    .andExpect(status().isNotFound());
        }

        String scheduleBody = "{\"scheduledAt\":\"2030-01-01T09:00:00\",\"expectedCount\":0}";
        mockMvc.perform(json(post("/api/admin/crm/campaigns/" + missing + "/schedule"), scheduleBody)
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(post("/api/admin/crm/campaigns/" + missing + "/schedule"), scheduleBody)
                        .header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isNotFound());
        mockMvc.perform(json(post("/api/admin/crm/campaigns/" + missing + "/schedule"), scheduleBody)
                        .header("Authorization", bearer(admin())))
                .andExpect(status().isNotFound());

        mockMvc.perform(json(post("/api/admin/crm/campaigns/drafts"), draftMarketing)
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(post("/api/admin/crm/campaigns/drafts"), draftMarketing)
                        .header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isCreated());
        mockMvc.perform(json(post("/api/admin/crm/campaigns/drafts"), draftAdmin)
                        .header("Authorization", bearer(admin())))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Sequence 7a: 3 role CRM vào route; marketing không enroll; cờ tắt trả 400 CRM_SEQUENCE_DISABLED")
    void sequenceRoutesFollowRoleAndFlag() throws Exception {
        String create = "{\"name\":\"Access\",\"steps\":[{\"title\":\"Gọi\",\"channel\":\"CALL\",\"delayWorkingDays\":0}]}";

        // Cờ sequence TẮT (ghim ở đầu lớp): cả 3 role CRM đều tới service và nhận đúng mã lỗi, không phải 403.
        for (User u : new User[]{admin(), sysSales(), sysMarketing()}) {
            mockMvc.perform(get("/api/admin/crm/sequences").header("Authorization", bearer(u)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
            mockMvc.perform(json(post("/api/admin/crm/sequences"), create).header("Authorization", bearer(u)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
        }

        // Enroll chỉ sales/admin: marketing bị chặn ở cổng quyền trước khi service kiểm cờ.
        String enroll = "{\"contactIds\":[1]}";
        mockMvc.perform(json(post("/api/admin/crm/sequences/1/enroll"), enroll)
                        .header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(post("/api/admin/crm/sequences/1/enroll"), enroll)
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));

        // Mọi route còn lại đi qua requireEnabled trước khi đọc id: cờ tắt thì 400, không phải 404.
        String update = "{\"expectedVersion\":1,\"name\":\"Access\"}";
        mockMvc.perform(get("/api/admin/crm/sequences/1").header("Authorization", bearer(sysSales())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
        mockMvc.perform(json(put("/api/admin/crm/sequences/1"), update)
                        .header("Authorization", bearer(sysSales())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
        for (String path : new String[]{"/api/admin/crm/sequences/1/archive", "/api/admin/crm/sequences/1/duplicate"}) {
            mockMvc.perform(post(path).header("Authorization", bearer(sysSales())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
        }
        mockMvc.perform(get("/api/admin/crm/sequences/1/enrollments").header("Authorization", bearer(sysSales())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
        mockMvc.perform(get("/api/admin/crm/sequences/1/stats").header("Authorization", bearer(sysSales())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
        for (String action : new String[]{"pause", "resume", "stop"}) {
            mockMvc.perform(post("/api/admin/crm/sequences/enrollments/1/" + action)
                            .header("Authorization", bearer(sysMarketing())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/admin/crm/sequences/enrollments/1/" + action)
                            .header("Authorization", bearer(sysSales())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("CRM_SEQUENCE_DISABLED"));
        }

        User outsider = user("seq-outsider", UserRole.SYSTEM_ACCOUNTANT);
        mockMvc.perform(get("/api/admin/crm/sequences").header("Authorization", bearer(outsider)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/sequences")).andExpect(status().isUnauthorized());
    }

    private MockHttpServletRequestBuilder postOrGet(String path) {
        return path.contains("email-preview") ? get(path) : post(path);
    }

    @Test
    @DisplayName("Webhook Resend: không chữ ký hoặc chữ ký sai bị 403 dù không cần đăng nhập")
    void webhookRequiresSignature() throws Exception {
        String body = "{\"type\":\"email.delivered\",\"data\":{\"email_id\":\"x\"}}";

        mockMvc.perform(json(post("/api/public/webhooks/resend"), body))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(post("/api/public/webhooks/resend"), body)
                        .header("svix-id", "msg_1")
                        .header("svix-timestamp", String.valueOf(System.currentTimeMillis() / 1000))
                        .header("svix-signature", "v1,AAAA"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Tài khoản marketing: chỉ SYSTEM_ADMIN tạo và liệt kê được; tài khoản tạo ra mang đúng role SYSTEM_MARKETING")
    void onlyAdminManagesMarketingAccounts() throws Exception {
        String email = "mkt-" + uid() + "@test.local";
        String body = "{\"fullName\":\"Mai MKT\",\"email\":\"" + email + "\"}";

        for (User u : new User[]{sysSales(), sysMarketing()}) {
            mockMvc.perform(json(post("/api/admin/crm/marketing-staff"), body).header("Authorization", bearer(u)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/crm/marketing-staff").header("Authorization", bearer(u)))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(json(post("/api/admin/crm/marketing-staff"), body).header("Authorization", bearer(admin())))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/api/admin/crm/marketing-staff").header("Authorization", bearer(admin())))
                .andExpect(status().isOk());

        User created = userRepository.findByEmail(email).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(Set.of(UserRole.SYSTEM_MARKETING), created.getRoles());
    }

    @Test
    @DisplayName("Form liên hệ website: khách vào CRM kèm câu hỏi, gắn tag chưa đồng ý nhận bản tin; gửi lại không tạo trùng")
    void contactFormFeedsCrm() throws Exception {
        String email = "form-" + uid() + "@example.com";
        String body = "{\"fullName\":\"Chị Hoa\",\"email\":\"" + email + "\",\"country\":\"VN\","
                + "\"company\":\"Trung tâm Hoa Sen\",\"inquiryType\":\"Demo\",\"message\":\"Cho em xin báo giá\"}";

        mockMvc.perform(json(post("/api/contact"), body)).andExpect(status().isOk());
        mockMvc.perform(json(post("/api/contact"), body)).andExpect(status().isOk());

        CrmContact c = crmContactRepository.findByEmail(email).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(CrmSource.WEB_CONTACT, c.getSource());
        org.junit.jupiter.api.Assertions.assertEquals("Trung tâm Hoa Sen", c.getCenterName());
        org.junit.jupiter.api.Assertions.assertTrue(
                crmContactService.detail(c.getId()).tags().contains("no-newsletter-consent"));
        long inbound = crmMessageRepository.findByContactIdOrderByCreatedAtDesc(c.getId()).size();
        org.junit.jupiter.api.Assertions.assertEquals(2, inbound, "mỗi lần gửi form là một thư đến trong hồ sơ");
    }

    @Test
    @DisplayName("Form liên hệ vẫn trả 200 dù email không hợp lệ cho CRM (CRM lỗi không làm hỏng form)")
    void contactFormSurvivesCrmFailure() throws Exception {
        String body = "{\"fullName\":\"A\",\"email\":\"khong-hop-le\",\"country\":\"VN\","
                + "\"inquiryType\":\"Demo\",\"message\":\"hi\"}";

        mockMvc.perform(json(post("/api/contact"), body)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Huỷ đăng ký công khai: GET chỉ hiện trang xác nhận, POST mới huỷ, token sai bị 400")
    void unsubscribeIsPublicAndNeedsPost() throws Exception {
        CrmContact c = contact();
        String token = unsubscribeTokens.sign(c.getId());

        mockMvc.perform(get("/api/public/crm/unsubscribe").param("t", token))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.containsString("<form method=\"post\"")));
        org.junit.jupiter.api.Assertions.assertNull(
                crmContactRepository.findById(c.getId()).orElseThrow().getUnsubscribedAt(), "GET không được huỷ (máy quét link tự mở)");

        mockMvc.perform(post("/api/public/crm/unsubscribe").param("t", token)).andExpect(status().isOk());
        mockMvc.perform(post("/api/public/crm/unsubscribe").param("t", token)).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertNotNull(crmContactRepository.findById(c.getId()).orElseThrow().getUnsubscribedAt());

        mockMvc.perform(post("/api/public/crm/unsubscribe").param("t", "gia.mao")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/public/crm/unsubscribe").param("t", "gia.mao")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Chiến dịch: marketing và admin tạo được, sales bị 403; sales vẫn xem được danh sách")
    void campaignPermissions() throws Exception {
        String preview = "{\"templateId\":1,\"filter\":{}}";

        mockMvc.perform(json(post("/api/admin/crm/campaigns/preview"), preview).header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/crm/campaigns/1/cancel").header("Authorization", bearer(sysSales())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/campaigns").header("Authorization", bearer(sysSales())))
                .andExpect(status().isOk());
        // Marketing qua được cổng quyền; template 1 không tồn tại nên nhận 404 — khác hẳn 403.
        mockMvc.perform(json(post("/api/admin/crm/campaigns/preview"), preview).header("Authorization", bearer(sysMarketing())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Xem nguyên văn thư: 3 role CRM xem được kèm CSP chặt; người ngoài bị 403; không token bị 401")
    void messageHtmlHasStrictCspAndIsRoleGated() throws Exception {
        CrmContact c = contact();
        var message = crmMessageRepository.save(com.moovpark.moovparkbackend.models.CrmMessage.builder()
                .contactId(c.getId()).direction(com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.IN)
                .status(com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.RECEIVED)
                .fromAddress("inbound").subject("Re").html("<p>nội dung</p>").build());
        String path = "/api/admin/crm/messages/" + message.getId() + "/html";

        for (User u : new User[]{admin(), sysSales(), sysMarketing()}) {
            mockMvc.perform(get(path).header("Authorization", bearer(u)))
                    .andExpect(status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                            .string("Content-Security-Policy", org.hamcrest.Matchers.containsString("default-src 'none'")))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                            .string("Content-Security-Policy", org.hamcrest.Matchers.containsString("sandbox")));
        }
        mockMvc.perform(get(path).header("Authorization", bearer(user("crm-acct", UserRole.SYSTEM_ACCOUNTANT))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Tag hàng loạt: 3 role CRM được, người ngoài 403, không token 401; thiếu khách, quá 100 khách hoặc không có tag nào thì 4xx")
    void bulkTagsRolesAndValidation() throws Exception {
        CrmContact c = contact();
        String path = "/api/admin/crm/contacts/bulk-tags";
        String ok = "{\"contactIds\":[" + c.getId() + "],\"add\":[\"khach moi\"]}";

        for (User u : new User[]{admin(), sysSales(), sysMarketing()}) {
            mockMvc.perform(json(post(path), ok).header("Authorization", bearer(u)))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(json(post(path), ok).header("Authorization", bearer(user("crm-acct", UserRole.SYSTEM_ACCOUNTANT))))
                .andExpect(status().isForbidden());
        mockMvc.perform(json(post(path), ok)).andExpect(status().isUnauthorized());

        String manyIds = java.util.stream.IntStream.rangeClosed(1, 101).mapToObj(String::valueOf)
                .collect(java.util.stream.Collectors.joining(","));
        for (String bad : new String[]{
                "{\"contactIds\":[],\"add\":[\"a\"]}",
                "{\"contactIds\":[" + manyIds + "],\"add\":[\"a\"]}",
                "{\"contactIds\":[" + c.getId() + "]}"}) {
            mockMvc.perform(json(post(path), bad).header("Authorization", bearer(sysMarketing())))
                    .andExpect(status().is4xxClientError());
        }
    }
}
