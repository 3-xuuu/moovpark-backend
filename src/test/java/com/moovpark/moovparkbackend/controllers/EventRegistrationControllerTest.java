package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.PublicRegistrationRequest;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.BotVerificationUnavailableException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.services.EventRegistrationService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EventRegistrationControllerTest {

    private final EventRegistrationService service = mock(EventRegistrationService.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final PublicIntakeDeduplicationService deduplication = mock(PublicIntakeDeduplicationService.class);
    private final EventRegistrationController controller =
            new EventRegistrationController(service, rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""), deduplication);

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("event_register"))).thenReturn(true);
        when(deduplication.claim(eq("event_register"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fp", true));
    }

    @Test
    void duplicateRegistrationReturnsSuccessWithoutAnotherRecord() {
        when(deduplication.claim(eq("event_register"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fp", false));

        var response = controller.submitRegistration(http(), 12, request("token"));

        assertEquals(201, response.getStatusCode().value());
        verifyNoInteractions(service);
    }

    @Test
    void failedSaveReleasesFingerprintForRetry() {
        when(service.submitRegistration(any())).thenThrow(new IllegalStateException("event full"));

        assertThrows(IllegalStateException.class, () -> controller.submitRegistration(http(), 12, request("token")));

        verify(deduplication).release(new PublicIntakeDeduplicationService.Claim("fp", true));
    }

    @Test
    void rateLimitStopsVerificationAndRegistration() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("event_register"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.submitRegistration(http(), 12, request("token")));

        verifyNoInteractions(botVerification, service);
    }

    @Test
    void failedVerificationRegistersNothing() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "event_register", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class,
                () -> controller.submitRegistration(http(), 12, request("bad")));

        verifyNoInteractions(service);
    }

    @Test
    void providerOutageRegistersNothing() {
        doThrow(new BotVerificationUnavailableException()).when(botVerification)
                .verify(anyString(), eq("event_register"), anyString(), anyString());

        assertThrows(BotVerificationUnavailableException.class,
                () -> controller.submitRegistration(http(), 12, request("token")));

        verifyNoInteractions(service);
    }

    @Test
    void verifiedRequestBindsOnlyAllowedFieldsAndTakesEventIdFromUrl() {
        var saved = new EventRegistration();
        saved.setId(5);
        saved.setStatus("PENDING");
        when(service.submitRegistration(any())).thenReturn(saved);

        var response = controller.submitRegistration(http(), 12, request("token"));

        assertEquals(201, response.getStatusCode().value());
        verify(botVerification).verify("token", "event_register", "school.example.com", "203.0.113.20");
        ArgumentCaptor<EventRegistration> captured = ArgumentCaptor.forClass(EventRegistration.class);
        verify(service).submitRegistration(captured.capture());
        assertEquals(12, captured.getValue().getEventId());
        assertEquals("An", captured.getValue().getCustomerName());
        assertEquals("PENDING", captured.getValue().getStatus());
        assertNull(captured.getValue().getTicketCode());
    }

    private static PublicRegistrationRequest request(String token) {
        return new PublicRegistrationRequest("An", "0900000000", null, 2, null, token);
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://school.example.com");
        return request;
    }
}
