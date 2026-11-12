package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.CreateFranchiseInquiryRequest;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.FranchiseInquiryService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class FranchiseInquiryControllerTest {

    private final FranchiseInquiryService service = mock(FranchiseInquiryService.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final PublicIntakeDeduplicationService deduplication = mock(PublicIntakeDeduplicationService.class);
    private final FranchiseInquiryController controller = new FranchiseInquiryController(
            service, mock(PartnerService.class), rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""), deduplication);

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("franchise_inquiry"))).thenReturn(true);
        when(deduplication.claim(eq("franchise_inquiry"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fp", true));
    }

    @Test
    void rateLimitStopsVerificationAndWrite() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("franchise_inquiry"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.submit(http(), "moov", request("token")));

        verifyNoInteractions(botVerification, deduplication, service);
    }

    @Test
    void failedVerificationStopsDedupeAndWrite() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "franchise_inquiry", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class, () -> controller.submit(http(), "moov", request("bad")));

        verifyNoInteractions(deduplication, service);
    }

    @Test
    void verifiedRequestSavesAndReturnsGuide() {
        var req = request("token");
        when(service.submitInquiry("moov", req)).thenReturn("/guide.pdf");

        var response = controller.submit(http(), "moov", req);

        assertEquals(Map.of("guideUrl", "/guide.pdf"), response.getBody());
        verify(botVerification).verify("token", "franchise_inquiry", "school.example.com", "203.0.113.20");
    }

    @Test
    void duplicateSkipsSaveButStillUnlocksGuide() {
        when(deduplication.claim(eq("franchise_inquiry"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fp", false));
        when(service.guideUrl("moov")).thenReturn("/guide.pdf");

        var response = controller.submit(http(), "moov", request("token"));

        assertEquals(Map.of("guideUrl", "/guide.pdf"), response.getBody());
        verify(service, never()).submitInquiry(anyString(), any());
    }

    @Test
    void failedSaveReleasesFingerprintForRetry() {
        when(service.submitInquiry(anyString(), any())).thenThrow(new RuntimeException("db down"));

        assertThrows(RuntimeException.class, () -> controller.submit(http(), "moov", request("token")));

        verify(deduplication).release(new PublicIntakeDeduplicationService.Claim("fp", true));
    }

    private static CreateFranchiseInquiryRequest request(String token) {
        return CreateFranchiseInquiryRequest.builder().name("An").phone("0900 000 000")
                .email("An@Example.com").botToken(token).build();
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://school.example.com");
        return request;
    }
}
