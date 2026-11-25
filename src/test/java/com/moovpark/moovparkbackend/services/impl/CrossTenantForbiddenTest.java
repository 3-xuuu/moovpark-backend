package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.UpdateFranchiseInquiryStatusRequest;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.FranchiseInquiry;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.FranchiseInquiryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.PublicWebsitePolicy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TC-J-161 / TC-J-296: acting on another tenant's resource is a 403 (ForbiddenException),
 * not a 400 BusinessException.
 */
@ExtendWith(MockitoExtension.class)
class CrossTenantForbiddenTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Mock FranchiseInquiryRepository inquiryRepository;
    @Mock PublicWebsitePolicy publicWebsitePolicy;
    @Mock PartnerRepository partnerRepository;

    @Test
    void franchiseInquiryStatusUpdateOfOtherTenantIsForbidden() {
        FranchiseInquiryServiceImpl service = new FranchiseInquiryServiceImpl(
                inquiryRepository, publicWebsitePolicy, partnerRepository, null);
        FranchiseInquiry inquiry = FranchiseInquiry.builder().partnerId(10).build();
        when(inquiryRepository.findById(5)).thenReturn(Optional.of(inquiry));
        when(partnerRepository.existsByIdAndParentId(10, 20)).thenReturn(false);

        assertThrows(ForbiddenException.class,
                () -> service.updateStatus(5, 20, new UpdateFranchiseInquiryStatusRequest("CONTACTED")));
        verify(inquiryRepository, never()).save(any());
    }

    @Test
    void tenantContentGuardForOtherTenantIsForbidden() {
        StaffRepository staffRepository = org.mockito.Mockito.mock(StaffRepository.class);
        TenantServiceImpl service = org.mockito.Mockito.mock(TenantServiceImpl.class,
                org.mockito.Mockito.withSettings().defaultAnswer(org.mockito.Mockito.CALLS_REAL_METHODS));
        org.springframework.test.util.ReflectionTestUtils.setField(service, "partnerRepository", partnerRepository);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "staffRepository", staffRepository);

        Partner target = new Partner();
        target.setId(10);
        when(partnerRepository.findById(10)).thenReturn(Optional.of(target));
        User caller = new User();
        caller.setId(99);
        Partner own = new Partner();
        own.setId(20);
        when(partnerRepository.findByUserId(99)).thenReturn(Optional.of(own));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(caller, null, java.util.List.of()));

        assertThrows(ForbiddenException.class, () -> service.assertCanManageTenant(10));
    }
}
