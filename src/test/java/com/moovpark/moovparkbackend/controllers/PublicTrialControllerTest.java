package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AdmissionRequests.PublicTrialBookingRequest;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.BotVerificationUnavailableException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.PublicWebsitePolicy;
import com.moovpark.moovparkbackend.services.TrialService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class PublicTrialControllerTest {

    private final TrialService trialService = mock(TrialService.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final PublicTrialController controller = new PublicTrialController(
            trialService, mock(PublicWebsitePolicy.class), rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""));

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquireForm(anyString(), eq("moov"))).thenReturn(true);
        when(rateLimiter.tryAcquireTenantTotal("moov")).thenReturn(true);
    }

    @Test
    void badVerificationNeverChargesTheTenantWideLimit() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "trial_booking", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class, () -> controller.book(http(), "moov", request("", "bad")));

        verify(rateLimiter, never()).tryAcquireTenantTotal(anyString());
    }

    @Test
    void honeypotReturnsSuccessWithoutVerificationOrBooking() {
        var response = controller.book(http(), "moov", request("bot-filled", "token"));

        assertEquals(200, response.getStatusCode().value());
        verifyNoInteractions(botVerification, trialService);
    }

    @Test
    void rateLimitStopsVerificationAndBooking() {
        when(rateLimiter.tryAcquireForm(anyString(), eq("moov"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.book(http(), "moov", request("", "token")));

        verifyNoInteractions(botVerification, trialService);
    }

    @Test
    void failedVerificationReservesNoSeat() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "trial_booking", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class,
                () -> controller.book(http(), "moov", request("", "bad")));

        verifyNoInteractions(trialService);
    }

    @Test
    void providerOutageReservesNoSeat() {
        doThrow(new BotVerificationUnavailableException()).when(botVerification)
                .verify(anyString(), eq("trial_booking"), anyString(), anyString());

        assertThrows(BotVerificationUnavailableException.class,
                () -> controller.book(http(), "moov", request("", "token")));

        verifyNoInteractions(trialService);
    }

    @Test
    void verifiedRequestBooks() {
        var req = request("", "token");

        controller.book(http(), "moov", req);

        verify(botVerification).verify("token", "trial_booking", "school.example.com", "203.0.113.20");
        verify(trialService).bookPublic("moov", req);
    }

    private static PublicTrialBookingRequest request(String website, String token) {
        return new PublicTrialBookingRequest("An", "0900000000", null, null, 7, null, website, token);
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://school.example.com");
        return request;
    }
}
