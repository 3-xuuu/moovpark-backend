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

    private static final LocalDate FROM = LocalDate.of(2026, 7, 1);
    private static final LocalDate TO = LocalDate.of(2026, 7, 31);

    @BeforeEach
    void setUp() {
        feeCalculator = mock(PlatformFeeCalculator.class);
        subscriptionRepository = mock(InvoiceSubscriptionRepository.class);
        commissionRepository = mock(AffiliateCommissionRepository.class);
        service = new AdminRevenueService(feeCalculator, subscriptionRepository, commissionRepository);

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

    private InvoiceSubscription subscription(String currency, long amount, String purchaseType) {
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
}
