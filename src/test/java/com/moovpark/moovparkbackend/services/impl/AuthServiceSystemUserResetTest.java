package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Quên mật khẩu trên web admin cho tài khoản SYSTEM_* (không có dòng Staff/Partner): trước đây
 * {@code resetPasswordWithLink} trả empty và không gửi mail nên người dùng chờ mãi không thấy gì.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceSystemUserResetTest {

    @Mock UserRepository userRepository;
    @Mock StaffRepository staffRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock EmailService emailService;
    @Mock PasswordGeneratorService passwordGenerator;
    @Spy PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    @Spy JwtService jwtService = new JwtService();
    @InjectMocks AuthServiceImpl service;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "secretKey",
                "test-only-jwt-secret-key-not-for-production-hs512-needs-at-least-64-bytes-0123456789");
        lenient().when(passwordGenerator.generate(10)).thenReturn("Gen3ratedPw");
        when(staffRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(partnerRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        user = new User();
        user.setId(11592);
        user.setUsername("marketing@example.com");
        user.setPassword(passwordEncoder.encode("OldPassw0rd!"));
        user.setIsActive(true);
        user.setRoles(Set.of(UserRole.SYSTEM_MARKETING));
        when(userRepository.findById(11592)).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("marketing@example.com")).thenReturn(Optional.of(user));
    }

    @Test
    void systemUserWithoutStaffProfileGetsTheResetEmail() {
        Optional<String> link = service.resetPasswordWithLink("  Marketing@Example.com ", "https://admin.test");

        assertThat(link).isPresent();
        assertThat(link.get()).startsWith("https://admin.test/auth/set-password?token=");
        var body = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(anyString(), anyString(), body.capture());
        // Không sinh và không gửi mật khẩu: người dùng tự đặt ở trang đích.
        assertThat(body.getValue()).doesNotContain("New password");
        verifyNoInteractions(passwordGenerator);
    }

    @Test
    void disabledSystemUserGetsNothing() {
        user.setIsActive(false);

        assertThat(service.resetPasswordWithLink("marketing@example.com", "https://admin.test")).isEmpty();
        verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void nonSystemUserWithoutProfileGetsNothing() {
        user.setRoles(Set.of(UserRole.PARENT));

        assertThat(service.resetPasswordWithLink("marketing@example.com", "https://admin.test")).isEmpty();
        verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    @Test
    void unknownEmailStaysSilent() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThat(service.resetPasswordWithLink("nobody@example.com", "https://admin.test")).isEmpty();
        verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
    }
}
