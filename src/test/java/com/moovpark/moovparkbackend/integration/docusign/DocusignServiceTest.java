package com.moovpark.moovparkbackend.integration.docusign;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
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

import static org.junit.jupiter.api.Assertions.*;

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
    void downloadMapsUpstreamFailureToBadGatewayNotInternalError() throws Exception {
        DocusignService service = new DocusignService(null, null, null, null, null, null);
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
        ReflectionTestUtils.setField(service, "http", RestClient.builder()
                .requestFactory((uri, method) -> { throw new IOException("upstream down"); }).build());
        Investment investment = new Investment();
        investment.setDocusignEnvelopeId("env-1");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.download(investment));
        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
    }
}
