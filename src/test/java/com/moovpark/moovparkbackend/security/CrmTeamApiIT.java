package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cổng URL của màn Đội của tôi: giám đốc và admin vào được; sales thường, marketing, kế toán thì không. */
class CrmTeamApiIT extends RoleAuditTestSupport {

    @Autowired StaffTerritoryRepository territoryRepository;

    @Test
    @DisplayName("Giám đốc 200, admin 200, sales thường 403, marketing 403, kế toán 403")
    void routeAccess() throws Exception {
        User director = user("team-dir", UserRole.SYSTEM_SALES);
        StaffTerritory row = territoryRepository.save(StaffTerritory.builder().userId(director.getId().longValue()).country("VN")
                .role(UserRole.SYSTEM_SALES.name()).manager(true).createdAt(LocalDateTime.now()).build());
        User rep = user("team-rep", UserRole.SYSTEM_SALES);
        User admin = user("team-admin", UserRole.SYSTEM_ADMIN);
        User marketing = user("team-mkt", UserRole.SYSTEM_MARKETING);
        User accountant = user("team-acc", UserRole.SYSTEM_ACCOUNTANT);

        for (String path : new String[]{"/api/admin/crm/team/members", "/api/admin/crm/team/overview"}) {
            mockMvc.perform(get(path).header("Authorization", bearer(director))).andExpect(status().isOk());
            mockMvc.perform(get(path).header("Authorization", bearer(admin))).andExpect(status().isOk());
            mockMvc.perform(get(path).header("Authorization", bearer(rep))).andExpect(status().isForbidden());
            mockMvc.perform(get(path).header("Authorization", bearer(marketing))).andExpect(status().isForbidden());
            mockMvc.perform(get(path).header("Authorization", bearer(accountant))).andExpect(status().isForbidden());
        }
        territoryRepository.delete(row);
    }
}
