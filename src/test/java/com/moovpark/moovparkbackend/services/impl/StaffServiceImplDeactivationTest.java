package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TC-A-08: khóa nhân viên phải thu hồi token đã phát hành, bật lại không được làm token cũ sống lại. */
@ExtendWith(MockitoExtension.class)
class StaffServiceImplDeactivationTest {

    @Mock StaffRepository staffRepository;
    @Mock UserRepository userRepository;
    @Mock DelegationGuard delegationGuard;
    @Mock CallerContextService callerContextService;
    @InjectMocks StaffServiceImpl service;

    private User givenActiveStaffUser() {
        User user = new User();
        user.setIsActive(true);
        Staff staff = new Staff();
        staff.setActive(true);
        staff.setUser(user);
        when(staffRepository.findByIdAndRootScopeWithUser(7, 56)).thenReturn(Optional.of(staff));
        CallerContext owner = mock(CallerContext.class);
        when(owner.isOwner()).thenReturn(true);
        when(callerContextService.resolve(any())).thenReturn(owner);
        return user;
    }

    @Test
    @DisplayName("Khóa nhân viên → users.is_active=false và tokens_valid_after được đặt")
    void disablingRevokesIssuedTokens() {
        User user = givenActiveStaffUser();
        assertNull(user.getTokensValidAfter());

        boolean active = service.toggleStatus(7, 56, new User());

        assertFalse(active);
        assertFalse(user.isEnabled());
        assertNotNull(user.getTokensValidAfter());
    }

    @Test
    @DisplayName("Bật lại không xóa mốc thu hồi → token cũ vẫn bị từ chối")
    void reenablingKeepsRevocationCutoff() {
        User user = givenActiveStaffUser();
        service.toggleStatus(7, 56, new User());
        var cutoff = user.getTokensValidAfter();

        boolean active = service.toggleStatus(7, 56, new User());

        assertTrue(active);
        assertTrue(user.isEnabled());
        assertNotNull(cutoff);
        assertTrue(!user.getTokensValidAfter().isBefore(cutoff));
    }
}
