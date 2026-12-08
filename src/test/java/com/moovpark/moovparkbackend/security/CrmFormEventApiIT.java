package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cổng URL của form sự kiện (Phase F2) và các route câu trả lời của F1c: ai được gọi gì.
 *
 * <ul>
 *   <li>Vé công khai: đường dẫn có token 256 bit, không cần đăng nhập, không lộ link online cho người ngoài.</li>
 *   <li>Cài đặt sự kiện, huỷ/đôn/gửi lại vé, gắn tag đi/vắng, QR, CSV: admin và marketing.</li>
 *   <li>Check-in và xem câu trả lời (theo phạm vi): mọi nhân viên CRM, vì sales cũng đứng quầy.</li>
 * </ul>
 */
@SpringBootTest(properties = {"app.crm.forms.enabled=true", "app.crm.forms.events-enabled=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CrmFormEventApiIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("Vé công khai chạy không cần đăng nhập; route quản trị chỉ đúng vai trò; sales check-in được nhưng không sửa sự kiện")
    void routeAccess() throws Exception {
        User admin = user("evt-admin", UserRole.SYSTEM_ADMIN);
        User marketing = user("evt-mkt", UserRole.SYSTEM_MARKETING);
        User sales = user("evt-sales", UserRole.SYSTEM_SALES);
        User accountant = user("evt-acc", UserRole.SYSTEM_ACCOUNTANT);

        String created = mockMvc.perform(post("/api/admin/crm/forms").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Sự kiện " + UUID.randomUUID().toString().substring(0, 6) + "\",\"kind\":\"EVENT\",\"locale\":\"en\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.kind").value("EVENT")).andExpect(jsonPath("$.event.startsAt").exists())
                .andReturn().getResponse().getContentAsString();
        int id = com.jayway.jsonpath.JsonPath.read(created, "$.id");
        String slug = com.jayway.jsonpath.JsonPath.read(created, "$.slug");

        OffsetDateTime start = OffsetDateTime.now().plusDays(5);
        String settings = "{\"startsAt\":\"" + start + "\",\"timezone\":\"Asia/Ho_Chi_Minh\",\"location\":\"Hà Nội\","
                + "\"onlineUrl\":\"https://meet.example.com/secret-room\",\"capacity\":2,\"waitlistEnabled\":true}";
        for (User denied : new User[]{sales, accountant}) {
            mockMvc.perform(put("/api/admin/crm/forms/" + id + "/event").header("Authorization", bearer(denied))
                    .contentType(MediaType.APPLICATION_JSON).content(settings)).andExpect(status().isForbidden());
        }
        mockMvc.perform(put("/api/admin/crm/forms/" + id + "/event").contentType(MediaType.APPLICATION_JSON).content(settings))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/admin/crm/forms/" + id + "/event").header("Authorization", bearer(marketing))
                        .contentType(MediaType.APPLICATION_JSON).content(settings))
                .andExpect(status().isOk()).andExpect(jsonPath("$.event.capacity").value(2));
        mockMvc.perform(post("/api/admin/crm/forms/" + id + "/publish").header("Authorization", bearer(marketing))).andExpect(status().isOk());

        // Trang công khai: có trạng thái chỗ, KHÔNG có link online.
        mockMvc.perform(get("/api/public/crm/forms/" + slug)).andExpect(status().isOk())
                .andExpect(jsonPath("$.event.seatState").value("OPEN")).andExpect(jsonPath("$.event.seatsLeft").value(2))
                .andExpect(content().string(not(containsString("secret-room")))).andExpect(content().string(not(containsString("onlineUrl"))));

        String email = "evt-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String body = "{\"idempotencyKey\":\"evt-key-" + UUID.randomUUID() + "\",\"answers\":{\"name\":\"Chị Hoa\",\"email\":\"" + email + "\"}}";
        String submitted = mockMvc.perform(post("/api/public/crm/forms/" + slug + "/submissions").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ticketStatus").value("REGISTERED")).andExpect(jsonPath("$.ticketToken").isString())
                .andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(submitted, "$.ticketToken");

        // Vé: người chủ vé (không đăng nhập) xem được, có link online vì đã có chỗ; trả về không cache.
        mockMvc.perform(get("/api/public/crm/forms/tickets/" + token)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.status").value("REGISTERED")).andExpect(jsonPath("$.onlineUrl").value("https://meet.example.com/secret-room"));
        mockMvc.perform(get("/api/public/crm/forms/tickets/" + token + "/event.ics")).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/calendar")))
                .andExpect(content().string(containsString("BEGIN:VCALENDAR")));
        mockMvc.perform(get("/api/public/crm/forms/tickets/" + token + "/qr.png")).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("image/png")));
        mockMvc.perform(get("/api/public/crm/forms/tickets/" + "0".repeat(64))).andExpect(status().isNotFound());

        // Check-in: cần đăng nhập; mọi vai trò CRM (kể cả sales) được; kế toán không.
        String code = jdbc.queryForObject("SELECT ticket_code FROM crm_form_submissions WHERE ticket_token = ?", String.class, token);
        String checkIn = "{\"code\":\"" + code + "\"}";
        mockMvc.perform(post("/api/admin/crm/forms/" + id + "/check-ins").contentType(MediaType.APPLICATION_JSON).content(checkIn))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/crm/forms/" + id + "/check-ins").header("Authorization", bearer(accountant))
                .contentType(MediaType.APPLICATION_JSON).content(checkIn)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/crm/forms/" + id + "/check-ins").header("Authorization", bearer(sales))
                        .contentType(MediaType.APPLICATION_JSON).content(checkIn))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ATTENDED")).andExpect(jsonPath("$.alreadyCheckedIn").value(false))
                .andExpect(content().string(not(containsString(email)))); // staff ở cửa chỉ thấy tên, trung tâm, trạng thái
        mockMvc.perform(post("/api/admin/crm/forms/" + id + "/check-ins").header("Authorization", bearer(sales))
                        .contentType(MediaType.APPLICATION_JSON).content(checkIn))
                .andExpect(status().isOk()).andExpect(jsonPath("$.alreadyCheckedIn").value(true));

        // Vé đã check-in: chủ vé tự huỷ bị 409.
        mockMvc.perform(post("/api/public/crm/forms/tickets/" + token + "/cancel")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CRM_TICKET_ATTENDED"));

        // Màn check-in của sales: tên và số đếm, tuyệt đối không có link online hay cài đặt (khác GET /forms/{id} chỉ cho marketing).
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/check-in-brief").header("Authorization", bearer(sales)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.attended").value(1)).andExpect(jsonPath("$.registered").value(1))
                .andExpect(content().string(not(containsString("secret-room")))).andExpect(content().string(not(containsString("onlineUrl"))));
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/check-in-brief").header("Authorization", bearer(accountant))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/check-in-brief")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/crm/forms/" + id).header("Authorization", bearer(sales))).andExpect(status().isForbidden());

        // Tab "Người tham dự": dòng câu trả lời có trạng thái vé và mã ngắn.
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/submissions").header("Authorization", bearer(marketing)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].ticketStatus").value("ATTENDED"))
                .andExpect(jsonPath("$.items[0].ticketCode").value(code)).andExpect(jsonPath("$.items[0].checkedInAt").exists());

        // Route chỉ admin và marketing.
        long subId = jdbc.queryForObject("SELECT id FROM crm_form_submissions WHERE ticket_token = ?", Long.class, token);
        for (String path : new String[]{"/api/admin/crm/forms/" + id + "/attendance-tags", "/api/admin/crm/forms/" + id + "/tickets/" + subId + "/resend",
                "/api/admin/crm/forms/" + id + "/tickets/" + subId + "/cancel", "/api/admin/crm/forms/" + id + "/tickets/" + subId + "/promote"}) {
            mockMvc.perform(post(path).header("Authorization", bearer(sales))).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/qr.png").header("Authorization", bearer(sales))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/submissions.csv").header("Authorization", bearer(sales))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/qr.png").header("Authorization", bearer(marketing))).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/submissions.csv").header("Authorization", bearer(marketing))).andExpect(status().isOk());

        // Câu trả lời (F1c): sales gọi được route xem (đã lọc theo phạm vi), kế toán và người ngoài thì không.
        mockMvc.perform(get("/api/admin/crm/forms/answerable").header("Authorization", bearer(sales))).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/crm/forms/answerable").header("Authorization", bearer(accountant))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/submissions").header("Authorization", bearer(accountant))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/crm/forms/" + id + "/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/crm/forms").header("Authorization", bearer(sales))).andExpect(status().isForbidden());

        // Bỏ check-in: mọi vai trò CRM; sau đó chủ vé huỷ được.
        mockMvc.perform(delete("/api/admin/crm/forms/" + id + "/check-ins/" + subId).header("Authorization", bearer(sales)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REGISTERED"));
        mockMvc.perform(post("/api/public/crm/forms/tickets/" + token + "/cancel")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @org.springframework.beans.factory.annotation.Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
}
