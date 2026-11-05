package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Phase L bật: CrmAssignmentService đã báo LEAD_ASSIGNED; CrmMetaLeadService không được báo thêm lần hai. */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.crm.scope-enabled=true",
        "app.crm.leads.enabled=true",
        "app.crm.leads.job-delay-ms=86400000",
        "app.crm.leads.stale-cron=-",
        "app.crm.meta.enabled=true",
        "app.crm.meta.page-id=" + CrmMetaLeadPhaseLIT.PAGE_ID,
        "app.crm.meta.page-token=" + CrmMetaLeadPhaseLIT.PAGE_TOKEN
})
class CrmMetaLeadPhaseLIT extends CrmScopeTestSupport {

    static final String PAGE_ID = "900000000000002";
    static final String PAGE_TOKEN = "EAA-test-phase-l-token";

    @MockBean MetaGraphClient meta;
    @Autowired CrmMetaLeadService metaLeadService;
    @Autowired CrmContactRepository contacts;
    @Autowired ObjectMapper objectMapper;

    @BeforeEach
    void configured() {
        when(meta.isConfigured()).thenReturn(true);
    }

    @Test
    @DisplayName("Phase L bật: lead mới có đúng 1 LEAD_ASSIGNED, không kèm LEAD_CREATED trùng nghĩa")
    void phaseLRoutingDoesNotDoubleNotify() throws Exception {
        User sales = user("phase-l-sales", UserRole.SYSTEM_SALES);
        territory(sales, "BV", UserRole.SYSTEM_SALES, false);
        String email = "phase-l-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String leadgen = "PL" + UUID.randomUUID().toString().substring(0, 8);
        when(meta.fetchLead(eq(leadgen), eq(PAGE_TOKEN))).thenReturn(objectMapper.readTree("""
                {"field_data":[
                  {"name":"full_name","values":["Khách Phase L"]},
                  {"name":"email","values":["%s"]},
                  {"name":"country","values":["BV"]}
                ],"form_id":"F-PL"}
                """.formatted(email)));

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, metaLeadService.handle(PAGE_ID, leadgen));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertEquals(sales.getId(), c.getOwnerUserId());
        assertNotNull(c.getAssignmentStatus());
        assertEquals(1, countNotifications(c.getId(), "LEAD_ASSIGNED"));
        assertEquals(0, countNotifications(c.getId(), "LEAD_CREATED"));
    }

    private long countNotifications(Integer contactId, String type) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM crm_notifications WHERE contact_id = ? AND type = ?",
                Long.class, contactId, type);
        return count == null ? 0 : count;
    }
}
