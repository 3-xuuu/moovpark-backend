package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Security + HTTP contract cho API quản trị A2 qua filter chain và PostgreSQL thật. */
class AiInsightsManagementAccessIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("ACADEMIC đọc và override canonical skill; response vẫn đủ 8 trục")
    void academic_canManageSkillOverrides() throws Exception {
        Partner root = rootCenter("A2-skills");
        User academic = staffOf(root, StaffRole.ACADEMIC);
        String authorization = bearer(academic);

        mockMvc.perform(put("/api/academic/skill-dimensions/logic")
                        .param("partnerId", root.getId().toString())
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Problem solving","nameI18n":{"en":"Problem solving"},"sortOrder":15}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("logic"))
                .andExpect(jsonPath("$.overridden").value(true));

        mockMvc.perform(get("/api/academic/skill-dimensions")
                        .param("partnerId", root.getId().toString())
                        .header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[?(@.key == 'logic')].name", hasItem("Problem solving")));
    }

    @Test
    @DisplayName("RECEPTION bị chặn khỏi API quản trị AI Insights ở tầng URL")
    void reception_cannotManageSkillOverrides() throws Exception {
        Partner root = rootCenter("A2-denied");
        User reception = staffOf(root, StaffRole.RECEPTION);

        mockMvc.perform(get("/api/academic/skill-dimensions")
                        .param("partnerId", root.getId().toString())
                        .header("Authorization", bearer(reception)))
                .andExpect(status().isForbidden());
    }
}
