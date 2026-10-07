package com.moovpark.moovparkbackend.services.affiliate.impl;

import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Hoá đơn SaaS bị hoàn tiền toàn bộ → hoa hồng affiliate phải bị huỷ hoặc thu hồi. */
class AffiliateReverseSaasTest {

    private AffiliateCommissionRepository commissions;
    private AffiliateServiceImpl service;
    private final InvoiceSubscription invoice = InvoiceSubscription.builder()
            .id(77).orderId("SUB000042abcd1234").build();

    @BeforeEach
    void setUp() {
        commissions = mock(AffiliateCommissionRepository.class);
        service = new AffiliateServiceImpl(mock(AffiliateAccountRepository.class),
                mock(AffiliateReferralRepository.class), mock(AffiliateRuleRepository.class), commissions,
                mock(PartnerRepository.class), mock(InvoiceSubscriptionRepository.class),
                mock(PlanQuotaValidator.class), mock(ApplicationEventPublisher.class));
    }

    private AffiliateCommission commission(AffiliateCommissionStatus status, Long payoutId) {
        AffiliateCommission c = AffiliateCommission.builder().id(5L).affiliateId(9L).referralId(3L)
                .sourceType(AffiliateCommissionSourceType.SAAS_INVOICE).sourceRefId(77L)
                .baseAmount(9900L).commissionPercent(new BigDecimal("10")).commissionAmount(990L)
                .currency("USD").status(status).payoutId(payoutId).build();
        when(commissions.findBySourceTypeAndSourceRefIdAndPeriod(
                AffiliateCommissionSourceType.SAAS_INVOICE, 77L, null)).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void unpaidCommissionIsRejected() {
        AffiliateCommission c = commission(AffiliateCommissionStatus.HOLD, null);

        service.reverseSaas(invoice, "PAYMENT.CAPTURE.REFUNDED");

        assertThat(c.getStatus()).isEqualTo(AffiliateCommissionStatus.REJECTED);
        assertThat(c.getNote()).contains("SUB000042abcd1234");
        verify(commissions).save(c);
    }

    @Test
    void paidCommissionGetsNegativeAdjustmentDeductedFromNextPayout() {
        AffiliateCommission c = commission(AffiliateCommissionStatus.PAID, 12L);
        when(commissions.findAllByAffiliateIdOrderByCreatedAtDesc(9L)).thenReturn(List.of(c));

        service.reverseSaas(invoice, "PAYMENT.CAPTURE.REVERSED");

        ArgumentCaptor<AffiliateCommission> saved = ArgumentCaptor.forClass(AffiliateCommission.class);
        verify(commissions).save(saved.capture());
        AffiliateCommission clawback = saved.getValue();
        assertThat(clawback.getSourceType()).isEqualTo(AffiliateCommissionSourceType.MANUAL_ADJUSTMENT);
        assertThat(clawback.getCommissionAmount()).isEqualTo(-990L);
        assertThat(clawback.getStatus()).isEqualTo(AffiliateCommissionStatus.APPROVED);
        assertThat(clawback.getCurrency()).isEqualTo("USD");
        assertThat(c.getStatus()).isEqualTo(AffiliateCommissionStatus.PAID); // dòng gốc giữ nguyên
    }

    @Test
    void approvedLineAlreadyInPayoutAlsoGetsClawback() {
        AffiliateCommission c = commission(AffiliateCommissionStatus.APPROVED, 12L);
        when(commissions.findAllByAffiliateIdOrderByCreatedAtDesc(9L)).thenReturn(List.of(c));

        service.reverseSaas(invoice, "refund");

        ArgumentCaptor<AffiliateCommission> saved = ArgumentCaptor.forClass(AffiliateCommission.class);
        verify(commissions).save(saved.capture());
        assertThat(saved.getValue().getCommissionAmount()).isEqualTo(-990L);
    }

    @Test
    void clawbackIsNotDuplicatedOnRepeatedEvents() {
        AffiliateCommission c = commission(AffiliateCommissionStatus.PAID, 12L);
        AffiliateCommission existing = AffiliateCommission.builder().id(6L).affiliateId(9L)
                .sourceType(AffiliateCommissionSourceType.MANUAL_ADJUSTMENT).sourceRefId(77L)
                .commissionAmount(-990L).status(AffiliateCommissionStatus.APPROVED).build();
        when(commissions.findAllByAffiliateIdOrderByCreatedAtDesc(9L)).thenReturn(List.of(existing, c));

        service.reverseSaas(invoice, "refund");

        verify(commissions, never()).save(any());
    }

    @Test
    void noCommissionIsNoOp() {
        when(commissions.findBySourceTypeAndSourceRefIdAndPeriod(any(), any(), any())).thenReturn(Optional.empty());

        service.reverseSaas(invoice, "refund");

        verify(commissions, never()).save(any());
    }
}
