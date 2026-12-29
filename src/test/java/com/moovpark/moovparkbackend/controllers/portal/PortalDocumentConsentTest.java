package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The NDA screen says the agreement is recorded with its time and IP address. */
class PortalDocumentConsentTest {

    private final InvestmentRepository investments = mock(InvestmentRepository.class);
    private final InvestmentDocumentAcceptanceRepository acceptances = mock(InvestmentDocumentAcceptanceRepository.class);
    private final PortalDocumentController controller = new PortalDocumentController(
            investments, acceptances, mock(InvestmentJourneyRepository.class), new ClientIpResolver("127.0.0.0/8", ""));
    private final InvestmentDocumentAcceptance nda = document("NDA");
    private final InvestmentDocumentAcceptance terms = document("TERMS");

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("an@example.com", null));
        when(investments.findByEmail("an@example.com")).thenReturn(Optional.of(Investment.builder().id(7).build()));
        when(acceptances.findByInvestmentId(7)).thenReturn(List.of(nda, terms));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void bothDocumentsKeepTimeIpAndBrowser() {
        assertEquals(200, controller.acceptDocuments(http("203.0.113.20", "Firefox")).getStatusCode().value());

        for (var doc : List.of(nda, terms)) {
            assertTrue(doc.isAccepted());
            assertEquals("203.0.113.20", doc.getIpAddress());
            assertEquals("Firefox", doc.getUserAgent());
        }
        assertEquals(nda.getAcceptedAt(), terms.getAcceptedAt());
    }

    @Test
    void aForgedFirstHopIsNotRecorded() {
        controller.acceptDocuments(http("8.8.8.8, 203.0.113.20", "Firefox"));

        assertEquals("203.0.113.20", nda.getIpAddress());
    }

    @Test
    void aLongUserAgentStillFitsItsColumn() {
        controller.acceptDocuments(http("203.0.113.20", "x".repeat(600)));

        assertEquals(255, nda.getUserAgent().length());
    }

    @Test
    void unreadDocumentsRecordNothing() {
        terms.setViewed(false);

        assertEquals(400, controller.acceptDocuments(http("203.0.113.20", "Firefox")).getStatusCode().value());
        assertFalse(nda.isAccepted());
        assertNull(nda.getIpAddress());
    }

    @Test
    void signingTheContractRecordsTheSameEvidence() {
        var investor = Investment.builder().id(7).build();
        investor.setCurrentStage(5);
        when(investments.findByEmail("an@example.com")).thenReturn(Optional.of(investor));
        var contract = document("CONTRACT");
        when(acceptances.findByInvestmentIdAndDocumentCodeIgnoreCase(7, "CONTRACT")).thenReturn(Optional.of(contract));
        var signing = new PortalContractController(investments, acceptances, mock(InvestmentJourneyRepository.class), null, null,
                null, mock(ApplicationEventPublisher.class), null, mock(ContractTermsService.class), new ClientIpResolver("127.0.0.0/8", ""),
                mock(com.moovpark.moovparkbackend.services.signing.SignedDocumentService.class));

        signing.signContract(Map.of("signature", "data:image/png;base64,"
                        + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhWpD0wAAAABJRU5ErkJggg=="), http("8.8.8.8, 203.0.113.20", "x".repeat(600)));

        assertTrue(contract.isAccepted());
        assertEquals("203.0.113.20", contract.getIpAddress());
        assertEquals(255, contract.getUserAgent().length());
    }

    private static InvestmentDocumentAcceptance document(String code) {
        var doc = new InvestmentDocumentAcceptance();
        doc.setDocumentCode(code);
        doc.setViewed(true);
        return doc;
    }

    private static MockHttpServletRequest http(String forwardedFor, String userAgent) {
        var http = new MockHttpServletRequest();
        http.setRemoteAddr("127.0.0.1");
        http.addHeader("X-Forwarded-For", forwardedFor);
        http.addHeader("User-Agent", userAgent);
        return http;
    }
}
