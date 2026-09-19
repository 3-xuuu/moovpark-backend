package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.models.AiAddonSubscription;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.AiAddonTier;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.SubscriptionPaidEvent;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.payment.SettlementConverter;
import com.moovpark.moovparkbackend.services.promo.PromoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiAddonCheckoutServiceTest {

    private PartnerRepository partners;
    private InvoiceSubscriptionRepository invoices;
    private AiAddonSubscriptionRepository addons;
    private AiCreditTopUpGrantRepository grants;
    private ApplicationEventPublisher events;
    private SubscriptionServiceImpl service;

    @BeforeEach
    void setUp() {
        partners = mock(PartnerRepository.class);
        invoices = mock(InvoiceSubscriptionRepository.class);
        addons = mock(AiAddonSubscriptionRepository.class);
        grants = mock(AiCreditTopUpGrantRepository.class);
        events = mock(ApplicationEventPublisher.class);
        service = new SubscriptionServiceImpl(
                partners, invoices,
                mock(SubscriptionPlanRepository.class), mock(PlanPricingRepository.class),
                mock(TenantService.class), events, mock(SettlementConverter.class),
                mock(PromoService.class), mock(AffiliateService.class), addons, grants,
                mock(FlexibleAddonService.class));
    }

    @Test
    void aiTierCatalogUsesPublishedVndAndUsdPrices() {
        assertThat(AiAddonTier.AI_STARTER.priceVnd()).isEqualTo(750_000L);
        assertThat(AiAddonTier.AI_STARTER.priceUsdCents()).isEqualTo(2_900L);
        assertThat(AiAddonTier.AI_GROWTH.priceVnd()).isEqualTo(1_000_000L);
        assertThat(AiAddonTier.AI_GROWTH.priceUsdCents()).isEqualTo(3_900L);
        assertThat(AiAddonTier.AI_SCALE.priceVnd()).isEqualTo(2_500_000L);
        assertThat(AiAddonTier.AI_SCALE.priceUsdCents()).isEqualTo(9_900L);
    }

    @Test
    void paidInvoiceActivatesTierExactlyOnce() {
        Partner partner = Partner.builder().id(41).name("Center").type(PartnerType.CENTER).build();
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(41).orderId("AIA-41-1").email("owner@example.com")
                .totalAmount(BigDecimal.valueOf(1_000_000)).currency("VND")
                .planName("AI_GROWTH").purchaseType("AI_ADDON").paymentStatus("PENDING")
                .build();
        when(invoices.findByOrderId("AIA-41-1")).thenReturn(Optional.of(invoice));
        when(partners.findById(41)).thenReturn(Optional.of(partner));
        when(addons.findByRootPartnerId(41)).thenReturn(Optional.empty());

        CallbackResult result = service.applyPaidInvoice("AIA-41-1", "txn-1");

        assertThat(result.status()).isEqualTo("UPGRADED");
        assertThat(invoice.getPaymentStatus()).isEqualTo("PAID");
        verify(addons).save(argThat(a ->
                a.getRootPartnerId().equals(41)
                        && "AI_GROWTH".equals(a.getTier())
                        && a.getMonthlyCredits().equals(5_000)
                        && a.getStatus() == AiAddonSubscription.Status.ACTIVE
                        && a.getCurrentPeriodEnd() != null));
        verify(events).publishEvent(any(SubscriptionPaidEvent.class));

        CallbackResult repeated = service.applyPaidInvoice("AIA-41-1", "txn-1");
        assertThat(repeated.status()).isEqualTo("ALREADY_PROCESSED");
        verify(addons, times(1)).save(any());
    }

    @Test
    void paidPackInvoiceCreatesOneTwelveMonthGrant() {
        Partner partner = Partner.builder().id(41).name("Center").type(PartnerType.CENTER).build();
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .id(88).partnerId(41).orderId("AIP-41-1").email("owner@example.com")
                .totalAmount(BigDecimal.valueOf(1_690_000)).currency("VND")
                .planName("AI_PACK_5K").purchaseType("AI_CREDIT_PACK").paymentStatus("PENDING").build();
        when(invoices.findByOrderId("AIP-41-1")).thenReturn(Optional.of(invoice));
        when(partners.findById(41)).thenReturn(Optional.of(partner));

        CallbackResult result = service.applyPaidInvoice("AIP-41-1", "txn-pack");

        assertThat(result.status()).isEqualTo("UPGRADED");
        verify(grants).save(argThat(g -> g.getInvoiceId().equals(88)
                && g.getGrantedCredits().equals(5_000)
                && g.getRemainingCredits().equals(5_000)
                && g.getExpiresAt() != null));
    }
}
