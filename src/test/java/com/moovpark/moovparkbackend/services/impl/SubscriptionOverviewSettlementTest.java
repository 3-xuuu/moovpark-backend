package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.SettlementConverter;
import com.moovpark.moovparkbackend.services.promo.PromoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Màn tổng quan gói phải báo đúng cổng + tiền tệ thực thu mà checkout sẽ dùng —
 * nếu nói "PayPal, USD" mà checkout lại trừ VND là khách khiếu nại/chargeback.
 */
class SubscriptionOverviewSettlementTest {

    private PartnerRepository partners;
    private SettlementConverter converter;
    private PaymentGatewayResolver resolver;
    private SubscriptionServiceImpl service;

    @BeforeEach
    void setUp() {
        partners = mock(PartnerRepository.class);
        converter = mock(SettlementConverter.class);
        resolver = mock(PaymentGatewayResolver.class);
        SubscriptionPlanRepository plans = mock(SubscriptionPlanRepository.class);
        when(plans.findAllActiveOrdered()).thenReturn(List.of());
        PlanPricingRepository pricing = mock(PlanPricingRepository.class);
        when(pricing.findActiveByPlanIds(any(), any())).thenReturn(java.util.Map.of());
        service = new SubscriptionServiceImpl(
                partners, mock(InvoiceSubscriptionRepository.class), plans, pricing,
                mock(TenantService.class), mock(ApplicationEventPublisher.class), converter,
                mock(PromoService.class), mock(AffiliateService.class),
                mock(AiAddonSubscriptionRepository.class), mock(AiCreditTopUpGrantRepository.class),
                mock(FlexibleAddonService.class), resolver,
                mock(TalentWalletPolicy.class), mock(TalentWalletService.class),
                mock(com.moovpark.moovparkbackend.services.talent.TalentPosterAccess.class),
                mock(com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.class),
                mock(com.moovpark.moovparkbackend.services.subscription.SubscriptionInvoicePdfService.class));
    }

    private void partner(int id, String country) {
        when(partners.findById(id)).thenReturn(Optional.of(Partner.builder().id(id).name("C")
                .type(PartnerType.CENTER).country(country).isTrial(false).build()));
    }

    private PaymentGateway gateway(PaymentProvider provider, String acceptedCurrency) {
        PaymentGateway gw = mock(PaymentGateway.class);
        when(gw.provider()).thenReturn(provider);
        when(gw.acceptsCurrency(acceptedCurrency)).thenReturn(true);
        return gw;
    }

    @Test
    void vietnamPaysVndThroughVnPayWithoutRate() {
        partner(1, "VN");
        PaymentGateway vnpay = gateway(PaymentProvider.VNPAY, "VND");
        when(resolver.resolveForCountry("VN")).thenReturn(vnpay);

        var overview = service.getOverview(1);

        assertThat(overview.paymentProvider()).isEqualTo("vnpay");
        assertThat(overview.settlementCurrency()).isEqualTo("VND");
        assertThat(overview.settlementRate()).isNull();
        verifyNoInteractions(converter);
    }

    @Test
    void internationalPaysUsdThroughPayPalWithoutRate() {
        partner(2, "US");
        PaymentGateway paypal = gateway(PaymentProvider.PAYPAL, "USD");
        when(resolver.resolveForCountry("US")).thenReturn(paypal);

        var overview = service.getOverview(2);

        assertThat(overview.paymentProvider()).isEqualTo("paypal");
        assertThat(overview.settlementCurrency()).isEqualTo("USD");
        assertThat(overview.settlementRate()).isNull();
        verifyNoInteractions(converter);
    }

    @Test
    void internationalFallbackToVnPayShowsVndRate() {
        partner(3, "FR");
        PaymentGateway vnpay = gateway(PaymentProvider.VNPAY, "VND");
        when(resolver.resolveForCountry("FR")).thenReturn(vnpay);
        when(converter.currentRate("USD")).thenReturn(new BigDecimal("26000"));

        var overview = service.getOverview(3);

        assertThat(overview.paymentProvider()).isEqualTo("vnpay");
        assertThat(overview.settlementCurrency()).isEqualTo("VND");
        assertThat(overview.settlementRate()).isEqualByComparingTo("26000");
    }
}
