package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.StaffRequests.CreateStaffRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Chức danh không bắt buộc tài khoản (needsSystemAccount=false): nhập đủ email + vai trò thì vẫn cấp đăng nhập. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StaffServiceImplOptionalLoginTest {

    @Mock StaffRepository staffRepository;
    @Mock UserRepository userRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock JobCategoryRepository jobCategoryRepository;
    @Mock DelegationGuard delegationGuard;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailService emailService;
    @Mock PasswordGeneratorService passwordGenerator;
    @Mock PlanQuotaValidator quotaValidator;
    @Mock CallerContextService callerContextService;

    @InjectMocks StaffServiceImpl service;

    User owner;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(1).username("owner@example.test").roles(Set.of(UserRole.CENTER)).build();
        when(callerContextService.resolve(owner)).thenReturn(
                new CallerContext(1, 1, true, null, null, true, "Center", "Center"));
        JobCategory storekeeper = JobCategory.builder().id(5).code("STOREKEEPER").needsSystemAccount(false).build();
        when(jobCategoryRepository.findById(5)).thenReturn(Optional.of(storekeeper));
        when(passwordGenerator.generate(12)).thenReturn("Passw0rd!xyz");
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId(30);
            return u;
        });
        when(staffRepository.save(any(Staff.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void emailAndRoleCreateLoginAccountEvenWhenTitleDoesNotRequireOne() {
        service.createStaff(new CreateStaffRequest("Thu Kho", "kho@example.test", null, null,
                StaffRole.RECEPTION, 5, null), 1, owner);

        verify(userRepository).save(any(User.class));
        verify(emailService).sendNewAccountEmail("kho@example.test", "kho@example.test", "Passw0rd!xyz", "RECEPTION");
    }

    @Test
    void emailOnlyKeepsStaffWithoutLogin() {
        service.createStaff(new CreateStaffRequest("Thu Kho", "kho@example.test", null, null,
                null, 5, null), 1, owner);

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void roleWithoutEmailIsRejected() {
        assertThatThrownBy(() -> service.createStaff(new CreateStaffRequest("Thu Kho", null, null, null,
                StaffRole.RECEPTION, 5, null), 1, owner))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("email");
        assertThat(staffRepository.findAll()).isEmpty();
    }
}
