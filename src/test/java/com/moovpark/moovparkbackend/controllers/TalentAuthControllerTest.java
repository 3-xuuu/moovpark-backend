package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TC-J-285: request-otp không được gửi mã tới chuỗi không phải email. TALENT_PLAN B11: giới hạn theo IP và Turnstile. */
class TalentAuthControllerTest {

    private TalentAuthService service;
    private LeadIntakeRateLimiter rateLimiter;
    private BotVerificationService bots;
    private TalentAuthController controller;
    private org.springframework.test.web.servlet.MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(TalentAuthService.class);
        rateLimiter = mock(LeadIntakeRateLimiter.class);
        bots = mock(BotVerificationService.class);
        when(rateLimiter.tryAcquireTalentOtp(anyString(), anyString())).thenReturn(true);
        controller = new TalentAuthController(service, rateLimiter, bots, new ClientIpResolver("127.0.0.0/8", ""));
        mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("Email sai định dạng → 400, không gửi OTP")
    void malformedEmailIsRejected() throws Exception {
        mvc.perform(post("/api/talent/auth/request-otp")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest());

        verify(service, never()).requestOtp(anyString());
    }

    @Test
    @DisplayName("Email hợp lệ → 200, xác minh Turnstile với action talent_otp rồi gửi OTP")
    void validEmailSendsOtp() throws Exception {
        mvc.perform(post("/api/talent/auth/request-otp")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"a@b.co\",\"botToken\":\"tok\"}"))
                .andExpect(status().isOk());

        verify(bots).verify(eq("tok"), eq("talent_otp"), any(), anyString());
        verify(service).requestOtp("a@b.co");
    }

    @Test
    @DisplayName("B11: quá hạn mức theo IP → 429, không xác minh bot, không gửi OTP")
    void rateLimitStopsOtpBeforeBotVerification() {
        when(rateLimiter.tryAcquireTalentOtp(anyString(), eq("request"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.requestOtp(
                new TalentAuthController.RequestOtpRequest("a@b.co", "tok"), http()));

        verifyNoInteractions(bots);
        verify(service, never()).requestOtp(anyString());
    }

    @Test
    @DisplayName("B11: nhập mã cũng bị giới hạn theo IP")
    void verifyIsRateLimited() {
        when(rateLimiter.tryAcquireTalentOtp(anyString(), eq("verify"))).thenReturn(false);

        assertThrows(RateLimitedException.class, () -> controller.verifyOtp(
                new TalentAuthController.VerifyOtpRequest("a@b.co", "123456"), http()));

        verify(service, never()).verifyOtp(anyString(), anyString());
    }

    @Test
    @DisplayName("B11: log chỉ in email đã che")
    void emailIsMaskedForLogs() {
        assertThat(com.moovpark.moovparkbackend.services.impl.TalentAuthServiceImpl.maskEmail("lan@sao-mai.vn"))
                .isEqualTo("l***@sao-mai.vn");
    }

    private static MockHttpServletRequest http() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.20");
        return request;
    }
}
