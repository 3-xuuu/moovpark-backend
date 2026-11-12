package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class PublicLeadControllerTest {

    private final LeadService service = mock(LeadService.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final PublicLeadController controller = new PublicLeadController(
            service, rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""), mock(PartnerRepository.class),
            new ObjectMapper(), mock(Validator.class));

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquireForm(anyString(), eq("moov"))).thenReturn(true);
        when(rateLimiter.tryAcquireTenantTotal("moov")).thenReturn(true);
    }

    @Test
    void tenantWideLimitIsChargedOnlyAfterVerification() {
        when(rateLimiter.tryAcquireTenantTotal("moov")).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.submit(http(), "moov", request("", "token")));

        verify(botVerification).verify("token", "tenant_lead", "school.example.com", "203.0.113.20");
        verifyNoInteractions(service);
    }

    @Test
    void badVerificationNeverChargesTheTenantWideLimit() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "tenant_lead", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class, () -> controller.submit(http(), "moov", request("", "bad")));

        verify(rateLimiter, never()).tryAcquireTenantTotal(anyString());
    }

    @Test
    void honeypotReturnsSuccessWithoutVerificationOrLead() {
        var response = controller.submit(http(), "moov", request("bot-filled", "token"));

        assertEquals(200, response.getStatusCode().value());
        verifyNoInteractions(botVerification, service);
    }

    @Test
    void rateLimitStopsVerificationAndLead() {
        when(rateLimiter.tryAcquireForm(anyString(), eq("moov"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.submit(http(), "moov", request("", "token")));

        verifyNoInteractions(botVerification, service);
    }

    @Test
    void failedVerificationCreatesNoLead() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "tenant_lead", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class,
                () -> controller.submit(http(), "moov", request("", "bad")));

        verifyNoInteractions(service);
    }

    @Test
    void verifiedRequestCreatesLeadOnCustomDomain() {
        var req = request("", "token");

        var response = controller.submit(http(), "moov", req);

        assertEquals(200, response.getStatusCode().value());
        verify(botVerification).verify("token", "tenant_lead", "school.example.com", "203.0.113.20");
        verify(service).submitPublic("moov", req);
    }

    private static PublicLeadRequest request(String website, String token) {
        return PublicLeadRequest.builder().parentName("An").parentPhone("0900000000")
                .website(website).botToken(token).build();
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://school.example.com");
        return request;
    }
}
