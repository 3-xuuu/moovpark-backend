package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChurnRiskAccessIT extends RoleAuditTestSupport {

    @Test
    void academicSeesOnlyOwnTenantPoolWhileParentAndTeacherAreForbidden() throws Exception {
        Partner rootA = rootCenter("churn-access-a");
        Partner rootB = rootCenter("churn-access-b");
        User academicA = staffOf(rootA, StaffRole.ACADEMIC);
        User parentA = parentOf(rootA);
        User teacherA = teacherOf(rootA);
        studentOf(rootA, null);
        studentOf(rootB, null);

        mockMvc.perform(get("/api/churn-risks?asOf=2026-10-03")
                        .header("Authorization", bearer(academicA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assessedStudents").value(1))
                .andExpect(jsonPath("$.flaggedStudents").value(0));

        mockMvc.perform(get("/api/churn-risks").header("Authorization", bearer(parentA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/churn-risks").header("Authorization", bearer(teacherA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/churn-risks/snapshots").header("Authorization", bearer(academicA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/churn-risks/dashboard").header("Authorization", bearer(academicA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openCount").value(0));
        mockMvc.perform(get("/api/churn-risks/snapshots").header("Authorization", bearer(parentA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/churn-risks/dashboard").header("Authorization", bearer(parentA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/churn-risks/snapshots").header("Authorization", bearer(teacherA)))
                .andExpect(status().isForbidden());
    }
}
