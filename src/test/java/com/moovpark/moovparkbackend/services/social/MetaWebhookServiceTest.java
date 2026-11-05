package com.moovpark.moovparkbackend.services.social;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.SocialConnection;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.SocialProvider;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.SocialConnectionRepository;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.crm.CrmMetaLeadService;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Bao ve duong lead tu Meta chay vao pheu — khoi code nay chi thuc thi khi co lead THAT
 * tu Lead Ads, nen khong test thi lan chay dau tien la tren prod.
 *
 * <p>Chi mock {@code MetaGraphClient.fetchLead} (cu goi Graph duy nhat); phan con lai
 * chay that: parse JSON, dinh tuyen pageId -> partner, map field_data -> PublicLeadRequest.
 * Moi test doi dung mot dieu kien de biet chinh xac cho nao vo.</p>
 */
class MetaWebhookServiceTest {

    private static final String PAGE_ID = "1159995027205413";
    private static final String ROOT_SLUG = "kids-academy";
    private static final String CIPHERTEXT = "encrypted-token";
    private static final String PLAINTEXT = "EAAplain";
    private static final String SIG = "sha256=deadbeef";

    private MetaGraphClient meta;
    private SocialConnectionRepository connectionRepository;
    private PartnerRepository partnerRepository;
    private LeadService leadService;
    private TokenCipher cipher;
    private ObjectMapper objectMapper;
    private CrmMetaLeadService crmMetaLeadService;

    private MetaWebhookService service;

    @BeforeEach
    void setUp() {
        meta = mock(MetaGraphClient.class);
        connectionRepository = mock(SocialConnectionRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        leadService = mock(LeadService.class);
        cipher = mock(TokenCipher.class);
        objectMapper = new ObjectMapper();
        crmMetaLeadService = mock(CrmMetaLeadService.class);

        service = new MetaWebhookService(
                meta, connectionRepository, partnerRepository, leadService, cipher, objectMapper, crmMetaLeadService);

        when(meta.verifySignature(anyString(), anyString())).thenReturn(true);
        when(cipher.decrypt(CIPHERTEXT)).thenReturn(PLAINTEXT);
    }

    // ───────────────────────────── Chu ky & dinh tuyen ─────────────────────────────

    @Test
    void chuKySai_thiTraFalseVaKhongDocDb() {
        when(meta.verifySignature(anyString(), anyString())).thenReturn(false);

        boolean ok = service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        assertThat(ok).isFalse();
        verifyNoInteractions(connectionRepository, leadService);
    }

    @Test
    void pageChuaGanTrungTam_thiBoQuaNhungVanTra200() {
        when(connectionRepository.findByPageId(PAGE_ID)).thenReturn(Optional.empty());

        boolean ok = service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        // Tra true de Meta khong tinh la non-200 roi tat webhook ca App.
        assertThat(ok).isTrue();
        verifyNoInteractions(leadService);
    }

    @Test
    void fieldKhacLeadgen_thiKhongTaoLead() {
        givenConnection(rootConnection());
        String body = """
                {"entry":[{"id":"%s","changes":[{"field":"feed","value":{"post_id":"x"}}]}]}
                """.formatted(PAGE_ID);

        service.handleEvent(body, SIG);

        verify(meta, never()).fetchLead(anyString(), anyString());
        verifyNoInteractions(leadService);
    }

    @Test
    void motLeadLoi_thiKhongChanLeadConLai() {
        givenConnection(rootConnection());
        givenRoot();
        when(meta.fetchLead(eq("BAD"), anyString())).thenThrow(new IllegalStateException("Meta API error"));
        when(meta.fetchLead(eq("GOOD"), anyString())).thenReturn(leadJson("""
                {"field_data":[{"name":"full_name","values":["Chi Lan"]}],"form_id":"F1"}
                """));

        String body = """
                {"entry":[
                  {"id":"%1$s","changes":[{"field":"leadgen","value":{"leadgen_id":"BAD"}}]},
                  {"id":"%1$s","changes":[{"field":"leadgen","value":{"leadgen_id":"GOOD"}}]}
                ]}
                """.formatted(PAGE_ID);

        boolean ok = service.handleEvent(body, SIG);

        assertThat(ok).isTrue();
        assertThat(captureRequest().parentName()).isEqualTo("Chi Lan");
    }

    // ───────────────────────────── Map field_data ─────────────────────────────

    @Test
    void fullName_phone_email_vaoDungOTuongUng() {
        givenConnection(rootConnection());
        givenRoot();
        givenLead("""
                {"field_data":[
                  {"name":"full_name","values":["Nguyen Thi Lan"]},
                  {"name":"phone_number","values":["+84912345678"]},
                  {"name":"email","values":["lan@example.com"]}
                ],"form_id":"F1"}
                """);

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        PublicLeadRequest req = captureRequest();
        assertThat(req.parentName()).isEqualTo("Nguyen Thi Lan");
        assertThat(req.parentPhone()).isEqualTo("+84912345678");
        assertThat(req.parentEmail()).isEqualTo("lan@example.com");
    }

    @Test
    void firstNameLastName_ghepDungThuTuDuKhaiBaoNguocTrongPayload() {
        givenConnection(rootConnection());
        givenRoot();
        // Meta KHONG bao dam thu tu field_data — last_name den truoc first_name.
        givenLead("""
                {"field_data":[
                  {"name":"last_name","values":["Nguyen"]},
                  {"name":"first_name","values":["Lan"]}
                ],"form_id":"F1"}
                """);

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        assertThat(captureRequest().parentName()).isEqualTo("Lan Nguyen");
    }

    @Test
    void thieuTen_thiDungTenMacDinhChuKhongVoRangBuocNotNull() {
        givenConnection(rootConnection());
        givenRoot();
        givenLead("""
                {"field_data":[{"name":"phone_number","values":["0912345678"]}],"form_id":"F1"}
                """);

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        assertThat(captureRequest().parentName()).isEqualTo("Lead từ Facebook");
    }

    @Test
    void cauHoiVeChuongTrinh_vaoOQuanTam_conLaiXuongNote() {
        givenConnection(rootConnection());
        givenRoot();
        givenLead("""
                {"field_data":[
                  {"name":"full_name","values":["Lan"]},
                  {"name":"chuong_trinh_quan_tam","values":["Piano cho bé 5 tuổi"]},
                  {"name":"tuoi_cua_con","values":["5"]}
                ],"form_id":"F77","campaign_name":"Summer 2026"}
                """);

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        PublicLeadRequest req = captureRequest();
        // interests la cau TRA LOI cua phu huynh, khong phai ten campaign quang cao.
        assertThat(req.interests()).isEqualTo("Piano cho bé 5 tuổi");
        assertThat(req.note())
                .contains("form F77")
                .contains("campaign Summer 2026")
                .contains("tuoi_cua_con: 5");
    }

    @Test
    void giaTriQuaDaiBiCatVeTranCotChuKhongDeVoDb() {
        givenConnection(rootConnection());
        givenRoot();
        String longValue = "x".repeat(400);
        givenLead("""
                {"field_data":[
                  {"name":"full_name","values":["Lan"]},
                  {"name":"course","values":["%s"]}
                ],"form_id":"F1"}
                """.formatted(longValue));

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        // Webhook goi submitFromWebhook truc tiep nen KHONG co @Valid do lung — tran phai tu ap.
        assertThat(captureRequest().interests()).hasSize(255);
    }

    // ───────────────────────────── Nguon & phan nhanh ─────────────────────────────

    @Test
    void platformIg_thiNguonLaInstagramDuConnectionChuaLuuIgAccount() {
        SocialConnection conn = rootConnection();
        conn.setIgAccountId(null); // Page noi IG SAU khi ket noi -> cot van null
        givenConnection(conn);
        givenRoot();
        givenLead("""
                {"field_data":[{"name":"full_name","values":["Lan"]}],"form_id":"F1","platform":"ig"}
                """);

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        assertThat(captureRequest().source()).isEqualTo(LeadSource.INSTAGRAM.name());
    }

    @Test
    void khongCoPlatform_thiNguonLaFanpage() {
        givenConnection(rootConnection());
        givenRoot();
        givenLead("""
                {"field_data":[{"name":"full_name","values":["Lan"]}],"form_id":"F1"}
                """);

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        assertThat(captureRequest().source()).isEqualTo(LeadSource.FANPAGE.name());
    }

    @Test
    void pageGanChiNhanh_thiSubmitTheoSlugRootVaBranchIdCuaChiNhanh() {
        SocialConnection conn = rootConnection();
        conn.setPartnerId(9); // chi nhanh
        givenConnection(conn);

        Partner branch = new Partner();
        branch.setId(9);
        branch.setParentId(1);
        branch.setSlug("branch-slug");
        Partner root = new Partner();
        root.setId(1);
        root.setSlug(ROOT_SLUG);
        when(partnerRepository.findById(9)).thenReturn(Optional.of(branch));
        when(partnerRepository.findById(1)).thenReturn(Optional.of(root));

        givenLead("""
                {"field_data":[{"name":"full_name","values":["Lan"]}],"form_id":"F1"}
                """);

        service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        ArgumentCaptor<String> slug = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<PublicLeadRequest> req = ArgumentCaptor.forClass(PublicLeadRequest.class);
        verify(leadService).submitFromWebhook(slug.capture(), req.capture());
        // submitFromWebhook nhan slug ROOT + branchId; dua slug chi nhanh vao la lead ve sai node.
        assertThat(slug.getValue()).isEqualTo(ROOT_SLUG);
        assertThat(req.getValue().branchId()).isEqualTo(9);
    }

    @Test
    void partnerCuaConnectionKhongConTonTai_thiBoQuaChuKhongNem() {
        givenConnection(rootConnection());
        when(partnerRepository.findById(1)).thenReturn(Optional.empty());
        givenLead("""
                {"field_data":[{"name":"full_name","values":["Lan"]}],"form_id":"F1"}
                """);

        boolean ok = service.handleEvent(leadgenBody(PAGE_ID, "L1"), SIG);

        assertThat(ok).isTrue();
        verifyNoInteractions(leadService);
    }

    // ───────────────────────────── GET verify challenge ─────────────────────────────

    @Test
    void verifyChallenge_dungTokenThiEchoLaiChallenge() {
        when(meta.verifyToken()).thenReturn("secret-token");

        assertThat(service.verifyChallenge("subscribe", "secret-token", "12345")).isEqualTo("12345");
    }

    @Test
    void verifyChallenge_saiTokenHoacSaiModeThiTraNull() {
        when(meta.verifyToken()).thenReturn("secret-token");

        assertThat(service.verifyChallenge("subscribe", "wrong", "12345")).isNull();
        assertThat(service.verifyChallenge("unsubscribe", "secret-token", "12345")).isNull();
        assertThat(service.verifyChallenge("subscribe", null, "12345")).isNull();
    }

    // ───────────────────────────── Helpers ─────────────────────────────

    private SocialConnection rootConnection() {
        return SocialConnection.builder()
                .id(1)
                .partnerId(1)
                .provider(SocialProvider.FACEBOOK)
                .pageId(PAGE_ID)
                .pageName("Moov Park")
                .pageAccessToken(CIPHERTEXT)
                .subscribedFields("leadgen")
                .build();
    }

    private void givenConnection(SocialConnection conn) {
        when(connectionRepository.findByPageId(PAGE_ID)).thenReturn(Optional.of(conn));
    }

    private void givenRoot() {
        Partner root = new Partner();
        root.setId(1);
        root.setSlug(ROOT_SLUG);
        when(partnerRepository.findById(1)).thenReturn(Optional.of(root));
    }

    private void givenLead(String json) {
        when(meta.fetchLead(anyString(), anyString())).thenReturn(leadJson(json));
    }

    private JsonNode leadJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String leadgenBody(String pageId, String leadgenId) {
        return """
                {"entry":[{"id":"%s","changes":[{"field":"leadgen","value":{"leadgen_id":"%s"}}]}]}
                """.formatted(pageId, leadgenId);
    }

    private PublicLeadRequest captureRequest() {
        ArgumentCaptor<PublicLeadRequest> captor = ArgumentCaptor.forClass(PublicLeadRequest.class);
        verify(leadService).submitFromWebhook(eq(ROOT_SLUG), captor.capture());
        return captor.getValue();
    }
}
