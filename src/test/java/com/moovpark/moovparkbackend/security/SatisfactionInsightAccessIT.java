package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SatisfactionInsightAccessIT extends RoleAuditTestSupport {

    @Test
    void academicCanReadOwnTenantWhileParentAndTeacherAreForbidden() throws Exception {
        Partner root = rootCenter("satisfaction-access");
        User academic = staffOf(root, StaffRole.ACADEMIC);
        User parent = parentOf(root);
        User teacher = teacherOf(root);

        mockMvc.perform(get("/api/satisfaction-insights/readiness")
                        .param("from", "2026-09-01").param("to", "2026-09-30")
                        .header("Authorization", bearer(academic)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRatings").value(0))
                .andExpect(jsonPath("$.ready").value(false))
                .andExpect(jsonPath("$.gaps[0]").value("NO_RATINGS"));

        mockMvc.perform(get("/api/satisfaction-insights/readiness")
                        .header("Authorization", bearer(parent)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/satisfaction-insights/readiness")
                        .header("Authorization", bearer(teacher)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/satisfaction-insights/dashboard")
                        .param("from", "2026-09-01").param("to", "2026-09-30")
                        .header("Authorization", bearer(academic)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get("/api/satisfaction-insights/dashboard")
                        .header("Authorization", bearer(parent)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/satisfaction-insights/monthly-summary")
                        .param("month", "2026-09-01")
                        .header("Authorization", bearer(teacher)))
                .andExpect(status().isForbidden());
    }
}
