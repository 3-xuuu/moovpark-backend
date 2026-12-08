package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.crm.CrmMarketSettingsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cổng URL của màn Thị trường (Phase G2): chỉ admin. Sửa lịch một nước đổi hạn SLA và giờ gửi thông báo của mọi người ở nước
 * đó, nên sales và marketing (kể cả giám đốc nước) không được vào.
 */
class CrmMarketApiIT extends RoleAuditTestSupport {

    @Autowired JdbcTemplate marketJdbc;
    @Autowired CrmMarketSettingsService marketService;

    private static final String BODY = """
            {"zone":"Pacific/Auckland","workStart":"09:00","workEnd":"17:30","workdays":["MON","TUE","WED","THU","FRI"],
             "holidays":["2026-12-25"],"slaHours":4,"locale":"en","senderName":"MoovPark NZ","senderEmail":"nz@moovpark.com"}
            """;

    @AfterEach
    void cleanUp() {
        marketJdbc.update("DELETE FROM crm_markets WHERE country = 'NZ'");
        marketService.reload();
    }

    @Test
    @DisplayName("Admin xem, lưu, xoá được; sales, marketing, kế toán và tenant bị 403; dữ liệu sai trả 400")
    void onlyAdminCanManageMarkets() throws Exception {
        User admin = user("mkt-admin", UserRole.SYSTEM_ADMIN);
        for (User denied : new User[]{user("mkt-sales", UserRole.SYSTEM_SALES), user("mkt-marketing", UserRole.SYSTEM_MARKETING),
                user("mkt-acc", UserRole.SYSTEM_ACCOUNTANT), user("mkt-center", UserRole.CENTER)}) {
            mockMvc.perform(get("/api/admin/crm/markets").header("Authorization", bearer(denied))).andExpect(status().isForbidden());
            mockMvc.perform(put("/api/admin/crm/markets/NZ").header("Authorization", bearer(denied))
                    .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/admin/crm/markets/NZ").header("Authorization", bearer(denied))).andExpect(status().isForbidden());
        }

        mockMvc.perform(get("/api/admin/crm/markets").header("Authorization", bearer(admin))).andExpect(status().isOk());
        mockMvc.perform(put("/api/admin/crm/markets/NZ").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.country").value("NZ")).andExpect(jsonPath("$.source").value("DB"));
        mockMvc.perform(put("/api/admin/crm/markets/NZ").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(BODY.replace("Pacific/Auckland", "Mars/Phobos")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/admin/crm/markets/NZ").header("Authorization", bearer(admin))).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/admin/crm/markets/NZ").header("Authorization", bearer(admin))).andExpect(status().isNotFound());
    }
}
