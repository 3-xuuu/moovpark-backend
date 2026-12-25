package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletPolicy;
import com.moovpark.moovparkbackend.services.talentwallet.TalentWalletService;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.models.AiAddonSubscription;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.AiAddonTier;
import com.moovpark.moovparkbackend.models.enums.AiCreditPurchase;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.SubscriptionPaidEvent;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.SettlementConverter;
import com.moovpark.moovparkbackend.services.promo.PromoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiAddonCheckoutServiceTest {

    private PartnerRepository partners;
    private InvoiceSubscriptionRepository invoices;
    private AiAddonSubscriptionRepository addons;
    private AiCreditTopUpGrantRepository grants;
    private ApplicationEventPublisher events;
    private SubscriptionServiceImpl service;
    private AffiliateService affiliate;

    @BeforeEach
    void setUp() {
        partners = mock(PartnerRepository.class);
        invoices = mock(InvoiceSubscriptionRepository.class);
        addons = mock(AiAddonSubscriptionRepository.class);
        grants = mock(AiCreditTopUpGrantRepository.class);
        events = mock(ApplicationEventPublisher.class);
        affiliate = mock(AffiliateService.class);
        service = new SubscriptionServiceImpl(
                partners, invoices,
                mock(SubscriptionPlanRepository.class), mock(PlanPricingRepository.class),
                mock(TenantService.class), events, mock(SettlementConverter.class),
                mock(PromoService.class), affiliate, addons, grants,
                mock(FlexibleAddonService.class), mock(PaymentGatewayResolver.class),
                mock(TalentWalletPolicy.class), mock(TalentWalletService.class),
                mock(com.moovpark.moovparkbackend.services.talent.TalentPosterAccess.class),
                mock(com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.class),
                mock(com.moovpark.moovparkbackend.services.subscription.SubscriptionInvoicePdfService.class));
    }

    @Test
    void aiTierCatalogUsesPublishedVndAndUsdPrices() {
        assertThat(AiAddonTier.AI_STARTER.monthlyCredits()).isEqualTo(2_000);
        assertThat(AiAddonTier.AI_STARTER.priceVnd()).isEqualTo(750_000L);
        assertThat(AiAddonTier.AI_STARTER.priceUsdCents()).isEqualTo(2_900L);
        assertThat(AiAddonTier.AI_GROWTH.monthlyCredits()).isEqualTo(3_000);
        assertThat(AiAddonTier.AI_SCALE.monthlyCredits()).isEqualTo(5_000);
        assertThat(AiAddonTier.AI_GROWTH.priceVnd()).isEqualTo(1_000_000L);
        assertThat(AiAddonTier.AI_GROWTH.priceUsdCents()).isEqualTo(3_900L);
        assertThat(AiAddonTier.AI_SCALE.priceVnd()).isEqualTo(1_500_000L);
        assertThat(AiAddonTier.AI_SCALE.priceUsdCents()).isEqualTo(5_900L);
    }

    @Test
    void oneOffCreditsUseLinearPricingInVndAndUsd() {
        Partner vietnam = Partner.builder().id(41).name("VN Center").type(PartnerType.CENTER)
                .country("VN").isTrial(false).build();
        Partner international = Partner.builder().id(42).name("US Center").type(PartnerType.CENTER)
                .country("US").isTrial(false).build();

        var vnd = service.prepareAiCreditCheckout(vietnam, 5_000, "AIP-41-VND");
        var usd = service.prepareAiCreditCheckout(international, 5_000, "AIP-42-USD");

        assertThat(vnd.amount()).isEqualTo(1_875_000L);
        assertThat(vnd.currency()).isEqualTo("VND");
        assertThat(vnd.invoice().getPlanName()).isEqualTo("AI_CREDITS_5000");
        assertThat(usd.amount()).isEqualTo(7_500L);
        assertThat(usd.currency()).isEqualTo("USD");
        assertThat(usd.invoice().getPlanName()).isEqualTo("AI_CREDITS_5000");
        assertThat(AiCreditPurchase.creditsFromPurchaseCode("AI_PACK_5K")).isEqualTo(5_000);
    }

    @Test
    void oneOffCreditsRejectAmountsOutsideOneThousandCreditSteps() {
        Partner partner = Partner.builder().id(41).name("Center").type(PartnerType.CENTER)
                .country("VN").isTrial(false).build();

        assertThatThrownBy(() -> service.prepareAiCreditCheckout(partner, 1_500, "AIP-INVALID"))
                .hasMessageContaining("multiple of 1,000");
        assertThat(service.prepareAiCreditCheckout(partner, 100_000, "AIP-MAX").amount())
                .isEqualTo(37_500_000L);
        assertThatThrownBy(() -> service.prepareAiCreditCheckout(partner, 101_000, "AIP-TOO-LARGE"))
                .hasMessageContaining("100,000");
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
                        && a.getMonthlyCredits().equals(3_000)
                        && a.getStatus() == AiAddonSubscription.Status.ACTIVE
                        && a.getCurrentPeriodEnd() != null));
        verify(events).publishEvent(any(SubscriptionPaidEvent.class));

        CallbackResult repeated = service.applyPaidInvoice("AIA-41-1", "txn-1");
        assertThat(repeated.status()).isEqualTo("ALREADY_PROCESSED");
        verify(addons, times(1)).save(any());
    }

    @Test
    void paidQuantityInvoiceCreatesOneTwelveMonthGrant() {
        Partner partner = Partner.builder().id(41).name("Center").type(PartnerType.CENTER).build();
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .id(88).partnerId(41).orderId("AIP-41-1").email("owner@example.com")
                .totalAmount(BigDecimal.valueOf(1_875_000)).currency("VND")
                .planName("AI_CREDITS_5000").purchaseType("AI_CREDIT_PACK").paymentStatus("PENDING").build();
        when(invoices.findByOrderId("AIP-41-1")).thenReturn(Optional.of(invoice));
        when(partners.findById(41)).thenReturn(Optional.of(partner));

        CallbackResult result = service.applyPaidInvoice("AIP-41-1", "txn-pack");

        assertThat(result.status()).isEqualTo("UPGRADED");
        verify(grants).save(argThat(g -> g.getInvoiceId().equals(88)
                && g.getPackCode().equals("AI_CREDITS_5000")
                && g.getGrantedCredits().equals(5_000)
                && g.getRemainingCredits().equals(5_000)
                && g.getExpiresAt() != null));
    }

    @Test
    void expiredInvoiceIsRevivedWhenPaymentArrivesLate() {
        // PayPalPendingExpiryJob đóng đơn đúng lúc capture đang chạy → tiền vẫn về: phải
        // giao hàng, không được nuốt tiền khách.
        Partner partner = Partner.builder().id(41).name("Center").type(PartnerType.CENTER).build();
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(41).orderId("AIA-41-EXP").email("owner@example.com")
                .totalAmount(BigDecimal.valueOf(3_900)).currency("USD")
                .planName("AI_GROWTH").purchaseType("AI_ADDON").paymentStatus("EXPIRED")
                .build();
        when(invoices.findByOrderId("AIA-41-EXP")).thenReturn(Optional.of(invoice));
        when(partners.findById(41)).thenReturn(Optional.of(partner));
        when(addons.findByRootPartnerId(41)).thenReturn(Optional.empty());

        CallbackResult result = service.applyPaidInvoice("AIA-41-EXP", "CAP-late");

        assertThat(result.status()).isEqualTo("UPGRADED");
        assertThat(invoice.getPaymentStatus()).isEqualTo("PAID");
    }

    @Test
    void refundedInvoiceCannotBePaidAgain() {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .partnerId(41).orderId("AIA-41-RF").paymentStatus("REFUNDED").build();
        when(invoices.findByOrderId("AIA-41-RF")).thenReturn(Optional.of(invoice));

        assertThat(service.applyPaidInvoice("AIA-41-RF", "txn").status()).isEqualTo("FAILED");
    }

    @Test
    void fullRefundMarksInvoiceRefundedAndReversesAffiliate() {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .id(90).partnerId(41).orderId("SUB-41-RF").paymentStatus("PAID").build();
        when(invoices.findByOrderId("SUB-41-RF")).thenReturn(Optional.of(invoice));

        assertThat(service.applyRefund("SUB-41-RF", "REFUNDED")).isTrue();
        assertThat(invoice.getPaymentStatus()).isEqualTo("REFUNDED");
        verify(affiliate).reverseSaas(invoice, "REFUNDED");

        // Event lặp → không làm lại.
        assertThat(service.applyRefund("SUB-41-RF", "REFUNDED")).isFalse();
        verify(affiliate, times(1)).reverseSaas(any(), any());
    }

    @Test
    void refundOfUnpaidInvoiceIsIgnored() {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .orderId("SUB-41-P").paymentStatus("PENDING").build();
        when(invoices.findByOrderId("SUB-41-P")).thenReturn(Optional.of(invoice));

        assertThat(service.applyRefund("SUB-41-P", "x")).isFalse();
        assertThat(invoice.getPaymentStatus()).isEqualTo("PENDING");
        verifyNoInteractions(affiliate);
    }
}
