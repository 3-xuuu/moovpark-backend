package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.AdminAffiliateRequests.AdminAttributeRequest;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-J-019: gán tay khách cho affiliate phải từ chối đối tượng không tồn tại (không tạo referral mồ côi). */
@ExtendWith(MockitoExtension.class)
class AdminAffiliateAttributionTest {

    @Mock AffiliateAccountRepository accountRepository;
    @Mock AffiliateReferralRepository referralRepository;
    @Mock PartnerRepository partnerRepository;
    @Mock InvestmentRepository investmentRepository;
    @Mock AffiliateService affiliateService;
    @InjectMocks AdminAffiliateController controller;

    private void givenAccount() {
        when(accountRepository.findById(anyLong())).thenReturn(Optional.of(mock(AffiliateAccount.class)));
    }

    @Test
    @DisplayName("Partner không tồn tại → 404, không gán")
    void unknownPartnerIsRejected() {
        givenAccount();
        when(partnerRepository.existsById(999999)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () ->
                controller.attributeManually(8L, new AdminAttributeRequest(AffiliateReferredType.PARTNER, 999999), null));

        verify(affiliateService, never()).attribute(any(), anyInt(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Investment không tồn tại → 404, không gán")
    void unknownInvestmentIsRejected() {
        givenAccount();
        when(investmentRepository.existsById(999999)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () ->
                controller.attributeManually(8L, new AdminAttributeRequest(AffiliateReferredType.INVESTMENT, 999999), null));

        verify(affiliateService, never()).attribute(any(), anyInt(), any(), any(), any(), any(), any(), any());
    }
}
