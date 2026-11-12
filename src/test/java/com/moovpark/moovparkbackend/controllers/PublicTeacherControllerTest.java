package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PublicTeacherApplyRequest;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.BotVerificationUnavailableException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PublicTeacherControllerTest {

    private final TeacherManagementService service = mock(TeacherManagementService.class);
    private final LeadIntakeRateLimiter rateLimiter = mock(LeadIntakeRateLimiter.class);
    private final BotVerificationService botVerification = mock(BotVerificationService.class);
    private final PublicTeacherController controller = new PublicTeacherController(service, rateLimiter, botVerification, new ClientIpResolver("127.0.0.0/8", ""));
    private final MockMultipartFile cv = new MockMultipartFile("cvFile", "cv.pdf", "application/pdf", new byte[]{1});

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("teacher_apply"))).thenReturn(true);
    }

    @Test
    void rateLimitStopsVerificationAndApplication() {
        when(rateLimiter.tryAcquirePublicIntake(anyString(), eq("teacher_apply"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.apply(http(), request(), cv, "token"));

        verifyNoInteractions(botVerification, service);
    }

    @Test
    void failedVerificationNeverTouchesCvOrAccount() {
        doThrow(new BotVerificationFailedException()).when(botVerification)
                .verify("bad", "teacher_apply", "school.example.com", "203.0.113.20");

        assertThrows(BotVerificationFailedException.class, () -> controller.apply(http(), request(), cv, "bad"));

        verifyNoInteractions(service);
    }

    @Test
    void providerOutageNeverTouchesCvOrAccount() {
        doThrow(new BotVerificationUnavailableException()).when(botVerification)
                .verify(anyString(), eq("teacher_apply"), anyString(), anyString());

        assertThrows(BotVerificationUnavailableException.class, () -> controller.apply(http(), request(), cv, "token"));

        verifyNoInteractions(service);
    }

    @Test
    void verifiedApplicationIsProcessed() {
        var req = request();

        var response = controller.apply(http(), req, cv, "token");

        assertEquals(201, response.getStatusCode().value());
        verify(botVerification).verify("token", "teacher_apply", "school.example.com", "203.0.113.20");
        verify(service).applyAsTeacher(req, cv);
    }

    private static PublicTeacherApplyRequest request() {
        return new PublicTeacherApplyRequest("Teacher A", "a@example.com", "0900000000",
                List.of("teacher"), "Math", "fulltime", "5 years");
    }

    private static MockHttpServletRequest http() {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        request.addHeader("Origin", "https://school.example.com");
        return request;
    }
}
