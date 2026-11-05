package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.services.social.MetaWebhookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tắt mặc định: webhook page Moov không được đụng DB/Graph CRM, cờ tính năng tắt. */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.crm.meta.enabled=false",
        "app.crm.meta.page-id=" + CrmMetaLeadFeatureOffIT.PAGE_ID,
        "app.crm.meta.page-token=unused"
})
class CrmMetaLeadFeatureOffIT {

    static final String PAGE_ID = "900000000000777";

    @MockBean MetaGraphClient meta;
    @Autowired CrmMetaService metaService;
    @Autowired CrmMetaLeadService leadService;
    @Autowired MetaWebhookService webhookService;
    @Autowired CrmContactRepository contacts;

    @BeforeEach
    void signatureLooksValidButFeatureIsOff() {
        when(meta.verifySignature(anyString(), anyString())).thenReturn(true);
    }

    @Test
    @DisplayName("app.crm.meta.enabled=false: feature metaLeads tắt, handlesPage=false, service bỏ qua")
    void featureAndHandlerAreOff() {
        assertFalse(metaService.config().features().get("metaLeads"));
        assertFalse(leadService.enabled());
        assertFalse(leadService.handlesPage(PAGE_ID));

        assertEquals(CrmMetaLeadService.Outcome.IGNORED, leadService.handle(PAGE_ID, "L-OFF"));
        verify(meta, never()).fetchLead(anyString(), anyString());
    }

    @Test
    @DisplayName("Tắt cờ: webhook page Moov trả 200 nhưng không tạo khách CRM")
    void webhookDoesNotCreateCrmContact() {
        long before = contacts.count();
        String body = """
                {"entry":[{"id":"%s","changes":[{"field":"leadgen","value":{"leadgen_id":"L-OFF"}}]}]}
                """.formatted(PAGE_ID);

        assertTrue(webhookService.handleEvent(body, "sha256=whatever"));

        assertEquals(before, contacts.count());
        verify(meta, never()).fetchLead(anyString(), anyString());
    }
}
