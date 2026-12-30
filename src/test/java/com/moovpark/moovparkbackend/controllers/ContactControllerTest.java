package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.crm.CrmInquiryService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContactControllerTest {

    private final EmailService emailService = mock(EmailService.class);
    private final CrmInquiryService inquiryService = mock(CrmInquiryService.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final PublicIntakeDeduplicationService deduplication = mock(PublicIntakeDeduplicationService.class);
    private final Validator validator = mock(Validator.class);
    private final ContactController controller = new ContactController(
            emailService, inquiryService, rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""), deduplication, validator);

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquireContactForm(anyString())).thenReturn(true);
        when(validator.validate(any(ContactController.ContactRequest.class))).thenReturn(Set.of());
        when(deduplication.claim(eq("contact"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fingerprint", true));
    }

    @Test
    void honeypotReturnsSuccessBeforeRateLimitAndVerification() {
        var response = controller.submitContact(request("bot-token", "https://spam.invalid"), http());

        assertEquals(200, response.getStatusCode().value());
        verifyNoInteractions(rateLimiter, botVerification, deduplication, emailService, inquiryService, validator);
    }

    @Test
    void failedVerificationStopsEverySideEffect() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify(eq("bad-token"), eq("main_contact"), eq("moovpark.com"), eq("203.0.113.10"));

        assertThrows(BotVerificationFailedException.class,
                () -> controller.submitContact(request("bad-token", null), http()));

        verifyNoInteractions(deduplication, emailService, inquiryService, validator);
    }

    @Test
    void duplicateReturnsSuccessWithoutEmailOrCrmMessage() {
        when(deduplication.claim(eq("contact"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fingerprint", false));

        var response = controller.submitContact(request("valid-token", null), http());

        assertEquals(200, response.getStatusCode().value());
        verifyNoInteractions(emailService, inquiryService);
    }

    @Test
    void acceptedRequestPersistsPhoneAndUsesOriginHostname() {
        var response = controller.submitContact(request("valid-token", null), http());

        assertEquals(200, response.getStatusCode().value());
        verify(botVerification).verify("valid-token", "main_contact", "moovpark.com", "203.0.113.10");
        verify(emailService).sendEmail(eq("contact@moovpark.com"), anyString(), contains("+65 8123 4567"));
        verify(inquiryService).recordWebInquiry("Jane Doe", "jane@example.com", "Singapore",
                "Moov Centre", "licensing", "Please send details.", "+65 8123 4567", false);
    }

    @Test
    void failedEmailReleasesFingerprintForRetry() {
        doThrow(new RuntimeException("mail unavailable")).when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        var response = controller.submitContact(request("valid-token", null), http());

        assertEquals(500, response.getStatusCode().value());
        verify(deduplication).release(new PublicIntakeDeduplicationService.Claim("fingerprint", true));
        verifyNoInteractions(inquiryService);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "investors, long@moovpark.com",
            "licensing, partner@moovpark.com",
            "saas, contact@moovpark.com",
            "partners, contact@moovpark.com",
            "null, contact@moovpark.com",
            "attacker@evil.example, contact@moovpark.com"})
    void sendsEachTrackToItsInbox(String track, String inbox) {
        var response = controller.submitContact(request("valid-token", null, track), http());

        assertEquals(200, response.getStatusCode().value());
        verify(emailService).sendEmail(eq(inbox), anyString(), anyString());
        verifyNoMoreInteractions(emailService);
    }

    private static ContactController.ContactRequest request(String token, String website) {
        return request(token, website, null);
    }

    private static ContactController.ContactRequest request(String token, String website, String track) {
        return new ContactController.ContactRequest(
                " Jane Doe ", " JANE@EXAMPLE.COM ", " +65 8123 4567 ", " Singapore ",
                " Moov Centre ", " licensing ", " Please send details. ", false, token, website, track);
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");
        request.addHeader("Origin", "https://moovpark.com/contact");
        return request;
    }
}
