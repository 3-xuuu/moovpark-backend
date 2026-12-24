package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.AdminAffiliateRequests.CreatePayoutRequest;
import com.moovpark.moovparkbackend.dto.request.AdminAffiliateRequests.CreateRuleRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliatePayoutRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateRuleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Điều khoản hợp đồng Affiliate v4: không chia royalty, chi tối thiểu 500.000đ mỗi kỳ. */
@ExtendWith(MockitoExtension.class)
class AdminAffiliatePolicyTest {

    @Mock AffiliateAccountRepository accountRepository;
    @Mock AffiliateRuleRepository ruleRepository;
    @Mock AffiliateCommissionRepository commissionRepository;
    @Mock AffiliatePayoutRepository payoutRepository;
    @InjectMocks AdminAffiliateController controller;

    @ParameterizedTest
    @EnumSource(value = AffiliateProductLine.class, names = {"MOOVOS_FRANCHISE", "MOOVPARK_LICENSING"})
    void royaltyRuleIsRejected(AffiliateProductLine line) {
        var request = new CreateRuleRequest(line, BigDecimal.TEN, null, null, null, null, true);

        assertThatThrownBy(() -> controller.createRule(request, null)).isInstanceOf(BusinessException.class);

        verify(ruleRepository, never()).save(any());
    }

    @Test
    void activeAffiliateBelowMinimumCarriesOver() {
        givenApproved(true, 499_999L);

        assertThatThrownBy(() -> controller.createPayout(new CreatePayoutRequest(8L, "VND", null, null), null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("500,000");

        verify(payoutRepository, never()).save(any());
    }

    @Test
    void activeAffiliateAtMinimumIsPaid() {
        givenApproved(true, 500_000L);

        var view = controller.createPayout(new CreatePayoutRequest(8L, "VND", null, null), null);

        assertThat(view.getStatusCode().is2xxSuccessful()).isTrue();
        verify(payoutRepository).save(any());
    }

    @Test
    void endedAffiliateIsSettledBelowMinimum() {
        givenApproved(false, 120_000L);

        controller.createPayout(new CreatePayoutRequest(8L, "VND", null, null), null);

        verify(payoutRepository).save(any());
    }

    private void givenApproved(boolean active, long amount) {
        AffiliateAccount account = mock(AffiliateAccount.class);
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account));
        when(account.isActive()).thenReturn(active);
        org.mockito.Mockito.lenient().when(account.getWithholdingPercent()).thenReturn(BigDecimal.TEN);
        when(commissionRepository.findAllByAffiliateIdAndCurrencyAndStatus(8L, "VND", AffiliateCommissionStatus.APPROVED))
                .thenReturn(List.of(AffiliateCommission.builder().id(1L).affiliateId(8L).commissionAmount(amount)
                        .currency("VND").status(AffiliateCommissionStatus.APPROVED).build()));
    }
}
