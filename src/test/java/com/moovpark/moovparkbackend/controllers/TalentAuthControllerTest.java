package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.TalentAuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TC-J-285: request-otp không được gửi mã tới chuỗi không phải email. */
class TalentAuthControllerTest {

    private TalentAuthService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(TalentAuthService.class);
        mvc = MockMvcBuilders.standaloneSetup(new TalentAuthController(service)).build();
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
    @DisplayName("Email hợp lệ → 200 và gửi OTP")
    void validEmailSendsOtp() throws Exception {
        mvc.perform(post("/api/talent/auth/request-otp")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"a@b.co\"}"))
                .andExpect(status().isOk());

        verify(service).requestOtp("a@b.co");
    }
}
