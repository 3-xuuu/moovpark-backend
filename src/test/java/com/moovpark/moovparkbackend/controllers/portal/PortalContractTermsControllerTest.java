package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.controllers.portal.PortalContractTermsController.TermsRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.docusign.DocusignService;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PortalContractTermsControllerTest {

    private final InvestmentRepository investments = mock(InvestmentRepository.class);
    private final InvestmentDocumentAcceptanceRepository acceptances = mock(InvestmentDocumentAcceptanceRepository.class);
    private final ContractTermsService terms = mock(ContractTermsService.class);
    private final DocusignService docusign = mock(DocusignService.class);
    private final PortalContractTermsController controller = new PortalContractTermsController(investments, acceptances, terms, docusign);
    private final Investment investor = Investment.builder().id(7).registeredAddress("Old").contractTerms("{}").build();

    @BeforeEach
    void signedIn() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("an@example.com", null, List.of()));
        when(investments.findByEmail("an@example.com")).thenReturn(Optional.of(investor));
        when(acceptances.findByInvestmentIdAndDocumentCodeIgnoreCase(7, "CONTRACT")).thenReturn(Optional.empty());
        when(terms.version(any(), any())).thenReturn("v2");
        when(terms.readiness(any(), any())).thenReturn(new ContractTermsService.Readiness(true, List.of(), false));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aNewModelDropsTheUnsignedCopyBecauseTheFeeChanges() {
        controller.update(new TermsRequest(null, null, "RESORT"), "vi");

        assertEquals("RESORT", investor.getCenterModel());
        assertNull(investor.getContractTerms());
        verify(docusign).withdraw(investor);
        verify(investments).save(investor);
    }

    @Test
    void aNewAddressDropsTheUnsignedCopy() {
        controller.update(new TermsRequest(" New ", null, null), "vi");

        assertEquals("New", investor.getRegisteredAddress());
        assertNull(investor.getContractTerms());
        verify(investments).save(investor);
    }

    @Test
    void savingTheSameAddressKeepsTheCopyAlreadySent() {
        controller.update(new TermsRequest("Old", null, null), "vi");

        assertEquals("{}", investor.getContractTerms());
        verify(investments, never()).save(any());
    }

    @Test
    void anEnvelopeThatCannotBeWithdrawnKeepsTheOldAddress() {
        doThrow(new BusinessException("signed meanwhile")).when(docusign).withdraw(investor);

        assertThrows(BusinessException.class, () -> controller.update(new TermsRequest("New", null, null), "vi"));
        assertEquals("Old", investor.getRegisteredAddress());
        assertEquals("{}", investor.getContractTerms());
    }

    @Test
    void readingCountsOnlyForTheVersionThatWasRead() {
        assertFalse(controller.read(new PortalContractTermsController.ReadRequest("v1"), "vi").read());
        assertTrue(controller.read(new PortalContractTermsController.ReadRequest("v2"), "vi").read());
    }

    @Test
    void aSignedContractCannotBeChanged() {
        investor.setDocusignEnvelopeId("env");
        investor.setDocusignInvestorSignedAt(LocalDateTime.now());

        assertThrows(BusinessException.class, () -> controller.update(new TermsRequest("New", "New", null), "vi"));
        assertEquals("Old", investor.getRegisteredAddress());
        assertEquals("{}", investor.getContractTerms());
    }
}
