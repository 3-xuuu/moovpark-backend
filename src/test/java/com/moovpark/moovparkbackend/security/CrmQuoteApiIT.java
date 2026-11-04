package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * API báo giá Phase D qua MockMvc: CRUD, duyệt/gửi/public, lỗi 400/403/404/409, idempotency của nút Tạo, accept lần 2.
 * Dữ liệu nền dựng bằng JDBC để test không phụ thuộc luồng tạo khách.
 */
@TestPropertySource(properties = {
        "app.crm.markets.DK.quote-entity.name=MoovPark API DK",
        "app.crm.markets.DK.quote-entity.address=API Street 1",
        "app.crm.markets.DK.quote-entity.tax-id=DK-API-1",
        "app.crm.quotes.expiry-enabled=false"})
class CrmQuoteApiIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired JdbcTemplate jdbc;

    private User admin() { return user("quote-admin", UserRole.SYSTEM_ADMIN); }

    private int deal(User owner, String country, String currency) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country, owner_user_id)
                VALUES (?, ?, ?, ?) RETURNING id
                """, Integer.class, "API Center " + suffix, "api-center-" + suffix, country, owner.getId());
        return jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value)
                VALUES (?, ?, ?, ?, 0) RETURNING id
                """, Integer.class, accountId, owner.getId(), country, currency);
    }

    private int plan() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Integer planId = jdbc.queryForObject("""
                INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                """, Integer.class, "API" + suffix.toUpperCase(), "API plan " + suffix);
        jdbc.update("""
                INSERT INTO plan_pricing (plan_id, base_price_vnd, base_price_sgd_cents, discount_percent,
                    extra_partner_price_vnd, extra_partner_price_sgd_cents, student_block_price_vnd,
                    student_block_price_sgd_cents, yearly_discount_percent, valid_from, valid_to)
                VALUES (?, 0, 20000, 0, 0, 0, 0, 0, 0, now() - interval '1 day', NULL)
                """, planId);
        return planId;
    }

    private String quoteBody(int dealId, int planId, String discount, String clientRequestId) {
        return """
                {"dealId":%d,"validUntil":"%s","discountPct":%s,"note":"API note","clientRequestId":"%s",
                 "lines":[{"planId":%d,"billingCycle":"MONTHLY","quantity":1}]}
                """.formatted(dealId, LocalDate.now().plusDays(30), discount,
                clientRequestId == null ? "" : clientRequestId, planId);
    }

    private JsonNode json(MvcResult result) throws Exception {
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    @Test
    @DisplayName("CRUD + gửi + public accept lần 2; tạo cùng clientRequestId trả cùng báo giá")
    void createSubmitSendAccept_isIdempotent() throws Exception {
        User admin = admin();
        int dealId = deal(admin, "DK", "USD");
        int planId = plan();
        String requestId = "api-" + UUID.randomUUID().toString().substring(0, 8);

        MvcResult created = mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(dealId, planId, "0", requestId)))
                .andExpect(status().isCreated()).andReturn();
        int quoteId = json(created).get("quote").get("id").asInt();
        int revision = json(created).get("quote").get("revision").asInt();

        MvcResult duplicate = mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(dealId, planId, "0", requestId)))
                .andExpect(status().isOk()).andReturn();
        assertThat(json(duplicate).get("quote").get("id").asInt()).isEqualTo(quoteId);

        mockMvc.perform(get("/api/admin/crm/quotes/" + quoteId).header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/admin/crm/quotes/" + quoteId)
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"validUntil":"%s","discountPct":0,"note":"Sửa","expectedRevision":%d,"lines":[{"planId":%d,"billingCycle":"MONTHLY","quantity":2}]}
                                """.formatted(LocalDate.now().plusDays(20), revision, planId)))
                .andExpect(status().isOk());
        // Client cũ vẫn cầm revision ban đầu: không được ghi đè bản vừa sửa.
        mockMvc.perform(put("/api/admin/crm/quotes/" + quoteId)
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"validUntil":"%s","discountPct":0,"note":"Stale","expectedRevision":%d,"lines":[{"planId":%d,"billingCycle":"MONTHLY","quantity":1}]}
                                """.formatted(LocalDate.now().plusDays(20), revision, planId)))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/admin/crm/quotes/" + quoteId + "/submit").header("Authorization", bearer(admin)))
                .andExpect(status().isOk());

        MvcResult sent = mockMvc.perform(post("/api/admin/crm/quotes/" + quoteId + "/send")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andReturn();
        String token = json(sent).get("token").asText();

        mockMvc.perform(get("/api/crm/quotes/public/" + token)).andExpect(status().isOk());
        mockMvc.perform(post("/api/crm/quotes/public/" + token + "/accept")).andExpect(status().isOk());
        // Lần 2: 200 cùng public view, không 400.
        mockMvc.perform(post("/api/crm/quotes/public/" + token + "/accept")).andExpect(status().isOk());

        var row = jdbc.queryForMap("SELECT stage, value FROM crm_deals WHERE id = ?", dealId);
        assertThat(row.get("stage")).isEqualTo("WON");
        assertThat((java.math.BigDecimal) row.get("value")).isEqualByComparingTo("400.00");
    }

    @Test
    @DisplayName("Lỗi trạng thái: update PENDING 409, send DRAFT 409, public token sai 404")
    void stateAndTokenErrors() throws Exception {
        User admin = admin();
        int dealId = deal(admin, "DK", "USD");
        int planId = plan();

        MvcResult pending = mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(dealId, planId, "5", null)))
                .andExpect(status().isCreated()).andReturn();
        int pendingId = json(pending).get("quote").get("id").asInt();
        mockMvc.perform(post("/api/admin/crm/quotes/" + pendingId + "/submit").header("Authorization", bearer(admin)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/admin/crm/quotes/" + pendingId)
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"validUntil":"%s","discountPct":6,"lines":[{"planId":%d,"billingCycle":"MONTHLY","quantity":1}]}
                                """.formatted(LocalDate.now().plusDays(20), planId)))
                .andExpect(status().isConflict());

        MvcResult draft = mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(dealId, planId, "0", null)))
                .andExpect(status().isCreated()).andReturn();
        int draftId = json(draft).get("quote").get("id").asInt();
        mockMvc.perform(post("/api/admin/crm/quotes/" + draftId + "/send").header("Authorization", bearer(admin)))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/crm/quotes/public/not-a-token")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Duyệt L1/L2 qua API: cùng admin không duyệt L2, admin khác duyệt được; reject L1/L2")
    void approvalLevelsAndReject() throws Exception {
        User sales = user("quote-sales", UserRole.SYSTEM_SALES);
        User admin1 = user("quote-admin-1", UserRole.SYSTEM_ADMIN);
        User admin2 = user("quote-admin-2", UserRole.SYSTEM_ADMIN);
        int dealId = deal(sales, "DK", "USD");
        int planId = plan();

        int quoteId = json(mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(sales))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(dealId, planId, "15", null)))
                .andExpect(status().isCreated()).andReturn()).get("quote").get("id").asInt();
        mockMvc.perform(post("/api/admin/crm/quotes/" + quoteId + "/submit").header("Authorization", bearer(sales)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/crm/quotes/" + quoteId + "/approve")
                        .header("Authorization", bearer(admin1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"L1\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/crm/quotes/" + quoteId + "/approve")
                        .header("Authorization", bearer(admin1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"L2 same\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/crm/quotes/" + quoteId + "/approve")
                        .header("Authorization", bearer(admin2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"L2\"}"))
                .andExpect(status().isOk());

        int rejectL1 = json(mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(sales))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(dealId, planId, "15", null)))
                .andExpect(status().isCreated()).andReturn()).get("quote").get("id").asInt();
        mockMvc.perform(post("/api/admin/crm/quotes/" + rejectL1 + "/submit").header("Authorization", bearer(sales)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/crm/quotes/" + rejectL1 + "/reject")
                        .header("Authorization", bearer(admin1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Giá thấp\"}"))
                .andExpect(status().isOk());

        int rejectL2 = json(mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(sales))
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody(dealId, planId, "15", null)))
                .andExpect(status().isCreated()).andReturn()).get("quote").get("id").asInt();
        mockMvc.perform(post("/api/admin/crm/quotes/" + rejectL2 + "/submit").header("Authorization", bearer(sales)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/crm/quotes/" + rejectL2 + "/approve")
                        .header("Authorization", bearer(admin1))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"L1\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/crm/quotes/" + rejectL2 + "/reject")
                        .header("Authorization", bearer(admin2))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"HQ không duyệt\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Sales gọi plan-options được, trả giá theo nước")
    void salesCanReadPlanOptions() throws Exception {
        User sales = user("quote-sales-plans", UserRole.SYSTEM_SALES);
        int planId = plan();

        MvcResult result = mockMvc.perform(get("/api/admin/crm/quotes/plan-options?country=VN")
                        .header("Authorization", bearer(sales)))
                .andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("\"planId\":" + planId);
        assertThat(result.getResponse().getContentAsString()).contains("\"currency\":\"VND\"");
    }

    @Test
    @DisplayName("/me vẫn trả managerCountries khi scope tắt, không phá shape cũ")
    void meExposesManagerCountriesWhenScopeOff() throws Exception {
        User manager = user("quote-flags-manager", UserRole.SYSTEM_SALES);
        jdbc.update("""
                INSERT INTO staff_territories (user_id, country, role, is_manager, created_at)
                VALUES (?, 'VN', 'SYSTEM_SALES', true, now())
                """, manager.getId());
        try {
            JsonNode me = json(mockMvc.perform(get("/api/admin/crm/me")
                            .header("Authorization", bearer(manager)))
                    .andExpect(status().isOk()).andReturn());
            assertThat(me.get("id").asInt()).isEqualTo(manager.getId());
            assertThat(me.get("roles").toString()).contains("SYSTEM_SALES");
            assertThat(me.get("scope").get("enabled").asBoolean()).isFalse();
            assertThat(me.get("scope").get("managerCountries").toString()).contains("VN");
            assertThat(me.get("scope").get("countries").isEmpty()).isTrue();
        } finally {
            jdbc.update("DELETE FROM staff_territories WHERE user_id = ?", manager.getId());
        }
    }

    @Test
    @DisplayName("403 vai trò ngoài CRM; 404 id không tồn tại; 400 thiếu dòng")
    void authAndValidation() throws Exception {
        User admin = admin();
        User accountant = user("quote-acct", UserRole.SYSTEM_ACCOUNTANT);
        int dealId = deal(admin, "DK", "USD");
        int planId = plan();

        mockMvc.perform(get("/api/admin/crm/quotes/999999").header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/crm/quotes").header("Authorization", bearer(accountant)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/crm/quotes")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dealId":%d,"validUntil":"%s","discountPct":0,"lines":[]}
                                """.formatted(dealId, LocalDate.now().plusDays(20))))
                .andExpect(status().isBadRequest());
    }
}
