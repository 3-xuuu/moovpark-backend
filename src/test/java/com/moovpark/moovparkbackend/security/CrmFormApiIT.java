package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cổng URL của form CRM (Phase F1a): người ngoài đọc và gửi form không cần đăng nhập, còn tạo và sửa chỉ admin và marketing.
 */
@SpringBootTest(properties = "app.crm.forms.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CrmFormApiIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("Admin và marketing tạo form; sales, kế toán, tenant bị 403; người ngoài đọc và gửi form đã xuất bản, bản nháp 404")
    void routeAccess() throws Exception {
        User admin = user("frm-admin", UserRole.SYSTEM_ADMIN);
        User marketing = user("frm-mkt", UserRole.SYSTEM_MARKETING);
        for (User denied : new User[]{user("frm-sales", UserRole.SYSTEM_SALES), user("frm-acc", UserRole.SYSTEM_ACCOUNTANT), user("frm-center", UserRole.CENTER)}) {
            mockMvc.perform(get("/api/admin/crm/forms").header("Authorization", bearer(denied))).andExpect(status().isForbidden());
            mockMvc.perform(post("/api/admin/crm/forms").header("Authorization", bearer(denied))
                    .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}")).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/admin/crm/forms").header("Authorization", bearer(marketing))).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/crm/forms")).andExpect(status().isUnauthorized());

        String title = "Hội thảo " + UUID.randomUUID().toString().substring(0, 6);
        String created = mockMvc.perform(post("/api/admin/crm/forms").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"" + title + "\",\"locale\":\"vi\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("DRAFT")).andExpect(jsonPath("$.fields.length()").value(5))
                .andReturn().getResponse().getContentAsString();
        int id = com.jayway.jsonpath.JsonPath.read(created, "$.id");
        String slug = com.jayway.jsonpath.JsonPath.read(created, "$.slug");

        // Bản nháp: người ngoài không thấy.
        mockMvc.perform(get("/api/public/crm/forms/" + slug)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/admin/crm/forms/" + id + "/publish").header("Authorization", bearer(marketing))).andExpect(status().isOk());

        // Đã xuất bản: đọc được, không lộ đích map hay cài đặt nội bộ.
        mockMvc.perform(get("/api/public/crm/forms/" + slug)).andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("OPEN")).andExpect(jsonPath("$.fields.length()").value(5))
                .andExpect(content().string(not(containsString("CONTACT_NAME"))))
                .andExpect(content().string(not(containsString("notifyUserIds"))));

        String email = "api-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String body = "{\"idempotencyKey\":\"api-key-" + UUID.randomUUID() + "\",\"answers\":{\"name\":\"Chị Lan\",\"email\":\"" + email + "\"}}";
        mockMvc.perform(post("/api/public/crm/forms/" + slug + "/submissions").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

        // Thiếu mã chống trùng, hoặc câu trả lời sai: 400 có mã lỗi.
        mockMvc.perform(post("/api/public/crm/forms/" + slug + "/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":{\"name\":\"A\",\"email\":\"" + email + "\"}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("CRM_FORM_IDEMPOTENCY_INVALID"));
        mockMvc.perform(post("/api/public/crm/forms/" + slug + "/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idempotencyKey\":\"api-key-" + UUID.randomUUID() + "\",\"answers\":{\"email\":\"sai\"}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("CRM_FORM_ANSWERS_INVALID"))
                .andExpect(jsonPath("$.fieldErrors.name").value("REQUIRED"));

        // Ô bẫy: trả thành công nhưng không lưu gì.
        long before = marketJdbcCount(id);
        mockMvc.perform(post("/api/public/crm/forms/" + slug + "/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"website\":\"http://spam\",\"idempotencyKey\":\"api-key-" + UUID.randomUUID() + "\",\"answers\":{\"name\":\"Bot\",\"email\":\"bot@example.com\"}}"))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(before, marketJdbcCount(id));

        mockMvc.perform(post("/api/admin/crm/forms/" + id + "/close").header("Authorization", bearer(admin))).andExpect(status().isOk());
        mockMvc.perform(post("/api/public/crm/forms/" + slug + "/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idempotencyKey\":\"api-key-" + UUID.randomUUID() + "\",\"answers\":{\"name\":\"A\",\"email\":\"late-" + email + "\"}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("CRM_FORM_CLOSED"));
    }

    @org.springframework.beans.factory.annotation.Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private long marketJdbcCount(int formId) {
        return jdbc.queryForObject("SELECT count(*) FROM crm_form_submissions WHERE form_id = ?", Long.class, formId);
    }
}
