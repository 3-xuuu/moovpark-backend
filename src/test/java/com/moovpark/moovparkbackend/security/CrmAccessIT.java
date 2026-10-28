package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ma trận quyền của /api/admin/crm/** đi qua filter chain thật + JWT thật.
 *
 * <p>Ba điều cần giữ: (1) chỉ 3 role hệ thống Moov vào được, kể cả role SALES/CENTER của tenant —
 * khách CRM chính là các trung tâm, không để trung tâm tự đọc; (2) MKT không đổi giai đoạn bán, sales không soạn
 * template hay chạy đồng bộ; (3) webhook Resend không ký thì bị từ chối dù không cần đăng nhập.</p>
 */
class CrmAccessIT extends RoleAuditTestSupport {

    @Autowired CrmContactService crmContactService;
    @Autowired CrmContactRepository crmContactRepository;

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
}
