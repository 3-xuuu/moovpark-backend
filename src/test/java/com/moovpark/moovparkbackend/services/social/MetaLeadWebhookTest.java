package com.moovpark.moovparkbackend.services.social;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.SocialConnection;
import com.moovpark.moovparkbackend.models.enums.SocialProvider;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.SocialConnectionRepository;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.crm.CrmMetaLeadService;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Webhook Meta có hai đường: page Moov → CRM (Phase E1), page trung tâm → phễu tenant như cũ. Test này khoá việc
 * phân nhánh, chữ ký và cô lập lỗi; map field/DB được kiểm ở {@code CrmMetaLeadIT}.
 */
class MetaLeadWebhookTest {

    private static final String CRM_PAGE = "900000000000001";
    private static final String TENANT_PAGE = "1159995027205413";
    private static final String CIPHERTEXT = "encrypted-token";
    private static final String PLAINTEXT = "EAAplain";
    private static final String SIG = "sha256=deadbeef";

    private MetaGraphClient meta;
    private SocialConnectionRepository connectionRepository;
    private PartnerRepository partnerRepository;
    private LeadService leadService;
    private TokenCipher cipher;
    private CrmMetaLeadService crmMetaLeadService;
    private MetaWebhookService service;

    @BeforeEach
    void setUp() {
        meta = mock(MetaGraphClient.class);
        connectionRepository = mock(SocialConnectionRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        leadService = mock(LeadService.class);
        cipher = mock(TokenCipher.class);
        crmMetaLeadService = mock(CrmMetaLeadService.class);
        service = new MetaWebhookService(meta, connectionRepository, partnerRepository, leadService, cipher,
                new ObjectMapper(), crmMetaLeadService);

        when(meta.verifySignature(anyString(), anyString())).thenReturn(true);
        when(cipher.decrypt(CIPHERTEXT)).thenReturn(PLAINTEXT);
    }

    @Test
    @DisplayName("Chữ ký sai: trả false, không đọc DB, không gọi Graph/CRM")
    void badSignatureRejectsBeforeAnyWork() {
        when(meta.verifySignature(anyString(), anyString())).thenReturn(false);

        boolean ok = service.handleEvent(leadgenBody(CRM_PAGE, "L1"), SIG);

        assertThat(ok).isFalse();
        verifyNoInteractions(connectionRepository, crmMetaLeadService, leadService);
        verify(meta, never()).fetchLead(anyString(), anyString());
    }

    @Test
    @DisplayName("Page lạ: 200, bỏ qua, không đụng CRM hay phễu")
    void unknownPageIsIgnoredWith200() {
        when(connectionRepository.findByPageId(TENANT_PAGE)).thenReturn(Optional.empty());
        when(crmMetaLeadService.handlesPage(TENANT_PAGE)).thenReturn(false);

        boolean ok = service.handleEvent(leadgenBody(TENANT_PAGE, "L1"), SIG);

        assertThat(ok).isTrue();
        verify(crmMetaLeadService, never()).handle(anyString(), anyString());
        verifyNoInteractions(leadService);
        verify(meta, never()).fetchLead(anyString(), anyString());
    }

    @Test
    @DisplayName("Page Moov + field leadgen: giao đúng leadgen_id cho CRM, không tra SocialConnection")
    void crmPageGoesToCrmService() {
        when(crmMetaLeadService.handlesPage(CRM_PAGE)).thenReturn(true);

        boolean ok = service.handleEvent(leadgenBody(CRM_PAGE, "LCRM-1"), SIG);

        assertThat(ok).isTrue();
        verify(crmMetaLeadService).handle(CRM_PAGE, "LCRM-1");
        verifyNoInteractions(connectionRepository, leadService);
    }

    @Test
    @DisplayName("Page Moov nhưng field khác leadgen: không gọi CRM")
    void nonLeadgenFieldOnCrmPageIsIgnored() {
        when(crmMetaLeadService.handlesPage(CRM_PAGE)).thenReturn(true);
        String body = """
                {"entry":[{"id":"%s","changes":[{"field":"feed","value":{"post_id":"x"}}]}]}
                """.formatted(CRM_PAGE);

        assertThat(service.handleEvent(body, SIG)).isTrue();

        verify(crmMetaLeadService, never()).handle(anyString(), anyString());
        verifyNoInteractions(connectionRepository, leadService);
    }

    @Test
    @DisplayName("Một lead Graph lỗi không chặn lead kế tiếp, nhưng kết quả báo failed để controller trả 500 cho Meta retry")
    void oneCrmLeadFailureDoesNotBlockTheNextButRequiresRetry() {
        when(crmMetaLeadService.handlesPage(CRM_PAGE)).thenReturn(true);
        doThrow(new IllegalStateException("Meta API error")).when(crmMetaLeadService).handle(CRM_PAGE, "BAD");
        String body = """
                {"entry":[{"id":"%1$s","changes":[
                  {"field":"leadgen","value":{"leadgen_id":"BAD"}},
                  {"field":"leadgen","value":{"leadgen_id":"GOOD"}}
                ]}]}
                """.formatted(CRM_PAGE);

        MetaWebhookService.Result result = service.handleEventResult(body, SIG);

        assertThat(result.signatureValid()).isTrue();
        assertThat(result.failedLeads()).isEqualTo(1);
        assertThat(service.handleEvent(body, SIG)).isFalse();
        verify(crmMetaLeadService, times(2)).handle(CRM_PAGE, "BAD");
        verify(crmMetaLeadService, times(2)).handle(CRM_PAGE, "GOOD");
    }

    @Test
    @DisplayName("CRM tắt/không phải page Moov: page có SocialConnection vẫn đi luồng tenant cũ")
    void tenantPageStillUsesOldFlow() {
        when(crmMetaLeadService.handlesPage(TENANT_PAGE)).thenReturn(false);
        SocialConnection conn = SocialConnection.builder()
                .id(1).partnerId(1).provider(SocialProvider.FACEBOOK).pageId(TENANT_PAGE)
                .pageAccessToken(CIPHERTEXT).subscribedFields("leadgen").build();
        when(connectionRepository.findByPageId(TENANT_PAGE)).thenReturn(Optional.of(conn));
        when(partnerRepository.findById(1)).thenReturn(Optional.empty());
        var emptyLead = new ObjectMapper().createObjectNode();
        emptyLead.putArray("field_data");
        when(meta.fetchLead(eq("LT"), anyString())).thenReturn(emptyLead);

        service.handleEvent(leadgenBody(TENANT_PAGE, "LT"), SIG);

        // Partner không còn → dừng trước submit, nhưng đã đi đúng nhánh tenant (fetch bằng token giải mã).
        verify(meta).fetchLead("LT", PLAINTEXT);
        verify(crmMetaLeadService, never()).handle(anyString(), anyString());
    }

    private static String leadgenBody(String pageId, String leadgenId) {
        return """
                {"entry":[{"id":"%s","changes":[{"field":"leadgen","value":{"leadgen_id":"%s"}}]}]}
                """.formatted(pageId, leadgenId);
    }
}
