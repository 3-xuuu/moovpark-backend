package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cổng URL của hoa hồng sales. WHY có test riêng: route nằm ngoài {@code /api/admin/crm/**} để kế toán vào được, và route
 * mới quên khai trong {@code Endpoints.AUTHENTICATED_FALLBACK_ROUTES} sẽ bị denyAll im lặng (403 cho cả admin).
 */
class SalesCommissionApiIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("Kế toán, sales, admin xem được; marketing và tenant bị 403; chỉ admin sửa bảng %")
    void routeAccessByRole() throws Exception {
        User accountant = user("comm-acc", UserRole.SYSTEM_ACCOUNTANT);
        User sales = user("comm-sales", UserRole.SYSTEM_SALES);
        User admin = user("comm-admin", UserRole.SYSTEM_ADMIN);
        User marketing = user("comm-mkt", UserRole.SYSTEM_MARKETING);
        User center = user("comm-center", UserRole.CENTER);

        for (User ok : new User[]{accountant, sales, admin}) {
            mockMvc.perform(get("/api/admin/sales-commissions").header("Authorization", bearer(ok))).andExpect(status().isOk());
            mockMvc.perform(get("/api/admin/sales-commissions/totals").header("Authorization", bearer(ok))).andExpect(status().isOk());
        }
        for (User denied : new User[]{marketing, center}) {
            mockMvc.perform(get("/api/admin/sales-commissions").header("Authorization", bearer(denied))).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/admin/sales-commissions/export").header("Authorization", bearer(sales))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/sales-commissions/export").header("Authorization", bearer(accountant))).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/sales-commissions/policies").header("Authorization", bearer(accountant))).andExpect(status().isOk());

        String body = "{\"country\":\"IS\",\"dealKind\":\"NEW\",\"percent\":3,\"effectiveFrom\":\"2001-01-01\"}";
        mockMvc.perform(post("/api/admin/sales-commissions/policies").header("Authorization", bearer(accountant))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/sales-commissions/policies").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/sales-commissions/999999999").header("Authorization", bearer(admin))).andExpect(status().isNotFound());
    }
}
