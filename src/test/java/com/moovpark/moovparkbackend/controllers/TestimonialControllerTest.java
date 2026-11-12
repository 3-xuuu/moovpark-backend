package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.controllers.TestimonialController.PublicReviewRequest;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.Testimonial;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.TestimonialService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class TestimonialControllerTest {

    private final TestimonialService service = mock(TestimonialService.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final TestimonialController controller = new TestimonialController(service, rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""));

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("testimonial_submit"))).thenReturn(true);
    }

    @Test
    void rateLimitStopsVerificationAndReview() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("testimonial_submit"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.submitCustomerReview(http(), 3, request("token")));

        verifyNoInteractions(botVerification, service);
    }

    @Test
    void failedVerificationStoresNoReview() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "testimonial_submit", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class,
                () -> controller.submitCustomerReview(http(), 3, request("bad")));

        verifyNoInteractions(service);
    }

    @Test
    void verifiedRequestBindsOnlyReviewFields() {
        when(service.submitCustomerReview(eq(3), any())).thenReturn(new Testimonial());

        var response = controller.submitCustomerReview(http(), 3, request("token"));

        assertEquals(201, response.getStatusCode().value());
        verify(botVerification).verify("token", "testimonial_submit", "school.example.com", "203.0.113.20");
        ArgumentCaptor<Testimonial> captured = ArgumentCaptor.forClass(Testimonial.class);
        verify(service).submitCustomerReview(eq(3), captured.capture());
        assertEquals("Lan", captured.getValue().getCustomerName());
        assertEquals(5, captured.getValue().getRating());
        assertEquals("ADMIN", captured.getValue().getSource());   // entity default: client cannot choose it
        assertTrue(captured.getValue().getIsActive());            // default only; service forces it false
    }

    private static PublicReviewRequest request(String token) {
        return new PublicReviewRequest("Lan", null, 5, "Great class for my kid", null, null, token);
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://school.example.com");
        return request;
    }
}
