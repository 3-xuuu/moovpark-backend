package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UAT 2.1.3: chủ đơn vị mới nhận link đặt mật khẩu một lần, không nhận mật khẩu tạm. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceAccountSetupLinkTest {

    @Mock UserRepository userRepository;
    @Mock EmailService emailService;
    @Spy PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    @Spy JwtService jwtService = new JwtService();
    @InjectMocks AuthServiceImpl service;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secretKey",
                "test-only-jwt-secret-key-not-for-production-hs512-needs-at-least-64-bytes-0123456789");
        user = new User();
        user.setId(7);
        user.setUsername("owner@example.com");
        user.setEmail("owner@example.com");
        user.setPassword(passwordEncoder.encode("GeneratedPlaceholder1"));
        when(userRepository.findById(7)).thenReturn(Optional.of(user));
    }

    private String sentUrl() {
        var url = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendAccountSetupEmail(anyString(), anyString(), url.capture());
        return url.getValue();
    }

    @Test
    void emailCarriesSetPasswordLinkAndNoPlaintextPassword() {
        service.sendAccountSetupLink(user, "CENTER");

        assertThat(sentUrl()).contains("/auth/set-password?token=");
        verify(emailService, never()).sendNewAccountEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void tokenSetsChosenPasswordOnlyOnce() {
        service.sendAccountSetupLink(user, "CENTER");
        String token = sentUrl().substring(sentUrl().indexOf("token=") + 6);

        assertThat(service.resetPasswordWithToken(token, "ChosenByOwner1")).isTrue();
        assertThat(passwordEncoder.matches("ChosenByOwner1", user.getPassword())).isTrue();
        assertThat(service.resetPasswordWithToken(token, "SecondTry1234")).as("dùng một lần").isFalse();
    }

    @Test
    void userWithoutEmailGetsNoMail() {
        user.setEmail(null);
        service.sendAccountSetupLink(user, "CENTER");
        verify(emailService, never()).sendAccountSetupEmail(anyString(), anyString(), anyString());
    }
}
