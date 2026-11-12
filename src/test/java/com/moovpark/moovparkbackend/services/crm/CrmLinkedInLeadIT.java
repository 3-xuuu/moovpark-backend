package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.integration.linkedin.LinkedInGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** LinkedIn Lead Gen: payload trực tiếp → khách nguồn LINKEDIN_LEAD, chống trùng, thiếu email bị bỏ qua. */
@SpringBootTest(properties = {"app.crm.linkedin.enabled=true", "app.crm.reminders.enabled=false"})
@ActiveProfiles("test")
class CrmLinkedInLeadIT extends CrmScopeTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @MockBean LinkedInGateway gateway;
    @Autowired CrmLinkedInLeadService service;

    private CrmLinkedInLeadService.Outcome receive(String json) throws Exception {
        return service.handle(JSON.readTree(json));
    }

    private static String lead(String id, String email) {
        return "{\"leadId\":\"" + id + "\",\"formId\":\"form-1\",\"email\":\"" + email
                + "\",\"firstName\":\"Lan\",\"lastName\":\"Nguyen\",\"companyName\":\"Sao Mai\",\"phone\":\"0901234567\"}";
    }

    @Test
    @DisplayName("Lead có email tạo khách LINKEDIN_LEAD, lưu source_note; gửi lại cùng lead id là DUPLICATE")
    void appliesAndDedupes() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        String id = "li-" + uid();
        String email = "li-" + uid() + "@example.com";

        assertEquals(CrmLinkedInLeadService.Outcome.APPLIED, receive(lead(id, email)));
        CrmContact c = contactRepository.findByEmail(email).orElseThrow();
        assertEquals(CrmSource.LINKEDIN_LEAD, c.getSource());
        assertTrue(c.getSourceNote().contains(id));

        assertEquals(CrmLinkedInLeadService.Outcome.DUPLICATE, receive(lead(id, email)));
        assertEquals(1L, contactRepository.findAll().stream().filter(x -> email.equals(x.getEmail())).count());
    }

    @Test
    @DisplayName("Thiếu email: bỏ qua, không tạo khách")
    void ignoresMissingEmail() throws Exception {
        long before = contactRepository.count();
        assertEquals(CrmLinkedInLeadService.Outcome.IGNORED,
                receive("{\"leadId\":\"li-" + uid() + "\",\"formId\":\"form-1\",\"firstName\":\"Lan\"}"));
        assertEquals(before, contactRepository.count());
    }
}
