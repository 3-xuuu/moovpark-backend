package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The legacy {@code wallets} row belongs to the school: parents, teachers and staff must not read it. */
class SchoolWalletAccessIT extends RoleAuditTestSupport {

    @Test
    void ownerReadsSchoolWalletWhileAppUsersGetAnEmptyOneAndStaffAreForbidden() throws Exception {
        Partner root = rootCenter("school-wallet");
        Partner other = rootCenter("school-wallet-other");
        User owner = ownerUserOf(root);
        User parent = parentOf(root);
        User teacher = teacherOf(root);
        User reception = staffOf(root, StaffRole.RECEPTION);
        String base = "/api/partners/" + root.getId() + "/wallet";

        mockMvc.perform(get(base).header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber());
        mockMvc.perform(get("/api/partners/" + other.getId() + "/wallet")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isForbidden());

        for (User appUser : new User[]{parent, teacher}) {
            mockMvc.perform(get(base).header("Authorization", bearer(appUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").doesNotExist())
                    .andExpect(jsonPath("$.balance").value(0));
            mockMvc.perform(get(base + "/transactions").header("Authorization", bearer(appUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isEmpty());
            mockMvc.perform(get(base + "/statistics").header("Authorization", bearer(appUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalIncome").value(0));
        }

        mockMvc.perform(get(base).header("Authorization", bearer(reception)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(base + "/transactions").header("Authorization", bearer(reception)))
                .andExpect(status().isForbidden());
    }
}
