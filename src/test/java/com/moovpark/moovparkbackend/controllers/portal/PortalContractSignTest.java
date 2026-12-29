package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.signing.SignedDocumentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PortalContractSignTest {

    /** PNG 1×1 hợp lệ. */
    private static final String PNG = "data:image/png;base64,"
            + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhWpD0wAAAABJRU5ErkJggg==";

    private final InvestmentRepository investments = mock(InvestmentRepository.class);
    private final InvestmentDocumentAcceptanceRepository acceptances = mock(InvestmentDocumentAcceptanceRepository.class);
    private final Investment investor = Investment.builder().id(7).build();
    private final PortalContractController controller = new PortalContractController(investments, acceptances,
            mock(InvestmentJourneyRepository.class), null, null, null, mock(ApplicationEventPublisher.class), null,
            mock(ContractTermsService.class), new ClientIpResolver("127.0.0.0/8", ""), mock(SignedDocumentService.class));

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("an@example.com", null, List.of()));
        investor.setCurrentStage(5);
        when(investments.findByEmail("an@example.com")).thenReturn(Optional.of(investor));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private int sign(String signature) {
        return controller.signContract(Map.of("signature", signature), new MockHttpServletRequest())
                .getStatusCode().value();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-an-image", "data:image/png;base64,AA==", "data:image/png;base64,bm90IGFuIGltYWdl",
            "https://example.com/signature.png"})
    void onlyARealImageIsAccepted(String signature) {
        assertEquals(400, sign(signature));
        verify(acceptances, never()).save(any());
    }

    @Test
    void aDrawnImageIsAccepted() {
        assertEquals(200, sign(PNG));
        verify(acceptances).save(any());
    }

    @Test
    void theRecordedSignatureStaysOnceCountersigned() {
        var contract = new InvestmentDocumentAcceptance();
        contract.setDocumentCode("CONTRACT");
        contract.setSignatureImage("original");
        contract.setIpAddress("203.0.113.20");
        when(acceptances.findByInvestmentIdAndDocumentCodeIgnoreCase(7, "CONTRACT")).thenReturn(Optional.of(contract));
        investor.setCountersignedAt(LocalDateTime.now());

        assertEquals(409, sign(PNG));
        assertEquals("original", contract.getSignatureImage());
        assertEquals("203.0.113.20", contract.getIpAddress());
        verify(acceptances, never()).save(any());
    }
}
