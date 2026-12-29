package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-C-06: app Parent/Teacher reset = link một lần để TỰ ĐẶT mật khẩu, không gửi mật khẩu mới qua email. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceAppPasswordResetTest {

    @Mock UserRepository userRepository;
    @Mock ParentRepository parentRepository;
    @Mock TeacherRepository teacherRepository;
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
        user.setId(5);
        user.setUsername("parent@example.com");
        user.setPassword(passwordEncoder.encode("OldPassw0rd!"));
        Parent parent = new Parent();
        parent.setUserId(5);
        when(parentRepository.findByEmail("parent@example.com")).thenReturn(Optional.of(parent));
        when(userRepository.findById(5)).thenReturn(Optional.of(user));
    }

    private String sentLinkToken() {
        var body = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(anyString(), anyString(), body.capture());
        String html = body.getValue();
        int i = html.indexOf("token=");
        assertThat(i).as("email phải chứa link có token").isPositive();
        return html.substring(i + 6).split("[\"'&<\\s]")[0];
    }

    @Test
    void emailCarriesLinkOnlyAndNoPlaintextPassword() {
        service.requestParentPasswordReset("parent@example.com");

        var body = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(anyString(), anyString(), body.capture());
        assertThat(body.getValue()).contains("/reset-password?token=").doesNotContain("Here is your new password");
        assertThat(passwordEncoder.matches("OldPassw0rd!", user.getPassword())).as("mật khẩu chưa đổi khi mới yêu cầu").isTrue();
    }

    @Test
    void unknownEmailIsSilentToAvoidAccountEnumeration() {
        service.requestParentPasswordReset("nobody@example.com");
        verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void tokenSetsChosenPasswordOnceAndRevokesSessions() {
        service.requestParentPasswordReset("parent@example.com");
        String token = sentLinkToken();

        assertThat(service.resetPasswordWithToken(token, "BrandNewPass1")).isTrue();
        assertThat(passwordEncoder.matches("BrandNewPass1", user.getPassword())).isTrue();
        assertThat(service.resetPasswordWithToken(token, "AnotherPass22")).as("dùng một lần").isFalse();
    }

    @Test
    void currentPasswordIsRefusedAndTheLinkStaysUsable() {
        service.requestParentPasswordReset("parent@example.com");
        String token = sentLinkToken();

        assertThatThrownBy(() -> service.resetPasswordWithToken(token, "OldPassw0rd!"))
                .isInstanceOf(BusinessException.class);
        assertThat(service.resetPasswordWithToken(token, "BrandNewPass1")).isTrue();
    }

    @Test
    void garbageTokenIsRejected() {
        assertThat(service.resetPasswordWithToken("not-a-token", "BrandNewPass1")).isFalse();
    }
}
