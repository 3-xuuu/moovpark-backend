package com.moovpark.moovparkbackend.services.affiliate;

import com.moovpark.moovparkbackend.dto.response.AdminAffiliateResponses.AffiliateDiagnosis;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.AffiliateRule;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateRuleRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Cong cu chan doan chi co gia tri neu no NOI DUNG SU THAT — mot cong cu tra
 * loi sai con te hon khong co cong cu, vi nguoi dung se tin no.
 *
 * <p>Moi test o day chot MOT nguyen nhan chan, doi dung 1 dieu kien so voi ca
 * hop chay tot, de khi guard ben accrueSaas doi ma quen dong bo sang day thi
 * test vo ngay tai dung dong tuong ung.</p>
 */
class AffiliateDiagnosticServiceTest {

    private static final Integer PARTNER_ID = 55;      // khach mua goi
    private static final Integer REFERRER_PARTNER_ID = 9; // trung tam gioi thieu
    private static final long AFFILIATE_ID = 100L;
    private static final long REFERRAL_ID = 200L;

    private PartnerRepository partnerRepository;
    private AffiliateReferralRepository referralRepository;
    private AffiliateAccountRepository accountRepository;
    private AffiliateCommissionRepository commissionRepository;
    private AffiliateRuleRepository ruleRepository;
    private InvoiceSubscriptionRepository invoiceRepository;
    private PlanQuotaValidator quotaValidator;

    private AffiliateDiagnosticService service;

    @BeforeEach
    void setUp() {
        partnerRepository = mock(PartnerRepository.class);
        referralRepository = mock(AffiliateReferralRepository.class);
        accountRepository = mock(AffiliateAccountRepository.class);
        commissionRepository = mock(AffiliateCommissionRepository.class);
        ruleRepository = mock(AffiliateRuleRepository.class);
        invoiceRepository = mock(InvoiceSubscriptionRepository.class);
        quotaValidator = mock(PlanQuotaValidator.class);
        service = new AffiliateDiagnosticService(partnerRepository, referralRepository, accountRepository,
                commissionRepository, ruleRepository, invoiceRepository, quotaValidator);

        // Truong hop nen: khach ton tai, da gan cho 1 KOL ACTIVE, co rule hieu luc.
        Partner partner = new Partner();
        partner.setId(PARTNER_ID);
        partner.setName("Trung tam Hoa Sua");
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(partner));

        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, PARTNER_ID))
                .thenReturn(Optional.of(referral()));
        when(referralRepository.findById(REFERRAL_ID)).thenReturn(Optional.of(referral()));
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(activeKol()));
        when(ruleRepository.findActiveRule(eq(AffiliateProductLine.SAAS_PROFESSIONAL), any()))
                .thenReturn(Optional.of(AffiliateRule.builder()
                        .id(1L).productLine(AffiliateProductLine.SAAS_PROFESSIONAL)
                        .commissionPercent(new BigDecimal("10.00")).isActive(true).build()));
        when(invoiceRepository.findByPartnerIdOrderByCreatedAtDesc(PARTNER_ID)).thenReturn(List.of());
    }

    private AffiliateReferral referral() {
        return AffiliateReferral.builder()
                .id(REFERRAL_ID).affiliateId(AFFILIATE_ID)
                .referredType(AffiliateReferredType.PARTNER).referredRefId(PARTNER_ID)
                .codeSnapshot("KOL10PCT").source(AffiliateAttributionSource.LINK)
                .attributedAt(LocalDateTime.now().minusDays(30))
                .build();
    }

    /** KOL standalone: khong co goi nao nen guard "goi cho phep affiliate" khong ap. */
    private AffiliateAccount activeKol() {
        return AffiliateAccount.builder()
                .id(AFFILIATE_ID).code("KOL10PCT").displayName("Lan Anh")
                .referrerType(AffiliateReferrerType.STANDALONE).status("ACTIVE")
                .build();
    }

    private InvoiceSubscription paidUpgrade() {
        InvoiceSubscription inv = new InvoiceSubscription();
        inv.setId(777);
        inv.setOrderId("MP777");
        inv.setPartnerId(PARTNER_ID);
        inv.setPlanName("Professional");
        inv.setPurchaseType("UPGRADE");
        inv.setPaymentStatus("PAID");
        inv.setTotalAmount(java.math.BigDecimal.valueOf(2_400_000L));
        inv.setCurrency("VND");
        return inv;
    }

    @Test
    void partnerNotFound_saysSo() {
        when(partnerRepository.findById(999)).thenReturn(Optional.empty());

        AffiliateDiagnosis d = service.diagnose(999);

        assertThat(d.attributed()).isFalse();
        assertThat(d.blockers()).hasSize(1);
        assertThat(d.blockers().get(0)).contains("No customer (partner) found");
    }

    @Test
    void noReferral_reportsUnattributedAndStopsThere() {
        when(referralRepository.findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, PARTNER_ID))
                .thenReturn(Optional.empty());

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.attributed()).isFalse();
        assertThat(d.affiliateId()).isNull();
        assertThat(d.blockers()).singleElement().asString().contains("CHƯA được gắn");
    }

    @Test
    void suspendedAffiliate_isReportedAsBlocker() {
        AffiliateAccount suspended = activeKol();
        suspended.setStatus("SUSPENDED");
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(suspended));

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.attributed()).isTrue();
        assertThat(d.blockers()).anySatisfy(b -> assertThat(b).contains("SUSPENDED"));
    }

    @Test
    void missingRule_isReportedAsBlocker() {
        when(ruleRepository.findActiveRule(eq(AffiliateProductLine.SAAS_PROFESSIONAL), any()))
                .thenReturn(Optional.empty());

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.blockers()).anySatisfy(b -> assertThat(b).contains("tỷ lệ hoa hồng"));
    }

    @Test
    void referrerPlanWithoutAffiliateFeature_isReportedAsBlocker() {
        // Affiliate la 1 PARTNER (khong phai KOL standalone) → guard goi moi ap dung.
        AffiliateAccount partnerAffiliate = AffiliateAccount.builder()
                .id(AFFILIATE_ID).code("CENTER01").displayName("Trung tam gioi thieu")
                .referrerType(AffiliateReferrerType.PARTNER).referrerRefId(REFERRER_PARTNER_ID)
                .status("ACTIVE").build();
        when(accountRepository.findById(AFFILIATE_ID)).thenReturn(Optional.of(partnerAffiliate));
        when(quotaValidator.snapshot(REFERRER_PARTNER_ID)).thenReturn(
                new PlanQuotaValidator.QuotaSnapshot("Trial", Map.of(), Map.of(PlanFeature.AFFILIATE, false)));

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.blockers()).anySatisfy(b -> assertThat(b).contains("không bật tính năng affiliate"));
    }

    @Test
    void alreadyCommissioned_explainsFirstPurchaseOnlyRule() {
        when(commissionRepository.existsByReferralIdAndSourceType(
                REFERRAL_ID, AffiliateCommissionSourceType.SAAS_INVOICE)).thenReturn(true);

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.blockers()).anySatisfy(b -> assertThat(b).contains("lần mua ĐẦU TIÊN"));
    }

    @Test
    void everythingHealthy_reportsNoBlockers() {
        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.attributed()).isTrue();
        assertThat(d.affiliateCode()).isEqualTo("KOL10PCT");
        assertThat(d.blockers()).isEmpty();
    }

    @Test
    void unpaidInvoice_verdictSaysMoneyNeverArrived() {
        InvoiceSubscription pending = paidUpgrade();
        pending.setPaymentStatus("PENDING");
        when(invoiceRepository.findByPartnerIdOrderByCreatedAtDesc(PARTNER_ID)).thenReturn(List.of(pending));

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.invoices()).singleElement().satisfies(v -> {
            assertThat(v.commissionCreated()).isFalse();
            assertThat(v.verdict()).contains("chưa thanh toán thành công");
        });
    }

    @Test
    void topUpInvoice_verdictSaysOnlyUpgradesCount() {
        InvoiceSubscription topUp = paidUpgrade();
        topUp.setPurchaseType("TOP_UP");
        when(invoiceRepository.findByPartnerIdOrderByCreatedAtDesc(PARTNER_ID)).thenReturn(List.of(topUp));

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.invoices()).singleElement().satisfies(v ->
                assertThat(v.verdict()).contains("chỉ đơn UPGRADE"));
    }

    @Test
    void commissionedInvoice_isMarkedDone() {
        when(invoiceRepository.findByPartnerIdOrderByCreatedAtDesc(PARTNER_ID)).thenReturn(List.of(paidUpgrade()));
        when(commissionRepository.findAllByAffiliateIdOrderByCreatedAtDesc(AFFILIATE_ID)).thenReturn(List.of(
                com.moovpark.moovparkbackend.models.AffiliateCommission.builder()
                        .id(1L).affiliateId(AFFILIATE_ID).referralId(REFERRAL_ID)
                        .sourceType(AffiliateCommissionSourceType.SAAS_INVOICE)
                        .sourceRefId(777L).baseAmount(2_400_000L)
                        .commissionPercent(new BigDecimal("10.00")).commissionAmount(240_000L)
                        .currency("VND").build()));

        AffiliateDiagnosis d = service.diagnose(PARTNER_ID);

        assertThat(d.invoices()).singleElement().satisfies(v -> {
            assertThat(v.commissionCreated()).isTrue();
            assertThat(v.verdict()).contains("Đã ghi hoa hồng");
        });
    }
}
