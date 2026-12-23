package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.PartnerRegistrationRequest;
import com.moovpark.moovparkbackend.dto.response.portal.PartnerRegistrationResponse.CatalogDownload;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.BotVerificationUnavailableException;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.impl.PasswordGeneratorServiceImpl;
import com.moovpark.moovparkbackend.services.portal.SalesAssignmentService;
import com.moovpark.moovparkbackend.services.portal.FranchiseCatalogService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Turnstile on the public partner registration (/moovpark-licensing, /moovos-franchise forms). */
class PortalRegistrationControllerTest {

    private final InvestmentRepository investments = mock(InvestmentRepository.class);
    private final EmailService emailService = mock(EmailService.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final FranchiseCatalogService catalogs = mock(FranchiseCatalogService.class);
    private final PortalRegistrationController controller = new PortalRegistrationController(
            investments, mock(PasswordEncoder.class), emailService, mock(ApplicationEventPublisher.class),
            mock(SalesAssignmentService.class), mock(AffiliateService.class),
            botVerification, new ClientIpResolver("127.0.0.0/8", ""), catalogs,
            new PasswordGeneratorServiceImpl());

    @Test
    void failedVerificationCreatesNoAccountAndSendsNoEmail() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "partner_registration", "www.moovpark.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class, () -> controller.register(request("bad"), http()));

        verifyNoInteractions(investments, emailService);
    }

    @Test
    void providerOutageIsNotTurnedIntoA500() {
        doThrow(new BotVerificationUnavailableException()).when(botVerification)
                .verify(anyString(), eq("partner_registration"), anyString(), anyString());

        assertThrows(BotVerificationUnavailableException.class, () -> controller.register(request("token"), http()));

        verifyNoInteractions(investments, emailService);
    }

    @Test
    void verifiedRequestRegisters() {
        when(investments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.register(request("token"), http());

        assertEquals(200, response.getStatusCode().value());
        verify(botVerification).verify("token", "partner_registration", "www.moovpark.com", "203.0.113.20");
        verify(investments).save(any());
    }

    @Test
    void returningVisitorGetsTheDocumentsAgainWithoutASecondAccount() {
        var download = new CatalogDownload("policy", "/portal/catalogs/policy?token=t");
        when(investments.existsByEmail("an@example.com")).thenReturn(true);
        when(catalogs.issueDownloads(0, "MOOVPARK_LICENSING", "vi")).thenReturn(List.of(download));
        var http = http();
        http.setParameter("catalogLang", "vi");

        var response = controller.register(request("token"), http);

        assertEquals(400, response.getStatusCode().value());
        assertFalse(response.getBody().success());
        assertNull(response.getBody().registrationId());
        assertEquals(List.of(download), response.getBody().catalogDownloads());
        verify(investments, never()).save(any());
        verifyNoInteractions(emailService);
    }

    private static PartnerRegistrationRequest request(String token) {
        return new PartnerRegistrationRequest("An Nguyen", "an@example.com", "0900000000", null,
                "MOOVPARK_LICENSING", "HAS_SITE", "VN", null, null, null, token);
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://www.moovpark.com");
        return request;
    }
}
