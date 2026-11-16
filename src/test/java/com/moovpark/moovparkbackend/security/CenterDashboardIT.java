package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;

/** Retest production 16/11, H-01: dashboard trung tâm phải đếm học sinh (gồm học sinh của chi nhánh) và trả 200. */
class CenterDashboardIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    @DisplayName("H-01: /statistics/center/dashboard?centerId= trả 200, đếm học sinh root + chi nhánh, tiền tệ theo quốc gia")
    void centerDashboardCountsStudents() throws Exception {
        Partner root = rootCenter("CD" + uid());
        root.setCountry("VN");
        partnerRepository.save(root);
        Partner branch = branchOf(root, "br");
        User owner = userRepository.findById(root.getUserId()).orElseThrow();
        studentOf(root, null);
        studentOf(root, null);

        MvcResult res = mockMvc.perform(MockMvcRequestBuilders.get("/api/statistics/center/dashboard")
                        .param("centerId", String.valueOf(root.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", bearer(owner)))
                .andReturn();
        String body = res.getResponse().getContentAsString();
        assertThat(res.getResponse().getStatus()).as(body).isEqualTo(200);
        JsonNode json = JSON.readTree(body);
        assertThat(json.get("totalStudents").asLong()).as(body).isEqualTo(2);
        assertThat(json.get("totalPartners").asLong()).as(body).isEqualTo(1);
        assertThat(json.get("currencyCode").asText()).as(body).isEqualTo("VND");
        assertThat(branch.getId()).isNotNull();
    }
}
