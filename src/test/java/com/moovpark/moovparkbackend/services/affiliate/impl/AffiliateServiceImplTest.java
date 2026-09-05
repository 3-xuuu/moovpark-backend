package com.moovpark.moovparkbackend.services.affiliate.impl;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.AffiliateRule;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateRuleRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Bao ve 2 duong tinh hoa hong (accrueSaas Luong 1, accrueRoyalty Luong 2) —
 * day la noi tien that ra khoi/vao he thong, sai 1 dieu kien la mat tien hoac
 * chi trung. Moi test chi doi 1 dieu kien de biet chinh xac guard nao vo.
 */
class AffiliateServiceImplTest {

    private static final long AFFILIATE_ID = 100L;
    private static final long REFERRAL_ID = 200L;
    private static final Integer REFERRED_PARTNER_ID = 55;
    private static final Integer REFERRER_PARTNER_ID = 9;

    private AffiliateAccountRepository accountRepository;
    private AffiliateReferralRepository referralRepository;
    private AffiliateRuleRepository ruleRepository;
    private AffiliateCommissionRepository commissionRepository;
    private PartnerRepository partnerRepository;
    private com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository invoiceRepository;
    private PlanQuotaValidator quotaValidator;
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    private AffiliateServiceImpl service;

    @BeforeEach
    void setUp() {
        accountRepository = mock(AffiliateAccountRepository.class);
        referralRepository = mock(AffiliateReferralRepository.class);
        ruleRepository = mock(AffiliateRuleRepository.class);
        commissionRepository = mock(AffiliateCommissionRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        invoiceRepository = mock(com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository.class);
        quotaValidator = mock(PlanQuotaValidator.class);
        eventPublisher = mock(org.springframework.context.ApplicationEventPublisher.class);
        service = new AffiliateServiceImpl(accountRepository, referralRepository, ruleRepository, commissionRepository, partnerRepository, invoiceRepository, quotaValidator, eventPublisher);

        // Mac dinh: affiliate ACTIVE, referrer duoc phep dung feature AFFILIATE.
        when(quotaValidator.snapshot(REFERRER_PARTNER_ID)).thenReturn(
                new PlanQuotaValidator.QuotaSnapshot("Professional", Map.of(), Map.of(PlanFeature.AFFILIATE, true)));
    }

    // ──────────────────── accrueSaas — Luong 1 ────────────────────

    private InvoiceSubscription paidInvoice() {
        InvoiceSubscription inv = new InvoiceSubscription();
        inv.setId(1);
        inv.setPartnerId(REFERRED_PARTNER_ID);
        inv.setPurchaseType("UPGRADE");
        inv.setPlanName("Professional");
        inv.setTotalAmount(BigDecimal.valueOf(2_400_000));
        inv.setCurrency("VND");
        return inv;
    }

    private AffiliateReferral referral() {
        return AffiliateReferral.builder()
                .id(REFERRAL_ID)
                .affiliateId(AFFILIATE_ID)
                .referredType(AffiliateReferredType.PARTNER)
                .referredRefId(REFERRED_PARTNER_ID)
                .build();
    }

    private AffiliateAccount activeAffiliate() {
        return AffiliateAccount.builder()
                .id(AFFILIATE_ID)
                .referrerType(AffiliateReferrerType.PARTNER)
                .referrerRefId(REFERRER_PARTNER_ID)
                .code("REF12345")
                .displayName("Test Affiliate")
                .status("ACTIVE")
                .build();
    }

    private AffiliateRule saasRule(BigDecimal percent) {
        return AffiliateRule.builder()
                .id(1L)
                .productLine(AffiliateProductLine.SAAS_PROFESSIONAL)
                .commissionPercent(percent)
                .recurringMonths(0)
                .isActive(true)
                .validFrom(LocalDateTime.now().minusDays(1))
                .build();
    }

    private void stubHappyPathSaas() {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(commissionRepository.existsByReferralIdAndSourceType(REFERRAL_ID, AffiliateCommissionSourceType.SAAS_INVOICE))
                .thenReturn(false);
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(activeAffiliate()));
        when(ruleRepository.findActiveRule(eq(AffiliateProductLine.SAAS_PROFESSIONAL), any()))
                .thenReturn(Optional.of(saasRule(new BigDecimal("10.00"))));
    }

    @Test
    void accrueSaas_happyPath_savesCommissionWithCorrectAmount() {
        stubHappyPathSaas();

        service.accrueSaas(paidInvoice());

        var captor = ArgumentCaptor.forClass(com.moovpark.moovparkbackend.models.AffiliateCommission.class);
        verify(commissionRepository).save(captor.capture());
        var saved = captor.getValue();
        // 2,400,000 x 10% = 240,000 — dung nguyen van cong thuc business (khong lam tron sai huong).
        assertThat(saved.getCommissionAmount()).isEqualTo(240_000L);
        assertThat(saved.getBaseAmount()).isEqualTo(2_400_000L);
        assertThat(saved.getSourceType()).isEqualTo(AffiliateCommissionSourceType.SAAS_INVOICE);
        assertThat(saved.getStatus()).isEqualTo(AffiliateCommissionStatus.HOLD);
        assertThat(saved.getCurrency()).isEqualTo("VND");
    }

    @Test
    void accrueSaas_perAffiliateOverride_beatsSharedRule() {
        stubHappyPathSaas(); // rule chung 10%
        // Cung affiliate do nhung co muc dam phan rieng 25%.
        AffiliateAccount negotiated = activeAffiliate();
        negotiated.setCommissionPercentOverride(new BigDecimal("25.00"));
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(negotiated));

        service.accrueSaas(paidInvoice());

        var captor = ArgumentCaptor.forClass(com.moovpark.moovparkbackend.models.AffiliateCommission.class);
        verify(commissionRepository).save(captor.capture());
        var saved = captor.getValue();
        // 2,400,000 x 25% = 600,000 — KHONG phai 240,000 cua rule chung.
        assertThat(saved.getCommissionAmount()).isEqualTo(600_000L);
        // Snapshot phai ghi muc THUC AP, khong phai muc chung — neu ghi nham muc
        // chung thi bao cao/doi soat sau nay se khong khop voi so tien da tra.
        assertThat(saved.getCommissionPercent()).isEqualByComparingTo(new BigDecimal("25.00"));
    }

    @Test
    void accrueSaas_zeroOverride_fallsBackToSharedRule() {
        stubHappyPathSaas(); // rule chung 10%
        // 0 phai duoc hieu la "khong dam phan rieng" chu KHONG phai "hoa hong 0%",
        // neu khong admin go 0 se vo tinh cat sach hoa hong cua nguoi do.
        AffiliateAccount zeroOverride = activeAffiliate();
        zeroOverride.setCommissionPercentOverride(BigDecimal.ZERO);
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(zeroOverride));

        service.accrueSaas(paidInvoice());

        var captor = ArgumentCaptor.forClass(com.moovpark.moovparkbackend.models.AffiliateCommission.class);
        verify(commissionRepository).save(captor.capture());
        assertThat(captor.getValue().getCommissionAmount()).isEqualTo(240_000L);
    }

    @Test
    void accrueSaas_noReferral_doesNothing() {
        when(referralRepository.findByReferredTypeAndReferredRefId(any(), any())).thenReturn(Optional.empty());

        service.accrueSaas(paidInvoice());

        verifyNoInteractions(commissionRepository);
    }

    @Test
    void accrueSaas_topUpPurchase_doesNothing() {
        InvoiceSubscription inv = paidInvoice();
        inv.setPurchaseType("TOP_UP");

        service.accrueSaas(inv);

        // Khong duoc di xa toi ca buoc tra referral — top-up khong bao gio la doi tuong tinh.
        verifyNoInteractions(referralRepository, commissionRepository);
    }

    @Test
    void accrueSaas_notProfessionalPlan_doesNothing() {
        InvoiceSubscription inv = paidInvoice();
        inv.setPlanName("Trial");

        service.accrueSaas(inv);

        verifyNoInteractions(referralRepository, commissionRepository);
    }

    @Test
    void accrueSaas_alreadyHasCommission_doesNotDoubleAccrue() {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(commissionRepository.existsByReferralIdAndSourceType(REFERRAL_ID, AffiliateCommissionSourceType.SAAS_INVOICE))
                .thenReturn(true); // gia han lan 2 cua cung 1 khach — KHONG phai khach moi

        service.accrueSaas(paidInvoice());

        verify(commissionRepository, never()).save(any());
    }

    @Test
    void accrueSaas_suspendedAffiliate_doesNothing() {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(commissionRepository.existsByReferralIdAndSourceType(anyLong(), any())).thenReturn(false);
        AffiliateAccount suspended = activeAffiliate();
        suspended.setStatus("SUSPENDED");
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(suspended));

        service.accrueSaas(paidInvoice());

        verify(commissionRepository, never()).save(any());
    }

    @Test
    void accrueSaas_referrerPlanDoesNotAllowAffiliateFeature_doesNothing() {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(commissionRepository.existsByReferralIdAndSourceType(anyLong(), any())).thenReturn(false);
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(activeAffiliate()));
        // Trial khong duoc kiem hoa hong (chan farm tai khoan free).
        when(quotaValidator.snapshot(REFERRER_PARTNER_ID)).thenReturn(
                new PlanQuotaValidator.QuotaSnapshot("Trial", Map.of(), Map.of(PlanFeature.AFFILIATE, false)));

        service.accrueSaas(paidInvoice());

        verify(commissionRepository, never()).save(any());
    }

    @Test
    void accrueSaas_noActiveRule_doesNothing() {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(commissionRepository.existsByReferralIdAndSourceType(anyLong(), any())).thenReturn(false);
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(activeAffiliate()));
        when(ruleRepository.findActiveRule(eq(AffiliateProductLine.SAAS_PROFESSIONAL), any())).thenReturn(Optional.empty());

        service.accrueSaas(paidInvoice());

        verify(commissionRepository, never()).save(any());
    }

    // ──────────────────── accrueRoyalty — Luong 2 ────────────────────

    private RoyaltyPeriod collectedPeriod(long feeAmount) {
        return RoyaltyPeriod.builder()
                .id(500L)
                .partnerId(REFERRED_PARTNER_ID)
                .period("2026-07")
                .feeAmount(feeAmount)
                .feeRateSnapshot(new BigDecimal("5.00"))
                .currency("VND")
                .status(RoyaltyPeriodStatus.COLLECTED)
                .build();
    }

    private AffiliateRule franchiseRule(BigDecimal percent, Integer recurringMonths) {
        return AffiliateRule.builder()
                .id(2L)
                .productLine(AffiliateProductLine.MOOVOS_FRANCHISE)
                .commissionPercent(percent)
                .recurringMonths(recurringMonths)
                .isActive(true)
                .validFrom(LocalDateTime.now().minusDays(1))
                .build();
    }

    private AffiliateRule licensingRule(BigDecimal percent, Integer recurringMonths) {
        return AffiliateRule.builder()
                .id(3L)
                .productLine(AffiliateProductLine.MOOVPARK_LICENSING)
                .commissionPercent(percent)
                .recurringMonths(recurringMonths)
                .isActive(true)
                .validFrom(LocalDateTime.now().minusDays(1))
                .build();
    }

    /** CENTER goi Hyper License — nhanh MOOVOS_FRANCHISE (mirror AdminInvestmentController isFranchise=true). */
    private Partner hyperCenterPartner() {
        return Partner.builder().id(REFERRED_PARTNER_ID).type(PartnerType.CENTER).build();
    }

    /** COMPLEX — nhanh MOOVPARK_LICENSING (mirror AdminInvestmentController isFranchise=false). */
    private Partner complexPartner() {
        return Partner.builder().id(REFERRED_PARTNER_ID).type(PartnerType.COMPLEX).build();
    }

    private void stubHappyPathRoyalty(Integer recurringMonths, long paidSoFar) {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(partnerRepository.findById(REFERRED_PARTNER_ID)).thenReturn(Optional.of(hyperCenterPartner()));
        when(ruleRepository.findActiveRule(eq(AffiliateProductLine.MOOVOS_FRANCHISE), any()))
                .thenReturn(Optional.of(franchiseRule(new BigDecimal("10.00"), recurringMonths)));
        when(commissionRepository.countByReferralIdAndSourceType(REFERRAL_ID, AffiliateCommissionSourceType.FRANCHISE_ROYALTY))
                .thenReturn(paidSoFar);
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(activeAffiliate()));
    }

    @Test
    void accrueRoyalty_happyPath_commissionIsPercentOfFeeAmount_notGross() {
        // spec: "doi tac nhan 10% CUA PHAN Moov Park nhan duoc" — base PHAI la feeAmount
        // (da la 5% cua gross), KHONG phai gross goc cua trung tam.
        stubHappyPathRoyalty(null, 0);

        service.accrueRoyalty(collectedPeriod(5_000_000L)); // feeAmount = 5tr (da la 5% cua 100tr)

        var captor = ArgumentCaptor.forClass(com.moovpark.moovparkbackend.models.AffiliateCommission.class);
        verify(commissionRepository).save(captor.capture());
        var saved = captor.getValue();
        assertThat(saved.getBaseAmount()).isEqualTo(5_000_000L);
        assertThat(saved.getCommissionAmount()).isEqualTo(500_000L); // 10% cua 5tr, KHONG phai 10% cua 100tr
        assertThat(saved.getSourceType()).isEqualTo(AffiliateCommissionSourceType.FRANCHISE_ROYALTY);
        assertThat(saved.getPeriod()).isEqualTo("2026-07");
    }

    @Test
    void accrueRoyalty_complexPartner_usesLicensingRule_notFranchiseRule() {
        // F4: COMPLEX (MoovPark Licensing) phai tra rule MOOVPARK_LICENSING, KHONG
        // phai MOOVOS_FRANCHISE dung chung nhu truoc — 2 dong san pham gia tri hop
        // dong khac han nhau can dam phan % rieng.
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(partnerRepository.findById(REFERRED_PARTNER_ID)).thenReturn(Optional.of(complexPartner()));
        when(ruleRepository.findActiveRule(eq(AffiliateProductLine.MOOVPARK_LICENSING), any()))
                .thenReturn(Optional.of(licensingRule(new BigDecimal("15.00"), null)));
        when(commissionRepository.countByReferralIdAndSourceType(REFERRAL_ID, AffiliateCommissionSourceType.FRANCHISE_ROYALTY))
                .thenReturn(0L);
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(activeAffiliate()));

        service.accrueRoyalty(collectedPeriod(5_000_000L));

        var captor = ArgumentCaptor.forClass(com.moovpark.moovparkbackend.models.AffiliateCommission.class);
        verify(commissionRepository).save(captor.capture());
        // 15% cua 5tr = 750,000 — KHONG phai 10% (muc franchiseRule) neu lo tra nham rule.
        assertThat(captor.getValue().getCommissionAmount()).isEqualTo(750_000L);
        verify(ruleRepository, never()).findActiveRule(eq(AffiliateProductLine.MOOVOS_FRANCHISE), any());
    }

    @Test
    void accrueRoyalty_noReferral_doesNothing() {
        when(referralRepository.findByReferredTypeAndReferredRefId(any(), any())).thenReturn(Optional.empty());

        service.accrueRoyalty(collectedPeriod(5_000_000L));

        verifyNoInteractions(commissionRepository);
    }

    @Test
    void accrueRoyalty_partnerNotFound_doesNothing() {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, REFERRED_PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(partnerRepository.findById(REFERRED_PARTNER_ID)).thenReturn(Optional.empty());

        service.accrueRoyalty(collectedPeriod(5_000_000L));

        verify(commissionRepository, never()).save(any());
    }

    @Test
    void accrueRoyalty_recurringMonthsCapReached_doesNothing() {
        // Rule gioi han 3 ky, da tra du 3 ky roi -> ky thu 4 KHONG duoc tinh nua.
        stubHappyPathRoyalty(3, 3);

        service.accrueRoyalty(collectedPeriod(5_000_000L));

        verify(commissionRepository, never()).save(any());
    }

    @Test
    void accrueRoyalty_recurringMonthsCapNotYetReached_stillAccrues() {
        stubHappyPathRoyalty(3, 2); // da tra 2/3 ky -> ky nay van con duoc tinh

        service.accrueRoyalty(collectedPeriod(5_000_000L));

        verify(commissionRepository).save(any());
    }

    @Test
    void accrueRoyalty_recurringMonthsNull_neverCapsRegardlessOfCount() {
        // NULL = tron doi hop dong -> du da tra 999 ky van tiep tuc tinh.
        stubHappyPathRoyalty(null, 999);

        service.accrueRoyalty(collectedPeriod(5_000_000L));

        verify(commissionRepository).save(any());
    }

    @Test
    void accrueRoyalty_zeroFeeAmount_doesNothing() {
        stubHappyPathRoyalty(null, 0);

        service.accrueRoyalty(collectedPeriod(0L));

        verify(commissionRepository, never()).save(any());
    }

    // ===================================================
    // resolveCheckoutDiscount — B1: ma affiliate = ma giam gia luc checkout
    // ===================================================

    @Test
    void resolveCheckoutDiscount_codeNotFound_returnsEmpty() {
        when(accountRepository.findByCode("NOTFOUND")).thenReturn(Optional.empty());

        var result = service.resolveCheckoutDiscount("NotFound", 1_000_000L, true);

        assertThat(result).isEmpty();
    }

    @Test
    void resolveCheckoutDiscount_suspendedAffiliate_returnsEmpty() {
        AffiliateAccount suspended = AffiliateAccount.builder()
                .id(AFFILIATE_ID).code("ABC12345").status("SUSPENDED")
                .customerDiscountPercent(new BigDecimal("10.00")).build();
        when(accountRepository.findByCode("ABC12345")).thenReturn(Optional.of(suspended));

        assertThat(service.resolveCheckoutDiscount("abc12345", 1_000_000L, true)).isEmpty();
    }

    @Test
    void resolveCheckoutDiscount_activeWithDiscount_computesPercentOffBaseAmount() {
        AffiliateAccount kol = AffiliateAccount.builder()
                .id(AFFILIATE_ID).code("KOL10PCT").status("ACTIVE")
                .customerDiscountPercent(new BigDecimal("10.00")).build();
        when(accountRepository.findByCode("KOL10PCT")).thenReturn(Optional.of(kol));

        var result = service.resolveCheckoutDiscount("kol10pct", 1_000_000L, true);

        assertThat(result).isPresent();
        assertThat(result.get().discountAmount()).isEqualTo(100_000L);
        assertThat(result.get().finalAmount()).isEqualTo(900_000L);
    }

    @Test
    void resolveCheckoutDiscount_activeWithoutDiscount_stillMatchesWithZeroDiscount() {
        // Mã KHÔNG cấu hình discount% vẫn hợp lệ ở checkout (chỉ để attribute()
        // gắn referral cho khách cũ — A1), KHÔNG rơi xuống thử như promo code.
        AffiliateAccount kol = AffiliateAccount.builder()
                .id(AFFILIATE_ID).code("NODISCNT").status("ACTIVE")
                .customerDiscountPercent(null).build();
        when(accountRepository.findByCode("NODISCNT")).thenReturn(Optional.of(kol));

        var result = service.resolveCheckoutDiscount("nodiscnt", 1_000_000L, true);

        assertThat(result).isPresent();
        assertThat(result.get().discountAmount()).isZero();
        assertThat(result.get().finalAmount()).isEqualTo(1_000_000L);
    }

    @Test
    void resolveCheckoutDiscount_discountNeverExceedsBaseAmount() {
        AffiliateAccount kol = AffiliateAccount.builder()
                .id(AFFILIATE_ID).code("FULLOFF1").status("ACTIVE")
                .customerDiscountPercent(new BigDecimal("100.00")).build();
        when(accountRepository.findByCode("FULLOFF1")).thenReturn(Optional.of(kol));

        var result = service.resolveCheckoutDiscount("fulloff1", 500_000L, true);

        assertThat(result.get().discountAmount()).isEqualTo(500_000L);
        assertThat(result.get().finalAmount()).isZero();
    }

    @Test
    void resolveCheckoutDiscount_blankCode_returnsEmpty() {
        assertThat(service.resolveCheckoutDiscount("", 1_000_000L, true)).isEmpty();
        assertThat(service.resolveCheckoutDiscount(null, 1_000_000L, true)).isEmpty();
        verify(accountRepository, never()).findByCode(any());
    }

    @Test
    void resolveCheckoutDiscount_zeroBaseAmount_returnsEmpty() {
        assertThat(service.resolveCheckoutDiscount("KOL10PCT", 0L, true)).isEmpty();
    }

    // ===================================================
    // A2 — han dung + tran luot cua quyen GIAM GIA (V20260905_12).
    //
    // Nguyen tac chung cua ca nhom test nay: het han/het luot chi lam MAT PHAN
    // GIAM GIA, KHONG lam mat ma. Optional VAN present de applyPaidInvoice con
    // gan referral (KOL van an hoa hong); tra empty se khien caller dem code di
    // thu nhu promo roi bao "ma khong ton tai" — sai ca 2 dang.
    // ===================================================

    private AffiliateAccount discountKol(java.time.LocalDateTime validTo, Integer maxRedemptions) {
        return AffiliateAccount.builder()
                .id(AFFILIATE_ID).code("KOLLIMIT").status("ACTIVE")
                .customerDiscountPercent(new BigDecimal("10.00"))
                .discountValidTo(validTo)
                .discountMaxRedemptions(maxRedemptions)
                .build();
    }

    @Test
    void resolveCheckoutDiscount_discountExpired_stillMatchesButZeroDiscount() {
        when(accountRepository.findByCode("KOLLIMIT"))
                .thenReturn(Optional.of(discountKol(java.time.LocalDateTime.now().minusDays(1), null)));

        var result = service.resolveCheckoutDiscount("kollimit", 1_000_000L, true);

        assertThat(result).isPresent();
        assertThat(result.get().discountAmount()).isZero();
        assertThat(result.get().finalAmount()).isEqualTo(1_000_000L);
    }

    @Test
    void resolveCheckoutDiscount_discountWindowStillOpen_appliesDiscount() {
        when(accountRepository.findByCode("KOLLIMIT"))
                .thenReturn(Optional.of(discountKol(java.time.LocalDateTime.now().plusDays(30), null)));

        var result = service.resolveCheckoutDiscount("kollimit", 1_000_000L, true);

        assertThat(result.get().discountAmount()).isEqualTo(100_000L);
    }

    @Test
    void resolveCheckoutDiscount_redemptionCapReached_stillMatchesButZeroDiscount() {
        when(accountRepository.findByCode("KOLLIMIT")).thenReturn(Optional.of(discountKol(null, 50)));
        when(invoiceRepository.countPaidAffiliateDiscountUses("KOLLIMIT")).thenReturn(50L);

        var result = service.resolveCheckoutDiscount("kollimit", 1_000_000L, true);

        assertThat(result).isPresent();
        assertThat(result.get().discountAmount()).isZero();
    }

    @Test
    void resolveCheckoutDiscount_redemptionCapNotReached_appliesDiscount() {
        when(accountRepository.findByCode("KOLLIMIT")).thenReturn(Optional.of(discountKol(null, 50)));
        when(invoiceRepository.countPaidAffiliateDiscountUses("KOLLIMIT")).thenReturn(49L);

        var result = service.resolveCheckoutDiscount("kollimit", 1_000_000L, true);

        assertThat(result.get().discountAmount()).isEqualTo(100_000L);
    }

    @Test
    void resolveCheckoutDiscount_noLimitsConfigured_skipsUsageQuery() {
        // Account cu (truoc migration) co ca 2 cot NULL — khong duoc phat sinh
        // them 1 query dem cho MOI lan checkout cua moi ma khong gioi han.
        when(accountRepository.findByCode("KOLLIMIT")).thenReturn(Optional.of(discountKol(null, null)));

        var result = service.resolveCheckoutDiscount("kollimit", 1_000_000L, true);

        assertThat(result.get().discountAmount()).isEqualTo(100_000L);
        verify(invoiceRepository, never()).countPaidAffiliateDiscountUses(any());
    }
}
