package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cổng URL của giao diện form (logo, ảnh bìa, màu, chân trang): chỉ admin và marketing được sửa. */
@SpringBootTest(properties = {"app.crm.forms.enabled=true", "app.crm.forms.events-enabled=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CrmFormThemeApiIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("Giao diện form: sales/kế toán 403, chưa đăng nhập 401, marketing lưu được; URL ngoài CDN và file SVG bị 400")
    void themeRouteAccess() throws Exception {
        User admin = user("thm-admin", UserRole.SYSTEM_ADMIN);
        User marketing = user("thm-mkt", UserRole.SYSTEM_MARKETING);
        User sales = user("thm-sales", UserRole.SYSTEM_SALES);
        User accountant = user("thm-acc", UserRole.SYSTEM_ACCOUNTANT);

        String created = mockMvc.perform(post("/api/admin/crm/forms").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Theme " + UUID.randomUUID().toString().substring(0, 6) + "\",\"kind\":\"EVENT\",\"locale\":\"en\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int id = com.jayway.jsonpath.JsonPath.read(created, "$.id");
        String path = "/api/admin/crm/forms/" + id + "/theme";
        String good = "{\"accentColor\":\"#1d4ed8\",\"backgroundColor\":\"#0b1f3a\",\"footerText\":\"Cảm ơn bạn\"}";

        for (User denied : new User[]{sales, accountant}) {
            mockMvc.perform(put(path).header("Authorization", bearer(denied)).contentType(MediaType.APPLICATION_JSON).content(good))
                    .andExpect(status().isForbidden());
            mockMvc.perform(multipart(path + "/images").file(png()).param("kind", "LOGO").header("Authorization", bearer(denied)))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(good)).andExpect(status().isUnauthorized());
        mockMvc.perform(multipart(path + "/images").file(png()).param("kind", "LOGO")).andExpect(status().isUnauthorized());

        mockMvc.perform(put(path).header("Authorization", bearer(marketing)).contentType(MediaType.APPLICATION_JSON).content(good))
                .andExpect(status().isOk()).andExpect(jsonPath("$.theme.accentColor").value("#1d4ed8"))
                .andExpect(jsonPath("$.theme.footerText").value("Cảm ơn bạn"));

        // Ảnh phải nằm trên CDN của mình, màu phải là hex: input xấu bị 400 chứ không lưu.
        mockMvc.perform(put(path).header("Authorization", bearer(marketing)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"logoUrl\":\"https://evil.example.com/x.png\"}")).andExpect(status().isBadRequest());
        mockMvc.perform(put(path).header("Authorization", bearer(marketing)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accentColor\":\"red\"}")).andExpect(status().isBadRequest());
        MockMultipartFile svg = new MockMultipartFile("file", "x.svg", "image/svg+xml", "<svg onload=alert(1)/>".getBytes());
        mockMvc.perform(multipart(path + "/images").file(svg).param("kind", "LOGO").header("Authorization", bearer(marketing)))
                .andExpect(status().isBadRequest());
    }

    private static MockMultipartFile png() {
        return new MockMultipartFile("file", "logo.png", "image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0});
    }
}
