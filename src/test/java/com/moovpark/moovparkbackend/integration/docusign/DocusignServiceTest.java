package com.moovpark.moovparkbackend.integration.docusign;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.lang.reflect.Method;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class DocusignServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void investorIdentityTabsAreEditableAndPositionedAboveTemplateLines() throws Exception {
        DocusignService service = new DocusignService(null, null, null, null, null, null);
        Method signerMethod = DocusignService.class.getDeclaredMethod(
                "signer", String.class, String.class, String.class, String.class,
                String.class, ContractTermsService.SignatureBlock.class, String.class);
        signerMethod.setAccessible(true);
        var block = new ContractTermsService.SignatureBlock(spot(200), spot(220), spot(240), spot(260));

        Map<String, Object> signer = (Map<String, Object>) signerMethod.invoke(
                service, "1", "1", "Nguyen Van A", "investor@example.com", "investment-1", block, "Dai dien phap luat");
        Map<String, Object> tabs = (Map<String, Object>) signer.get("tabs");

        assertFalse(tabs.containsKey("fullNameTabs"));
        List<Map<String, Object>> textTabs = (List<Map<String, Object>>) tabs.get("textTabs");
        assertEquals(2, textTabs.size());
        assertEquals("Investor full name", textTabs.get(0).get("tabLabel"));
        assertEquals("Nguyen Van A", textTabs.get(0).get("value"));
        assertEquals("false", textTabs.get(0).get("locked"));
        assertEquals("208", textTabs.get(0).get("yPosition"));
        assertEquals("Investor title", textTabs.get(1).get("tabLabel"));
        assertEquals("false", textTabs.get(1).get("locked"));
        assertEquals("228", textTabs.get(1).get("yPosition"));

        List<Map<String, Object>> dateTabs = (List<Map<String, Object>>) tabs.get("dateSignedTabs");
        assertEquals("251", dateTabs.get(0).get("yPosition"));
        assertEquals("dd/MM/yyyy", dateTabs.get(0).get("dateFormat"));
        assertEquals("4", dateTabs.get(0).get("pageNumber"));
    }

    private static ContractTermsService.Spot spot(float y) {
        return new ContractTermsService.Spot(4, 100, y, 792);
    }

    @Test
    void anUnsignedEnvelopeWithTheOldTemplateIsReplacedAndVoided() throws Exception {
        var investments = mock(InvestmentRepository.class);
        var terms = mock(ContractTermsService.class);
        DocusignService service = configured(new DocusignService(investments, null, null, null, new ObjectMapper(), terms));
        MockRestServiceServer docusign = fake(service);
        ReflectionTestUtils.setField(service, "returnUrl", "https://portal.example/dashboard");
        var filled = new ContractTermsService.Terms("franchise_agreement_vi", "vi", Map.of("representativeTitle", "Giam doc"));
        var block = new ContractTermsService.SignatureBlock(spot(200), spot(220), spot(240), spot(260));
        when(terms.freeze(any(), eq("vi"))).thenReturn(filled);
        when(terms.render(filled)).thenReturn("filled contract".getBytes());
        when(terms.signatureBlocks(any(), eq("vi"))).thenReturn(List.of(block, block));

        docusign.expect(requestTo(containsString("/oauth/token"))).andRespond(withSuccess("{\"access_token\":\"t\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/old"))).andExpect(method(HttpMethod.GET)).andRespond(withSuccess("{\"status\":\"sent\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/old/recipients"))).andRespond(withSuccess("{\"signers\":[]}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes"))).andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString(Base64.getEncoder().encodeToString("filled contract".getBytes()))))
                .andRespond(withSuccess("{\"envelopeId\":\"new\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/old"))).andExpect(method(HttpMethod.PUT))
                .andExpect(content().string(containsString("voided"))).andRespond(withServerError());
        docusign.expect(requestTo(endsWith("/envelopes/new/views/recipient"))).andRespond(withSuccess("{\"url\":\"https://sign.example\"}", MediaType.APPLICATION_JSON));
        Investment investment = Investment.builder().id(7).email("an@example.com").legalRepresentative("An").docusignEnvelopeId("old").build();

        var status = service.start(investment, "vi");

        docusign.verify();
        assertEquals("new", status.envelopeId());
        assertEquals("https://sign.example", status.signingUrl());
    }

    @Test
    void aDeclinedEnvelopeCanBeSignedAgainEvenIfTheInvestorHadSigned() throws Exception {
        var terms = mock(ContractTermsService.class);
        DocusignService service = configured(new DocusignService(mock(InvestmentRepository.class), null, null, null, new ObjectMapper(), terms));
        MockRestServiceServer docusign = fake(service);
        when(terms.freeze(any(), any())).thenThrow(new BusinessException("reissue reached"));
        docusign.expect(requestTo(containsString("/oauth/token"))).andRespond(withSuccess("{\"access_token\":\"t\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/old"))).andRespond(withSuccess("{\"status\":\"declined\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/recipients"))).andRespond(withSuccess("{\"signers\":[{\"recipientId\":\"1\",\"status\":\"completed\"}]}", MediaType.APPLICATION_JSON));
        Investment i = Investment.builder().id(7).docusignEnvelopeId("old").docusignStatus("sent").contractTerms("{}")
                .docusignInvestorSignedAt(java.time.LocalDateTime.now()).build();

        assertEquals("reissue reached", assertThrows(BusinessException.class, () -> service.start(i, "vi")).getMessage());
        assertNull(i.getDocusignInvestorSignedAt());
        assertNull(i.getContractTerms());
    }

    @Test
    void withdrawVoidsAnUnsignedEnvelopeAndRefusesASignedOne() throws Exception {
        DocusignService service = configured(new DocusignService(mock(InvestmentRepository.class), null, null, null, new ObjectMapper(), null));
        MockRestServiceServer docusign = fake(service);
        docusign.expect(requestTo(containsString("/oauth/token"))).andRespond(withSuccess("{\"access_token\":\"t\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/a"))).andRespond(withSuccess("{\"status\":\"sent\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/recipients"))).andRespond(withSuccess("{\"signers\":[]}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/a"))).andExpect(method(HttpMethod.PUT)).andRespond(withSuccess());
        docusign.expect(requestTo(containsString("/oauth/token"))).andRespond(withSuccess("{\"access_token\":\"t\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/b"))).andRespond(withSuccess("{\"status\":\"sent\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/recipients"))).andRespond(withSuccess("{\"signers\":[{\"recipientId\":\"1\",\"status\":\"completed\"}]}", MediaType.APPLICATION_JSON));

        Investment unsigned = Investment.builder().id(7).docusignEnvelopeId("a").docusignStatus("sent").build();
        service.withdraw(unsigned);
        assertNull(unsigned.getDocusignEnvelopeId());

        Investment signed = Investment.builder().id(8).docusignEnvelopeId("b").docusignStatus("sent").build();
        assertThrows(BusinessException.class, () -> service.withdraw(signed));
        assertEquals("b", signed.getDocusignEnvelopeId());
        docusign.verify();
    }

    private static MockRestServiceServer fake(DocusignService service) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ReflectionTestUtils.setField(service, "http", builder.build());
        return server;
    }

    @Test
    void anEnvelopeFromAnotherDocuSignAccountCountsAsVoided() throws Exception {
        DocusignService service = configured(new DocusignService(mock(InvestmentRepository.class), null, null, null, new ObjectMapper(), null));
        MockRestServiceServer docusign = fake(service);
        docusign.expect(requestTo(containsString("/oauth/token"))).andRespond(withSuccess("{\"access_token\":\"t\"}", MediaType.APPLICATION_JSON));
        docusign.expect(requestTo(endsWith("/envelopes/demo"))).andRespond(org.springframework.test.web.client.response.MockRestResponseCreators
                .withBadRequest().body("{\"errorCode\":\"ENVELOPE_DOES_NOT_EXIST\"}").contentType(MediaType.APPLICATION_JSON));
        Investment investment = Investment.builder().id(7).docusignEnvelopeId("demo").docusignStatus("sent").build();

        service.withdraw(investment);

        docusign.verify();
        assertEquals(null, investment.getDocusignEnvelopeId());
    }

    @Test
    void downloadMapsUpstreamFailureToBadGatewayNotInternalError() throws Exception {
        DocusignService service = new DocusignService(null, null, null, null, null, null);
        configured(service);
        ReflectionTestUtils.setField(service, "http", RestClient.builder()
                .requestFactory((uri, method) -> { throw new IOException("upstream down"); }).build());
        Investment investment = new Investment();
        investment.setDocusignEnvelopeId("env-1");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.download(investment));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }

    private static DocusignService configured(DocusignService service) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        KeyPair pair = gen.generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----";
        ReflectionTestUtils.setField(service, "enabled", true);
        for (String f : new String[]{"integrationKey", "userId", "accountId", "moovparkSignerName",
                "moovparkSignerEmail", "webhookUrl", "webhookHmacSecret"}) {
            ReflectionTestUtils.setField(service, f, "x");
        }
        ReflectionTestUtils.setField(service, "privateKeyPem", pem);
        ReflectionTestUtils.setField(service, "oauthHost", "docusign.invalid");
        ReflectionTestUtils.setField(service, "apiBaseUrl", "https://docusign.invalid/restapi");
        return service;
    }
}
