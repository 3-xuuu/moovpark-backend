package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** TC-A-14: before/after on sensitive changes, tenant-owner export, and READ rows kept out of the default view. */
class PartnerAuditLogIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired StaffRepository staffs;

    private JsonNode awaitItem(User owner, String query, String path) throws Exception {
        for (int i = 0; i < 60; i++) {
            MvcResult r = mockMvc.perform(get("/api/partner/audit-logs" + query)
                    .header("Authorization", bearer(owner))).andReturn();
            assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(200);
            for (JsonNode item : JSON.readTree(body(r)).get("items")) {
                if (path.equals(item.get("path").asText()) && "PUT".equals(item.get("httpMethod").asText())) return item;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no audit row for " + path);
    }

    @Test
    void roleChangeCarriesBeforeAfterAndOwnerCanExportItsOwnTenantOnly() throws Exception {
        Partner root = rootCenter("AuditChange");
        Partner other = rootCenter("AuditOther");
        User owner = ownerUserOf(root);
        User staffUser = staffOf(root, StaffRole.RECEPTION);
        Staff staff = staffs.findAll().stream().filter(s -> staffUser.getId().equals(s.getUserId())).findFirst().orElseThrow();

        String path = "/api/partners/" + root.getId() + "/staff/" + staff.getId();
        MvcResult changed = mockMvc.perform(put(path).contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ACADEMIC\"}").header("Authorization", bearer(owner))).andReturn();
        assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(200);
        mockMvc.perform(put("/api/partners/" + other.getId() + "/staff/1")
                .contentType(MediaType.APPLICATION_JSON).content("{}")
                .header("Authorization", bearer(ownerUserOf(other)))).andReturn();

        JsonNode item = awaitItem(owner, "", path);
        assertThat(item.get("businessAction").asText()).isEqualTo("UPDATE");
        assertThat(item.get("changes").get("role").get("before").asText()).isEqualTo("RECEPTION");
        assertThat(item.get("changes").get("role").get("after").asText()).isEqualTo("ACADEMIC");

        // The default tenant view hides READ rows; action=READ brings them back.
        MvcResult defaults = mockMvc.perform(get("/api/partner/audit-logs?size=100")
                .header("Authorization", bearer(owner))).andReturn();
        for (JsonNode row : JSON.readTree(body(defaults)).get("items")) {
            assertThat(row.get("httpMethod").asText()).isNotEqualTo("GET");
        }
        MvcResult reads = mockMvc.perform(get("/api/partner/audit-logs?action=READ&size=100")
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(reads.getResponse().getStatus()).as(body(reads)).isEqualTo(200);
        for (JsonNode row : JSON.readTree(body(reads)).get("items")) {
            assertThat(row.get("httpMethod").asText()).isEqualTo("GET");
        }

        MvcResult export = mockMvc.perform(get("/api/partner/audit-logs/export?action=UPDATE")
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(export.getResponse().getStatus()).as(body(export)).isEqualTo(200);
        assertThat(export.getResponse().getContentType()).contains("text/csv");
        String csv = body(export);
        assertThat(csv).contains(path).contains("RECEPTION");
        assertThat(csv).doesNotContain("/api/partners/" + other.getId() + "/");

        MvcResult accountant = mockMvc.perform(get("/api/partner/audit-logs/export")
                .header("Authorization", bearer(staffOf(root, StaffRole.ACCOUNTANT)))).andReturn();
        assertThat(accountant.getResponse().getStatus()).isEqualTo(403);
    }
}
