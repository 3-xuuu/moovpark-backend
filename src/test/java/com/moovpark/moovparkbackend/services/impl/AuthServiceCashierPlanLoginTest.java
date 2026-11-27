package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.security.TokenClaimsBuilder;
import com.moovpark.moovparkbackend.services.AuthService.LoginResult;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** CASHIER đăng nhập web admin: bị chặn khi gói không có tính năng Điểm, các role khác không bị ảnh hưởng. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceCashierPlanLoginTest {

    @Mock UserRepository userRepository;
    @Mock StaffRepository staffRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock PlanQuotaValidator quotaValidator;
    @Mock JwtService jwtService;
    @Mock TokenClaimsBuilder claimsBuilder;
    @InjectMocks AuthServiceImpl service;

    User user;

    @BeforeEach
    void setUp() {
        user = User.builder().id(40).username("cashier@example.test").password("encoded").isActive(true)
                .roles(Set.of(UserRole.CASHIER)).build();
        when(userRepository.findByUsername("cashier@example.test")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(any(), any())).thenReturn(true);
    }

    private void staffWithRole(StaffRole role) {
        when(staffRepository.findByUserId(40)).thenReturn(Optional.of(
                Staff.builder().id(9).userId(40).partnerId(1).role(role).isActive(true).build()));
    }

    @Test
    void cashierCannotLoginWhenPlanHasNoPoints() {
        staffWithRole(StaffRole.CASHIER);
        when(quotaValidator.isFeatureAllowed(PlanFeature.POINTS, 1)).thenReturn(false);

        LoginResult result = service.loginForWeb("cashier@example.test", "pw");

        assertThat(result.success()).isFalse();
        assertThat(result.errorCode()).isEqualTo("PLAN_FEATURE_UNAVAILABLE");
    }

    @Test
    void cashierPassesPlanGateWhenPlanHasPoints() {
        staffWithRole(StaffRole.CASHIER);
        when(quotaValidator.isFeatureAllowed(PlanFeature.POINTS, 1)).thenReturn(true);

        LoginResult result = service.loginForWeb("cashier@example.test", "pw");

        assertThat(result.success()).isTrue();
    }
}
