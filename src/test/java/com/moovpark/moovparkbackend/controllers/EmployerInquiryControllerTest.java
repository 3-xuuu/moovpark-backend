package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.EmployerInquiry;
import com.moovpark.moovparkbackend.repositories.EmployerInquiryRepository;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EmployerInquiryControllerTest {

    private final EmployerInquiryRepository repository = mock(EmployerInquiryRepository.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final PublicIntakeDeduplicationService deduplication = mock(PublicIntakeDeduplicationService.class);
    private final Validator validator = mock(Validator.class);
    private final EmployerInquiryController controller = new EmployerInquiryController(
            repository, rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""), deduplication, validator);

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("talent_employer"))).thenReturn(true);
        when(validator.validate(any(EmployerInquiryController.CreateRequest.class))).thenReturn(Set.of());
        when(deduplication.claim(eq("talent_employer"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fingerprint", true));
    }

    @Test
    void rateLimitStopsVerificationAndPersistence() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("talent_employer"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.submit(request("token"), http()));

        verifyNoInteractions(botVerification, deduplication, repository, validator);
    }

    @Test
    void failedVerificationStopsValidationAndPersistence() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad-token", "talent_employer", "talent.moovpark.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class,
                () -> controller.submit(request("bad-token"), http()));

        verifyNoInteractions(deduplication, repository, validator);
    }

    @Test
    void duplicateReturnsSuccessWithoutPersistence() {
        when(deduplication.claim(eq("talent_employer"), any(), any(String[].class)))
                .thenReturn(new PublicIntakeDeduplicationService.Claim("fingerprint", false));

        var response = controller.submit(request("token"), http());

        assertEquals(201, response.getStatusCode().value());
        verifyNoInteractions(repository);
    }

    @Test
    void acceptedRequestNormalizesAndPersistsOnce() {
        var response = controller.submit(request("token"), http());

        assertEquals(201, response.getStatusCode().value());
        verify(botVerification).verify("token", "talent_employer", "talent.moovpark.com", "203.0.113.20");
        ArgumentCaptor<EmployerInquiry> saved = ArgumentCaptor.forClass(EmployerInquiry.class);
        verify(repository).save(saved.capture());
        assertEquals("Jane Doe", saved.getValue().getName());
        assertEquals("jane@example.com", saved.getValue().getEmail());
        assertEquals("Moov Centre", saved.getValue().getCenterName());
        assertEquals("+65 8123 4567", saved.getValue().getPhone());
    }

    @Test
    void failedSaveReleasesFingerprintForRetry() {
        when(repository.save(any(EmployerInquiry.class))).thenThrow(new RuntimeException("database unavailable"));

        assertThrows(RuntimeException.class, () -> controller.submit(request("token"), http()));

        verify(deduplication).release(new PublicIntakeDeduplicationService.Claim("fingerprint", true));
    }

    private static EmployerInquiryController.CreateRequest request(String token) {
        return new EmployerInquiryController.CreateRequest(
                " Jane Doe ", " JANE@EXAMPLE.COM ", " Moov Centre ", " +65 8123 4567 ", token);
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://talent.moovpark.com/employer");
        return request;
    }
}
