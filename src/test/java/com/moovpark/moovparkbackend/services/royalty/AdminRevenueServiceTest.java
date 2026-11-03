package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.dto.response.AdminRevenueResponses.AdminRevenueReport;
import com.moovpark.moovparkbackend.dto.response.AdminRevenueResponses.CommissionRow;
import com.moovpark.moovparkbackend.dto.response.AdminRevenueResponses.ComplexFeeRow;
import com.moovpark.moovparkbackend.dto.response.AdminRevenueResponses.NetByCurrency;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator.FeeAccrual;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Bảo vệ phép cộng 3 dòng tiền của báo cáo doanh thu nền tảng.
 *
 * <p>Rủi ro lớn nhất KHÔNG phải công thức mà là ĐƠN VỊ TIỀN: phí nền tảng lưu
 * đơn vị chính (S$0.15), còn subscription + hoa hồng lưu đơn vị nhỏ nhất
 * (S$120 = 12000 cents). Cộng thẳng sẽ sai 100 lần cho SGD mà nhìn bảng vẫn
 * "có vẻ hợp lý". Các test SGD dưới đây khoá chặt việc quy đổi.</p>
 */
class AdminRevenueServiceTest {

    private PlatformFeeCalculator feeCalculator;
    private InvoiceSubscriptionRepository subscriptionRepository;
    private AffiliateCommissionRepository commissionRepository;
    private AdminRevenueService service;
    private com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository royaltyRepository;

    private static final LocalDate FROM = LocalDate.of(2026, 7, 1);
    private static final LocalDate TO = LocalDate.of(2026, 7, 31);

    @BeforeEach
    void setUp() {
        feeCalculator = mock(PlatformFeeCalculator.class);
        subscriptionRepository = mock(InvoiceSubscriptionRepository.class);
        commissionRepository = mock(AffiliateCommissionRepository.class);
        partnerRepository = mock(com.moovpark.moovparkbackend.repositories.PartnerRepository.class);
        royaltyRepository = mock(com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository.class);
        service = new AdminRevenueService(feeCalculator, subscriptionRepository, commissionRepository,
                partnerRepository, royaltyRepository);

        when(feeCalculator.computeAll(any(), any())).thenReturn(List.of());
        when(subscriptionRepository.findPaidBetween(any(), any())).thenReturn(List.of());
        when(commissionRepository.findAllByCreatedAtBetween(any(), any())).thenReturn(List.of());
    }

    // ─────────────────── Đơn vị tiền ───────────────────

    @Test
    void sgdSubscription_isConvertedFromCentsToDollars() {
        when(subscriptionRepository.findPaidBetween(any(), any()))
                .thenReturn(List.of(subscription("SGD", 12000, "UPGRADE"))); // S$120.00

        AdminRevenueReport report = service.build(FROM, TO);

        assertThat(report.subscriptions()).hasSize(1);
        assertThat(report.subscriptions().get(0).totalAmount())
                .isEqualByComparingTo(new BigDecimal("120.00"));
    }

    @Test
    void vndSubscription_isNotDivided() {
        when(subscriptionRepository.findPaidBetween(any(), any()))
                .thenReturn(List.of(subscription("VND", 2_400_000, "UPGRADE")));

        AdminRevenueReport report = service.build(FROM, TO);

        assertThat(report.subscriptions().get(0).totalAmount())
                .isEqualByComparingTo(new BigDecimal("2400000"));
    }

    @Test
    void sgdCommission_isConvertedFromCentsToDollars() {
        when(commissionRepository.findAllByCreatedAtBetween(any(), any()))
                .thenReturn(List.of(commission("SGD", 2400, AffiliateCommissionStatus.APPROVED))); // S$24.00

        AdminRevenueReport report = service.build(FROM, TO);

        CommissionRow row = report.commissions().get(0);
        assertThat(row.approvedAmount()).isEqualByComparingTo(new BigDecimal("24.00"));
    }

    /**
     * Test quan trọng nhất: phí nền tảng (đã là S$) cộng với subscription (cents)
     * trong CÙNG một currency. Nếu quên quy đổi, gross sẽ ra 12_000.15 thay vì 120.15.
     */
    @Test
    void sgdNet_mixesMajorUnitFeeWithMinorUnitSubscription_correctly() {
        when(feeCalculator.computeAll(any(), any()))
                .thenReturn(List.of(accrual("SGD", 1, "Complex A", new BigDecimal("3.00"), new BigDecimal("0.05"))));
        when(subscriptionRepository.findPaidBetween(any(), any()))
                .thenReturn(List.of(subscription("SGD", 12000, "UPGRADE"))); // S$120.00
        when(commissionRepository.findAllByCreatedAtBetween(any(), any()))
                .thenReturn(List.of(commission("SGD", 2400, AffiliateCommissionStatus.APPROVED))); // S$24.00

        AdminRevenueReport report = service.build(FROM, TO);

        NetByCurrency net = report.net().get(0);
        assertThat(net.platformFeeTotal()).isEqualByComparingTo(new BigDecimal("0.15")); // 3.00 × 5%
        assertThat(net.subscriptionTotal()).isEqualByComparingTo(new BigDecimal("120.00"));
        assertThat(net.grossIncome()).isEqualByComparingTo(new BigDecimal("120.15"));
        assertThat(net.commissionPayable()).isEqualByComparingTo(new BigDecimal("24.00"));
        assertThat(net.netIncome()).isEqualByComparingTo(new BigDecimal("96.15"));
    }

    @Test
    void reviewRequiredAccrualWithUnknownCurrencyStillRendersTheReport() {
        when(feeCalculator.computeAll(any(), any())).thenReturn(List.of(
                new FeeAccrual(LocalDate.of(2026, 7, 15), null, 1, "Complex A", "COMPLEX",
                        new BigDecimal("3.00"), new BigDecimal("0.05"), new BigDecimal("0.15"), false, false, true)));

        AdminRevenueReport report = service.build(FROM, TO);

        assertThat(report.complexes()).singleElement().satisfies(row -> {
            assertThat(row.reviewRequired()).isTrue();
            assertThat(row.currency()).isNull();
        });
        // A null currency must not be put into a TreeMap or a currency total.
        assertThat(report.daily()).isEmpty();
        assertThat(report.net()).isEmpty();
    }

    // ─────────────────── Quy tắc nghiệp vụ ───────────────────

    @Test
    void holdCommission_isNotSubtractedFromNet() {
        when(subscriptionRepository.findPaidBetween(any(), any()))
                .thenReturn(List.of(subscription("VND", 1_000_000, "UPGRADE")));
        when(commissionRepository.findAllByCreatedAtBetween(any(), any()))
                .thenReturn(List.of(commission("VND", 200_000, AffiliateCommissionStatus.HOLD)));

        AdminRevenueReport report = service.build(FROM, TO);

        NetByCurrency net = report.net().get(0);
        // HOLD chỉ là nghĩa vụ tiềm tàng (có thể bị REJECT) → không trừ vào net.
        assertThat(net.commissionPayable()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(net.netIncome()).isEqualByComparingTo(new BigDecimal("1000000"));
        // Nhưng vẫn phải hiện ra để admin thấy rủi ro đang treo.
        assertThat(report.commissions().get(0).holdAmount()).isEqualByComparingTo(new BigDecimal("200000"));
    }

    @Test
    void rejectedCommission_isNotSubtractedFromNet() {
        when(subscriptionRepository.findPaidBetween(any(), any()))
                .thenReturn(List.of(subscription("VND", 1_000_000, "UPGRADE")));
        when(commissionRepository.findAllByCreatedAtBetween(any(), any()))
                .thenReturn(List.of(commission("VND", 500_000, AffiliateCommissionStatus.REJECTED)));

        assertThat(service.build(FROM, TO).net().get(0).netIncome())
                .isEqualByComparingTo(new BigDecimal("1000000"));
    }

    @Test
    void complexRow_exposesFeePercentAsPercentNotFraction() {
        when(feeCalculator.computeAll(any(), any()))
                .thenReturn(List.of(accrual("VND", 7, "Complex B",
                        new BigDecimal("1000000"), new BigDecimal("0.05"))));

        ComplexFeeRow row = service.build(FROM, TO).complexes().get(0);

        // FE hiển thị thẳng "5.00%" — không được trả 0.05 rồi bắt FE tự nhân.
        assertThat(row.feePercent()).isEqualByComparingTo(new BigDecimal("5.00"));
        assertThat(row.baseAmount()).isEqualByComparingTo(new BigDecimal("1000000"));
        assertThat(row.feeAmount()).isEqualByComparingTo(new BigDecimal("50000"));
    }

    @Test
    void multipleAccrualsOfSameComplex_areAggregatedIntoOneRow() {
        when(feeCalculator.computeAll(any(), any())).thenReturn(List.of(
                accrual("VND", 7, "Complex B", new BigDecimal("1000000"), new BigDecimal("0.05")),
                accrual("VND", 7, "Complex B", new BigDecimal("500000"), new BigDecimal("0.05"))));

        List<ComplexFeeRow> rows = service.build(FROM, TO).complexes();

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).transactionCount()).isEqualTo(2);
        assertThat(rows.get(0).feeAmount()).isEqualByComparingTo(new BigDecimal("75000"));
    }

    @Test
    void currencyAppearingOnlyInSubscription_stillShowsInNet() {
        when(feeCalculator.computeAll(any(), any()))
                .thenReturn(List.of(accrual("VND", 7, "Complex B",
                        new BigDecimal("1000000"), new BigDecimal("0.05"))));
        when(subscriptionRepository.findPaidBetween(any(), any()))
                .thenReturn(List.of(subscription("SGD", 12000, "UPGRADE")));

        List<NetByCurrency> net = service.build(FROM, TO).net();

        // SGD không có complex nào chịu phí nhưng vẫn phải có dòng net riêng.
        assertThat(net).extracting(NetByCurrency::currency).containsExactlyInAnyOrder("VND", "SGD");
    }

    @Test
    void vndAndSgd_areNeverSummedTogether() {
        when(subscriptionRepository.findPaidBetween(any(), any())).thenReturn(List.of(
                subscription("VND", 2_400_000, "UPGRADE"),
                subscription("SGD", 12000, "UPGRADE")));

        List<NetByCurrency> net = service.build(FROM, TO).net();

        assertThat(net).hasSize(2);
        assertThat(net.stream().filter(n -> n.currency().equals("VND")).findFirst().orElseThrow()
                .subscriptionTotal()).isEqualByComparingTo(new BigDecimal("2400000"));
        assertThat(net.stream().filter(n -> n.currency().equals("SGD")).findFirst().orElseThrow()
                .subscriptionTotal()).isEqualByComparingTo(new BigDecimal("120.00"));
    }

    // ─────────────────── Helpers ───────────────────

    private FeeAccrual accrual(String currency, Integer complexId, String name,
                               BigDecimal base, BigDecimal rate) {
        return new FeeAccrual(LocalDate.of(2026, 7, 15), currency, complexId, name, "COMPLEX",
                base, rate, base.multiply(rate), false);
    }

    private static InvoiceSubscription subscription(String currency, long amount, String purchaseType) {
        InvoiceSubscription i = new InvoiceSubscription();
        i.setCurrency(currency);
        i.setTotalAmount(BigDecimal.valueOf(amount));
        i.setPurchaseType(purchaseType);
        i.setPaymentStatus("PAID");
        i.setPaymentDate(LocalDateTime.of(2026, 7, 15, 10, 0));
        return i;
    }

    private AffiliateCommission commission(String currency, long amount, AffiliateCommissionStatus status) {
        return AffiliateCommission.builder()
                .currency(currency)
                .commissionAmount(amount)
                .status(status)
                .createdAt(LocalDateTime.of(2026, 7, 15, 10, 0))
                .build();
    }

    // ─────────────────── Phạm vi nước (kế toán theo vùng) ───────────────────

    private static com.moovpark.moovparkbackend.models.Partner partner(int id, String country) {
        com.moovpark.moovparkbackend.models.Partner p = new com.moovpark.moovparkbackend.models.Partner();
        p.setId(id);
        p.setCountry(country);
        return p;
    }

    private static InvoiceSubscription invoiceOf(int id, int partnerId, String currency, long amount) {
        InvoiceSubscription i = subscription(currency, amount, "UPGRADE");
        i.setId(id);
        i.setPartnerId(partnerId);
        return i;
    }

    private static AffiliateCommission commissionFrom(com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType type,
                                                      Long ref, long amount) {
        return AffiliateCommission.builder().sourceType(type).sourceRefId(ref).currency("VND").commissionAmount(amount)
                .status(AffiliateCommissionStatus.APPROVED).createdAt(LocalDateTime.of(2026, 7, 15, 10, 0)).build();
    }

    @Test
    void scopedAccountant_seesOnlySubscriptionsAndFeesOfHerCountries() {
        when(feeCalculator.computeAll(any(), any())).thenReturn(List.of(
                accrual("VND", 10, "VN complex", new BigDecimal("1000000"), new BigDecimal("0.05")),
                accrual("SGD", 20, "SG complex", new BigDecimal("1000"), new BigDecimal("0.05"))));
        when(subscriptionRepository.findPaidBetween(any(), any())).thenReturn(List.of(
                invoiceOf(1, 10, "VND", 2_400_000), invoiceOf(2, 20, "SGD", 12000)));
        when(partnerRepository.findAllById(any())).thenReturn(List.of(partner(10, "vn"), partner(20, "SG")));

        AdminRevenueReport vn = service.build(FROM, TO, new com.moovpark.moovparkbackend.services.finance.AccountingScope(true, java.util.Set.of("VN")));

        assertThat(vn.complexes()).extracting(ComplexFeeRow::partnerId).containsExactly(10);
        assertThat(vn.subscriptions()).extracting(com.moovpark.moovparkbackend.dto.response.AdminRevenueResponses.SubscriptionRow::currency).containsExactly("VND");
        assertThat(vn.net()).extracting(NetByCurrency::currency).containsExactly("VND");

        AdminRevenueReport all = service.build(FROM, TO);
        assertThat(all.subscriptions()).hasSize(2);
    }

    @Test
    void scopedAccountant_commissionsFollowTheTenantOfTheirSource() {
        when(commissionRepository.findAllByCreatedAtBetween(any(), any())).thenReturn(List.of(
                commissionFrom(com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType.SAAS_INVOICE, 1L, 100_000),
                commissionFrom(com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType.SAAS_INVOICE, 2L, 200_000),
                commissionFrom(com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType.FRANCHISE_ROYALTY, 5L, 50_000),
                commissionFrom(com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType.MANUAL_ADJUSTMENT, null, 7_000)));
        when(subscriptionRepository.findAllById(any())).thenReturn(List.of(invoiceOf(1, 10, "VND", 1), invoiceOf(2, 20, "VND", 1)));
        com.moovpark.moovparkbackend.models.RoyaltyPeriod period = new com.moovpark.moovparkbackend.models.RoyaltyPeriod();
        period.setId(5L);
        period.setPartnerId(10);
        when(royaltyRepository.findAllById(any())).thenReturn(List.of(period));
        when(partnerRepository.findAllById(any())).thenReturn(List.of(partner(10, "VN"), partner(20, "SG")));

        AdminRevenueReport vn = service.build(FROM, TO, new com.moovpark.moovparkbackend.services.finance.AccountingScope(true, java.util.Set.of("VN")));

        // 100.000 (hoá đơn VN) + 50.000 (kỳ royalty của tenant VN); hoá đơn SG và khoản chỉnh tay không nguồn bị loại.
        assertThat(vn.commissions()).hasSize(1);
        assertThat(vn.commissions().get(0).approvedAmount()).isEqualByComparingTo(new BigDecimal("150000"));
        assertThat(vn.commissions().get(0).commissionCount()).isEqualTo(2);

        AdminRevenueReport admin = service.build(FROM, TO);
        assertThat(admin.commissions().get(0).commissionCount()).isEqualTo(4);
    }

    @Test
    void scopedAccountantWithoutCountries_seesNothing() {
        when(subscriptionRepository.findPaidBetween(any(), any())).thenReturn(List.of(invoiceOf(1, 10, "VND", 2_400_000)));
        when(partnerRepository.findAllById(any())).thenReturn(List.of(partner(10, "VN")));

        AdminRevenueReport none = service.build(FROM, TO, new com.moovpark.moovparkbackend.services.finance.AccountingScope(true, java.util.Set.of()));

        assertThat(none.subscriptions()).isEmpty();
        assertThat(none.net()).isEmpty();
    }
}
