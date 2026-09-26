package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.StaffRequests.UpdateStaffRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceImplRoleSyncTest {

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

    @Test
    void changingStaffRoleAlsoChangesSpringSecurityAuthority() {
        User user = User.builder()
                .id(20)
                .username("accountant@example.test")
                .password("encoded")
                .roles(new HashSet<>(Set.of(UserRole.SALES)))
                .build();
        Staff staff = Staff.builder()
                .id(7)
                .userId(20)
                .partnerId(1)
                .role(StaffRole.SALES)
                .isActive(true)
                .user(user)
                .build();
        when(staffRepository.findByIdAndRootScopeWithUser(7, 1)).thenReturn(Optional.of(staff));
        when(staffRepository.save(any(Staff.class))).thenAnswer(invocation -> invocation.getArgument(0));
        // Chủ trường gọi (ROLE-AUDIT H5): chỉ owner mới gán được ACCOUNTANT.
        User owner = User.builder().id(1).username("owner@example.test").roles(Set.of(UserRole.CENTER)).build();
        when(callerContextService.resolve(owner)).thenReturn(
                new CallerContext(1, 1, true, null, null, true, "Center", "Center"));

        service.updateStaff(7,
                new UpdateStaffRequest(null, null, null, null,
                        StaffRole.ACCOUNTANT, null, null, 1),
                1, owner);

        assertThat(staff.getRole()).isEqualTo(StaffRole.ACCOUNTANT);
        assertThat(user.getRoles()).contains(UserRole.ACCOUNTANT).doesNotContain(UserRole.SALES);
        assertThat(user.getAuthorities()).extracting(Object::toString).contains("ROLE_ACCOUNTANT");
    }

    /**
     * Q2 (docs/ROLE_FUNCTION_MAP.md §6): HR chỉ gắn root. Chuyển một HR sang chi nhánh
     * (hoặc đổi người ở chi nhánh thành HR) phải bị từ chối — HR ở chi nhánh không làm
     * được việc pool giáo viên (L6) mà vẫn có quyền nhân sự.
     */
    @Test
    void hrCannotBeAttachedToABranch() {
        Staff staff = Staff.builder()
                .id(8)
                .partnerId(1)
                .role(StaffRole.HR)
                .isActive(true)
                .build();
        when(staffRepository.findByIdAndRootScopeWithUser(8, 1)).thenReturn(Optional.of(staff));
        User owner = User.builder().id(1).username("owner@example.test").roles(Set.of(UserRole.CENTER)).build();
        when(callerContextService.resolve(owner)).thenReturn(
                new CallerContext(1, 1, true, null, null, true, "Center", "Center"));
        when(partnerRepository.existsByIdAndParentId(2, 1)).thenReturn(true);
        Partner branch = Partner.builder().parentId(1).build();
        branch.setId(2);
        when(partnerRepository.findById(2)).thenReturn(Optional.of(branch));

        assertThatThrownBy(() -> service.updateStaff(8,
                new UpdateStaffRequest(null, null, null, null, null, null, null, 2),
                1, owner))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("HR");
    }
}
