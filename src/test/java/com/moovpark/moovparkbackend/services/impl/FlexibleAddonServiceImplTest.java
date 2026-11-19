package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.FlexibleAddonSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.FlexibleAddonSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FlexibleAddonServiceImplTest {

    private PartnerRepository partners;
    private FlexibleAddonSubscriptionRepository subscriptions;
    /** §9.1: bật add-on Website phải xả cache ISR để trang lên ngay, không đợi TTL 60s. */
    private com.moovpark.moovparkbackend.services.RevalidationService revalidation;
    private FlexibleAddonServiceImpl service;

    @BeforeEach
    void setUp() {
        partners = mock(PartnerRepository.class);
        subscriptions = mock(FlexibleAddonSubscriptionRepository.class);
        revalidation = mock(com.moovpark.moovparkbackend.services.RevalidationService.class);
        service = new FlexibleAddonServiceImpl(partners, subscriptions, revalidation);
    }

    @Test
    void catalogPublishesNetAndListPrices() {
        var website = service.getCatalog().stream()
                .filter(item -> item.code().equals("WEBSITE_CUSTOM_DOMAIN"))
                .findFirst().orElseThrow();
        var talent = service.getCatalog().stream()
                .filter(item -> item.code().equals("TALENT_NETWORK"))
                .findFirst().orElseThrow();

        assertThat(website.monthlyPriceVnd()).isEqualTo(750_000L);
        assertThat(website.monthlyPriceUsdCents()).isEqualTo(2_900L);
        assertThat(website.listPriceVnd()).isEqualTo(1_500_000L);
        assertThat(website.discountPercent()).isEqualTo(50);
        assertThat(talent.monthlyPriceVnd()).isEqualTo(750_000L);
        assertThat(talent.monthlyPriceUsdCents()).isEqualTo(2_900L);
        assertThat(talent.trialMonths()).isEqualTo(12);
        assertThat(talent.renewalMode()).isEqualTo("PAYMENT_CONFIRMATION_REQUIRED");
        assertThat(talent.termsVersion()).isEqualTo("talent-launch-2026-09");
    }

    @Test
    void branchInheritsRootTalentEntitlement() {
        Partner root = paidProfessional(10);
        Partner branch = Partner.builder().id(11).parentId(10).planName("Professional").isTrial(false).build();
        FlexibleAddonSubscription talent = FlexibleAddonSubscription.builder()
                .rootPartnerId(10)
                .addonCode(FlexibleAddonCode.TALENT_NETWORK)
                .status(FlexibleAddonSubscription.Status.TRIALING)
                .source(FlexibleAddonSubscription.Source.BUNDLED)
                .startedAt(LocalDateTime.now().minusDays(1))
                .trialEndsAt(LocalDateTime.now().plusMonths(11))
                .build();
        when(partners.findById(11)).thenReturn(Optional.of(branch));
        when(partners.findById(10)).thenReturn(Optional.of(root));
        when(subscriptions.findByRootPartnerIdAndAddonCode(10, FlexibleAddonCode.TALENT_NETWORK))
                .thenReturn(Optional.of(talent));

        assertThat(service.hasEntitlement(11, FlexibleAddonCode.TALENT_NETWORK)).isTrue();
    }

    @Test
    void branchCannotStartTrialOrManageRootBilling() {
        Partner branch = Partner.builder()
                .id(11)
                .type(PartnerType.PARTNER)
                .parentId(10)
                .planName("Professional")
                .isTrial(false)
                .build();
        when(partners.findById(11)).thenReturn(Optional.of(branch));

        assertThatThrownBy(() -> service.activateTalentTrial(
                11, true, "talent-launch-2026-09"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("root Center");
        assertThatThrownBy(() -> service.cancelAtPeriodEnd(
                11, FlexibleAddonCode.TALENT_NETWORK))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("root Center");

        verifyNoInteractions(subscriptions);
    }

    @Test
    void nonTenantAccountCannotPurchaseAddon() {
        Partner nonTenant = Partner.builder()
                .id(12)
                .type(PartnerType.MOOVPASS)
                .planName("Professional")
                .isTrial(false)
                .subscriptionExpiry(LocalDateTime.now().plusMonths(2))
                .build();

        assertThatThrownBy(() -> service.assertPaidCheckoutAllowed(
                nonTenant, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Center or Complex");

        verifyNoInteractions(subscriptions);
    }

    @Test
    void hyperLicenseIncludesWebsiteWithoutSeparateRow() {
        Partner hyper = Partner.builder().id(20).planName("Hyper License").isTrial(false).build();
        when(partners.findById(20)).thenReturn(Optional.of(hyper));

        assertThat(service.hasEntitlement(20, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN)).isTrue();
        verifyNoInteractions(subscriptions);
    }

    @Test
    void talentTrialIsCreatedOnceAndCannotRestartAfterExpiry() {
        Partner root = paidProfessional(30);
        when(partners.findById(30)).thenReturn(Optional.of(root));
        when(subscriptions.findByRootPartnerIdAndAddonCode(30, FlexibleAddonCode.TALENT_NETWORK))
                .thenReturn(Optional.empty());
        when(subscriptions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var activated = service.activateTalentTrial(30, true, "talent-launch-2026-09");
        assertThat(activated.status()).isEqualTo("TRIALING");
        assertThat(activated.trialEndsAt()).isAfter(LocalDateTime.now().plusMonths(11));

        FlexibleAddonSubscription expired = FlexibleAddonSubscription.builder()
                .rootPartnerId(30)
                .addonCode(FlexibleAddonCode.TALENT_NETWORK)
                .status(FlexibleAddonSubscription.Status.TRIALING)
                .source(FlexibleAddonSubscription.Source.SELF_SERVE)
                .startedAt(LocalDateTime.now().minusMonths(13))
                .trialEndsAt(LocalDateTime.now().minusMonths(1))
                .build();
        when(subscriptions.findByRootPartnerIdAndAddonCode(30, FlexibleAddonCode.TALENT_NETWORK))
                .thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.activateTalentTrial(30, true, "talent-launch-2026-09"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    void talentTrialRejectsMissingOrStaleTermsVersion() {
        Partner root = paidProfessional(31);
        when(partners.findById(31)).thenReturn(Optional.of(root));

        assertThatThrownBy(() -> service.activateTalentTrial(31, true, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("missing or out of date");
        assertThatThrownBy(() -> service.activateTalentTrial(31, true, "old-terms"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("missing or out of date");

        verifyNoInteractions(subscriptions);
    }

    @Test
    void activatingWebsiteAddon_flushesThePublicPageCache() {
        // Không có bước này: khách vừa trả tiền vẫn thấy trang "tạm ngưng" tới 60 giây
        // (TTL ISR) và tưởng thanh toán thất bại — §9.1.
        when(subscriptions.findByRootPartnerIdAndAddonCode(40, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN))
                .thenReturn(Optional.empty());
        when(subscriptions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.fulfillBundledAddons(40, java.util.List.of(FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN),
                1, false, null);

        verify(revalidation).invalidateByPartnerId(40);
    }

    @Test
    void activatingTalent_doesNotTouchThePublicPageCache() {
        // Talent không xuất hiện trên trang public → xả cache là vô cớ.
        when(subscriptions.findByRootPartnerIdAndAddonCode(41, FlexibleAddonCode.TALENT_NETWORK))
                .thenReturn(Optional.empty());
        when(subscriptions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.fulfillBundledAddons(41, java.util.List.of(FlexibleAddonCode.TALENT_NETWORK),
                1, true, "talent-launch-2026-09");

        verifyNoInteractions(revalidation);
    }

    @Test
    void entitledRootIdsKeepsOnlyEffectiveAddonsOnActivePaidPlans() {
        Partner active = paidProfessional(30);
        Partner trialPlan = Partner.builder().id(31).type(PartnerType.CENTER).planName("Professional").isTrial(true).build();
        Partner expiredAddon = paidProfessional(32);
        java.util.function.BiFunction<Integer, LocalDateTime, FlexibleAddonSubscription> addon = (root, end) ->
                FlexibleAddonSubscription.builder().rootPartnerId(root).addonCode(FlexibleAddonCode.TALENT_NETWORK)
                        .status(FlexibleAddonSubscription.Status.ACTIVE).source(FlexibleAddonSubscription.Source.BUNDLED)
                        .startedAt(LocalDateTime.now().minusMonths(1)).currentPeriodEnd(end).build();
        when(subscriptions.findByAddonCodeAndStatusIn(eq(FlexibleAddonCode.TALENT_NETWORK), any()))
                .thenReturn(java.util.List.of(addon.apply(30, LocalDateTime.now().plusDays(5)),
                        addon.apply(31, LocalDateTime.now().plusDays(5)), addon.apply(32, LocalDateTime.now().minusDays(1))));
        when(partners.findAllById(any())).thenAnswer(inv -> {
            java.util.Collection<Integer> ids = inv.getArgument(0);
            return java.util.stream.Stream.of(active, trialPlan, expiredAddon).filter(p -> ids.contains(p.getId())).toList();
        });

        assertThat(service.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK)).containsExactly(30);
    }

    private Partner paidProfessional(int id) {
        return Partner.builder()
                .id(id)
                .type(PartnerType.CENTER)
                .planName("Professional")
                .isTrial(false)
                .subscriptionExpiry(LocalDateTime.now().plusMonths(2))
                .build();
    }
}
