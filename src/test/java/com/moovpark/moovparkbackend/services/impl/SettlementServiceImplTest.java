package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementDirection;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.BranchSettlementPeriod;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * P3 (docs/ROLE_FUNCTION_MAP.md §10) — đối soát root ↔ chi nhánh.
 *
 * <p>Điều cần chốt bằng test, không phải bằng đọc code:
 * (1) số dư ròng = tiền root giữ hộ − hoa hồng, và chiều chuyển tiền suy từ dấu;
 * (2) hoa hồng lấy từ {@code complex_net} đã snapshot, KHÔNG nhân lại tỷ lệ hiện hành;
 * (3) chi nhánh chỉ thấy dòng của chính nó;
 * (4) xem kỳ royalty KHÔNG được tạo kỳ DRAFT của MoovPark.</p>
 */
class SettlementServiceImplTest {

    private static final int ROOT_ID = 1;
    private static final int BRANCH_A = 2;
    private static final int BRANCH_B = 3;
    private static final String PERIOD = "2026-09";

    private CallerContextService callerContextService;
    private RevenueLedgerRepository ledgerRepository;
    private PartnerRepository partnerRepository;
    private RoyaltyPeriodRepository royaltyPeriodRepository;
    private com.moovpark.moovparkbackend.repositories.BranchSettlementPeriodRepository settlementPeriodRepository;
    private RoyaltyService royaltyService;
    private PlatformFeeCalculator platformFeeCalculator;
    private SettlementServiceImpl service;

    private Partner root;
    private final User caller = new User();

    @BeforeEach
    void setUp() {
        callerContextService = mock(CallerContextService.class);
        ledgerRepository = mock(RevenueLedgerRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        royaltyPeriodRepository = mock(RoyaltyPeriodRepository.class);
        settlementPeriodRepository =
                mock(com.moovpark.moovparkbackend.repositories.BranchSettlementPeriodRepository.class);
        royaltyService = mock(RoyaltyService.class);
        platformFeeCalculator = mock(PlatformFeeCalculator.class);
        service = new SettlementServiceImpl(callerContextService, ledgerRepository,
                settlementPeriodRepository, partnerRepository,
                royaltyPeriodRepository, royaltyService, platformFeeCalculator,
                new com.moovpark.moovparkbackend.services.OperatingUnitService(partnerRepository));

        root = partner(ROOT_ID, PartnerType.COMPLEX, null, "0");
        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(root));
        when(ledgerRepository.rootOwnSalesComplex(eq(ROOT_ID), any(), any())).thenReturn(List.of());
        // Mặc định mọi kỳ còn MỞ — test nào cần kỳ đã chốt thì tự stub lại.
        when(settlementPeriodRepository.findAllByRootIdAndPeriod(anyInt(), any())).thenReturn(List.of());
        when(settlementPeriodRepository.findByBranchIdAndPeriod(anyInt(), any())).thenReturn(Optional.empty());
    }

    // ──────────────────── góc nhìn root ────────────────────

    @Test
    void rootKeepingBranchMoney_owesTheBranchTheRemainderAfterCommission() {
        rootCaller();
        // Chi nhánh bán 10.000.000, hoa hồng đã ghi sổ 700.000; toàn bộ tiền vào STK root.
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, new BigDecimal("10000000"), new BigDecimal("700000"), 12L}));
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, ROOT_ID, new BigDecimal("10000000")}));
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00"));

        var report = service.getBranchSettlement(caller, PERIOD);

        assertThat(report.scope()).isEqualTo("ROOT");
        assertThat(report.period()).isEqualTo(PERIOD);
        assertThat(report.from()).isEqualTo("2026-09-01");
        assertThat(report.to()).isEqualTo("2026-09-30");
        var row = report.branches().get(0);
        assertThat(row.commission()).isEqualByComparingTo("700000");
        assertThat(row.heldByRoot()).isEqualByComparingTo("10000000");
        assertThat(row.netTransfer()).isEqualByComparingTo("9300000");
        assertThat(row.direction()).isEqualTo(SettlementDirection.ROOT_PAYS_BRANCH);
        assertThat(row.entryCount()).isEqualTo(12L);
    }

    @Test
    void branchHoldingItsOwnMoney_owesTheRootTheCommission() {
        rootCaller();
        // Chi nhánh có STK riêng: tiền nằm ở chi nhánh, root chỉ còn quyền thu hoa hồng.
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, new BigDecimal("10000000"), new BigDecimal("700000"), 12L}));
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, BRANCH_A, new BigDecimal("10000000")}));
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00"));

        var row = service.getBranchSettlement(caller, PERIOD).branches().get(0);

        assertThat(row.heldByBranch()).isEqualByComparingTo("10000000");
        assertThat(row.heldByRoot()).isEqualByComparingTo("0");
        assertThat(row.netTransfer()).isEqualByComparingTo("-700000");
        assertThat(row.direction()).isEqualTo(SettlementDirection.BRANCH_PAYS_ROOT);
    }

    @Test
    void commissionComesFromTheLedgerSnapshot_notFromTodaysRate() {
        rootCaller();
        // Sổ ghi hoa hồng 700.000 theo tỷ lệ 7% lúc bán. Hôm nay hợp đồng đã lên 20% —
        // số phải đối soát KHÔNG được nhảy theo, chỉ tỷ lệ hiển thị đổi.
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, new BigDecimal("10000000"), new BigDecimal("700000"), 12L}));
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.of());
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "20.00"));

        var row = service.getBranchSettlement(caller, PERIOD).branches().get(0);

        assertThat(row.commission()).isEqualByComparingTo("700000");
        assertThat(row.currentRatePercent()).isEqualByComparingTo("20.00");
    }

    @Test
    void branchAppearingOnlyInOneQuery_stillGetsARow() {
        rootCaller();
        // A: bán rồi huỷ hết → còn dòng hoa hồng, không còn dòng custody.
        // B: dữ liệu trước V7 → có custody, chưa có dòng nào trong kỳ tính hoa hồng.
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, BigDecimal.ZERO, BigDecimal.ZERO, 2L}));
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_B, null, new BigDecimal("500000")}));
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00"),
                partner(BRANCH_B, PartnerType.PARTNER, ROOT_ID, "0"));

        var report = service.getBranchSettlement(caller, PERIOD);

        assertThat(report.branches()).extracting("branchId").containsExactlyInAnyOrder(BRANCH_A, BRANCH_B);
        var b = report.branches().stream().filter(r -> r.branchId().equals(BRANCH_B)).findFirst().orElseThrow();
        assertThat(b.unknownCustody()).isEqualByComparingTo("500000");
        assertThat(b.direction()).isEqualTo(SettlementDirection.SETTLED);
    }

    @Test
    void rootOwnSales_areReportedSeparately_andNeverGenerateCommission() {
        rootCaller();
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.of());
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.of());
        when(ledgerRepository.rootOwnSalesComplex(eq(ROOT_ID), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{null, new BigDecimal("4000000"), 5L},
                new Object[]{null, new BigDecimal("1000000"), 2L}));

        var report = service.getBranchSettlement(caller, PERIOD);

        assertThat(report.rootOwnGross()).isEqualByComparingTo("5000000");
        assertThat(report.totalCommission()).isEqualByComparingTo("0");
        assertThat(report.branches()).isEmpty();
    }

    // ──────────────────── góc nhìn chi nhánh ────────────────────

    @Test
    void branchSeesOnlyItsOwnRow_andNotTheRootsOwnSales() {
        Partner branch = partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00");
        when(partnerRepository.findById(BRANCH_A)).thenReturn(Optional.of(branch));
        when(callerContextService.resolve(caller)).thenReturn(context(BRANCH_A, false));
        when(ledgerRepository.settlementForBranch(eq(BRANCH_A), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{new BigDecimal("2000000"), new BigDecimal("140000"), 3L}));
        when(ledgerRepository.custodyZone(eq(BRANCH_A), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{ROOT_ID, new BigDecimal("2000000")}));

        var report = service.getBranchSettlement(caller, PERIOD);

        assertThat(report.scope()).isEqualTo("BRANCH");
        assertThat(report.rootOwnGross()).isNull();
        assertThat(report.branches()).hasSize(1);
        assertThat(report.branches().get(0).netTransfer()).isEqualByComparingTo("1860000");
        // Chi nhánh không được query theo cây root.
        verify(ledgerRepository, never()).settlementByBranchComplex(anyInt(), any(), any());
    }

    @Test
    void branchWithNoLedgerRowsInThePeriod_getsZeros() {
        Partner branch = partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00");
        when(partnerRepository.findById(BRANCH_A)).thenReturn(Optional.of(branch));
        when(callerContextService.resolve(caller)).thenReturn(context(BRANCH_A, false));
        when(ledgerRepository.settlementForBranch(eq(BRANCH_A), any(), any())).thenReturn(List.of());
        when(ledgerRepository.custodyZone(eq(BRANCH_A), any(), any(), any(), any())).thenReturn(List.of());

        var row = service.getBranchSettlement(caller, PERIOD).branches().get(0);

        assertThat(row.sellerGross()).isEqualByComparingTo("0");
        assertThat(row.commission()).isEqualByComparingTo("0");
        assertThat(row.direction()).isEqualTo(SettlementDirection.SETTLED);
    }

    @Test
    void malformedPeriod_isRejected() {
        rootCaller();
        assertThatThrownBy(() -> service.getBranchSettlement(caller, "09/2026"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("YYYY-MM");
    }

    // ──────────────────── royalty (chỉ xem) ────────────────────

    @Test
    void closedRoyaltyPeriod_isShownAsMoovParkClosedIt() {
        rootCaller();
        when(royaltyPeriodRepository.findByPartnerIdAndPeriod(ROOT_ID, PERIOD)).thenReturn(Optional.of(
                RoyaltyPeriod.builder().partnerId(ROOT_ID).period(PERIOD).grossSnapshot(10_000_000L)
                        .adjustmentTotal(0L).feeRateSnapshot(new BigDecimal("5.00")).feeAmount(500_000L)
                        .currency("VND").status(RoyaltyPeriodStatus.CLOSED)
                        .closedAt(LocalDateTime.of(2026, 10, 1, 8, 0)).build()));
        when(royaltyPeriodRepository.findAllByPartnerIdOrderByPeriodDesc(ROOT_ID)).thenReturn(List.of());

        var report = service.getRoyaltySettlement(caller, PERIOD);

        assertThat(report.applicable()).isTrue();
        assertThat(report.current().status()).isEqualTo("CLOSED");
        assertThat(report.current().feeAmount()).isEqualByComparingTo("500000");
        verify(platformFeeCalculator, never()).computeForPartner(anyInt(), any(), any());
    }

    @Test
    void periodMoovParkHasNotOpenedYet_isEstimated_withoutCreatingADraft() {
        rootCaller();
        when(royaltyPeriodRepository.findByPartnerIdAndPeriod(ROOT_ID, PERIOD)).thenReturn(Optional.empty());
        when(royaltyPeriodRepository.findAllByPartnerIdOrderByPeriodDesc(ROOT_ID)).thenReturn(List.of());
        when(platformFeeCalculator.computeForPartner(eq(ROOT_ID), any(), any())).thenReturn(List.of(
                accrual(new BigDecimal("6000000")), accrual(new BigDecimal("4000000"))));
        when(royaltyService.resolveFeeRate(eq(ROOT_ID), any())).thenReturn(new BigDecimal("5.00"));

        var report = service.getRoyaltySettlement(caller, PERIOD);

        assertThat(report.current().status()).isEqualTo("ESTIMATED");
        assertThat(report.current().grossSnapshot()).isEqualByComparingTo("10000000");
        assertThat(report.current().feeAmount()).isEqualByComparingTo("500000");
        // Tenant mở trang xem không được tạo kỳ đối soát của MoovPark.
        verify(royaltyPeriodRepository, never()).save(any());
    }

    @Test
    void plainCenter_paysNoPlatformFee_soTheTabHasNothingToShow() {
        root = partner(ROOT_ID, PartnerType.CENTER, null, "0");
        root.setPlanName("Professional");
        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(root));
        rootCaller();

        var report = service.getRoyaltySettlement(caller, PERIOD);

        assertThat(report.applicable()).isFalse();
        assertThat(report.current()).isNull();
        verify(platformFeeCalculator, never()).computeForPartner(anyInt(), any(), any());
    }

    @Test
    void hyperLicenseCenter_doesPayPlatformFee() {
        root = partner(ROOT_ID, PartnerType.CENTER, null, "0");
        root.setPlanName(PlanType.HYPER_LICENSE.getDisplayName());
        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(root));
        rootCaller();
        when(royaltyPeriodRepository.findByPartnerIdAndPeriod(ROOT_ID, PERIOD)).thenReturn(Optional.empty());
        when(royaltyPeriodRepository.findAllByPartnerIdOrderByPeriodDesc(ROOT_ID)).thenReturn(List.of());
        when(platformFeeCalculator.computeForPartner(eq(ROOT_ID), any(), any())).thenReturn(List.of());
        when(royaltyService.resolveFeeRate(eq(ROOT_ID), any())).thenReturn(new BigDecimal("5.00"));

        assertThat(service.getRoyaltySettlement(caller, PERIOD).applicable()).isTrue();
    }

    @Test
    void branchHasNoRoyaltyPeriodOfItsOwn() {
        when(callerContextService.resolve(caller)).thenReturn(context(BRANCH_A, false));

        var report = service.getRoyaltySettlement(caller, PERIOD);

        assertThat(report.applicable()).isFalse();
        assertThat(report.history()).isEmpty();
    }

    // ──────────────────── vòng đời kỳ: chốt / đã chuyển tiền ────────────────────

    @Test
    void closingAPeriod_freezesTheNumbersThatWereOnScreen() {
        rootCaller();
        when(ledgerRepository.settlementForBranch(eq(BRANCH_A), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{new BigDecimal("10000000"), new BigDecimal("700000"), 12L}));
        when(ledgerRepository.custodyZone(eq(BRANCH_A), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{ROOT_ID, new BigDecimal("10000000")}));
        Partner branch = partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00");
        when(partnerRepository.findById(BRANCH_A)).thenReturn(Optional.of(branch));
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.of());
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.of());

        service.closePeriod(caller, BRANCH_A, PERIOD);

        var saved = org.mockito.ArgumentCaptor.forClass(BranchSettlementPeriod.class);
        verify(settlementPeriodRepository).save(saved.capture());
        var row = saved.getValue();
        assertThat(row.getSellerGross()).isEqualByComparingTo("10000000");
        assertThat(row.getCommission()).isEqualByComparingTo("700000");
        assertThat(row.getHeldByRoot()).isEqualByComparingTo("10000000");
        assertThat(row.getNetTransfer()).isEqualByComparingTo("9300000");
        assertThat(row.getDirection()).isEqualTo(SettlementDirection.ROOT_PAYS_BRANCH);
        assertThat(row.getStatus()).isEqualTo(BranchSettlementPeriod.Status.CLOSED);
    }

    @Test
    void closedPeriodPreservesCashBucketsWhenCreditMakesGrossHigherThanCash() {
        rootCaller();
        var branch = partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00");
        when(partnerRepository.findById(BRANCH_A)).thenReturn(Optional.of(branch));
        when(ledgerRepository.settlementForBranch(eq(BRANCH_A), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{new BigDecimal("100"), new BigDecimal("7"), 2L}));
        when(ledgerRepository.custodyZone(eq(BRANCH_A), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{ROOT_ID, new BigDecimal("40"), 0L},
                new Object[]{BRANCH_A, new BigDecimal("20"), 0L},
                new Object[]{null, new BigDecimal("10"), 0L}));
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.of());
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.of());

        service.closePeriod(caller, BRANCH_A, PERIOD);

        var saved = org.mockito.ArgumentCaptor.forClass(BranchSettlementPeriod.class);
        verify(settlementPeriodRepository).save(saved.capture());
        var snapshot = saved.getValue();
        assertThat(snapshot.getCollectedCash()).isEqualByComparingTo("70");
        assertThat(snapshot.getHeldByBranchCash()).isEqualByComparingTo("20");
        assertThat(snapshot.getHeldByRoot()).isEqualByComparingTo("40");
        assertThat(snapshot.getUnknownCustodyCash()).isEqualByComparingTo("10");

        when(settlementPeriodRepository.findAllByRootIdAndPeriod(ROOT_ID, PERIOD)).thenReturn(List.of(snapshot));
        branches(branch);
        var frozen = service.getBranchSettlement(caller, PERIOD).branches().get(0);
        assertThat(frozen.sellerGross()).isEqualByComparingTo("100");
        assertThat(frozen.collected()).isEqualByComparingTo("70");
        assertThat(frozen.heldByBranch()).isEqualByComparingTo("20");
        assertThat(frozen.unknownCustody()).isEqualByComparingTo("10");
    }

    @Test
    void closedPeriod_showsTheSnapshot_notTodaysRecomputation() {
        rootCaller();
        // Sổ đã đổi sau khi chốt (thêm giao dịch mới). Bảng vẫn phải hiện số ĐÃ CHỐT, nếu
        // không thì hai bên chuyển tiền theo một con số mà bảng không còn hiện.
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, new BigDecimal("99000000"), new BigDecimal("6930000"), 99L}));
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.of());
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00"));
        when(settlementPeriodRepository.findAllByRootIdAndPeriod(ROOT_ID, PERIOD)).thenReturn(List.of(
                closedPeriod(BRANCH_A, "10000000", "700000", "10000000", "9300000")));

        var row = service.getBranchSettlement(caller, PERIOD).branches().get(0);

        assertThat(row.status()).isEqualTo(SettlementStatus.CLOSED);
        assertThat(row.sellerGross()).isEqualByComparingTo("10000000");
        assertThat(row.netTransfer()).isEqualByComparingTo("9300000");
    }

    @Test
    void closedBranchDoesNotRequireCurrentCashEvidenceButOpenBranchDoes() {
        rootCaller();
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00"),
                partner(BRANCH_B, PartnerType.PARTNER, ROOT_ID, "7.00"));
        when(settlementPeriodRepository.findAllByRootIdAndPeriod(ROOT_ID, PERIOD)).thenReturn(List.of(
                closedPeriod(BRANCH_A, "100", "7", "100", "93")));
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, ROOT_ID, BigDecimal.ZERO, 1L},
                new Object[]{BRANCH_B, ROOT_ID, BigDecimal.TEN, 0L}));

        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.branches()).hasSize(2);
        assertThat(report.branches().stream().filter(row -> row.branchId().equals(BRANCH_A)).findFirst().orElseThrow()
                .sellerGross()).isEqualByComparingTo("100");

        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH_A, ROOT_ID, BigDecimal.ZERO, 1L},
                new Object[]{BRANCH_B, ROOT_ID, BigDecimal.TEN, 1L}));
        assertThatThrownBy(() -> service.getBranchSettlement(caller, PERIOD))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cash-movement evidence");
    }

    @Test
    void closingTwice_isRefused() {
        rootCaller();
        when(partnerRepository.findById(BRANCH_A))
                .thenReturn(Optional.of(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00")));
        when(settlementPeriodRepository.findByBranchIdAndPeriod(BRANCH_A, PERIOD)).thenReturn(
                Optional.of(closedPeriod(BRANCH_A, "1", "0", "1", "1")));

        assertThatThrownBy(() -> service.closePeriod(caller, BRANCH_A, PERIOD))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already");
        verify(settlementPeriodRepository, never()).save(any());
    }

    @Test
    void closingAFuturePeriod_isRefused() {
        rootCaller();

        assertThatThrownBy(() -> service.closePeriod(caller,
                BRANCH_A, YearMonth.now().plusMonths(1).toString()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("future");
    }

    @Test
    void closingABranchOfAnotherChain_isRefused() {
        rootCaller();
        // Chi nhánh có parent khác → không thuộc chuỗi của người gọi.
        when(partnerRepository.findById(BRANCH_B))
                .thenReturn(Optional.of(partner(BRANCH_B, PartnerType.PARTNER, 999, "7.00")));

        assertThatThrownBy(() -> service.closePeriod(caller, BRANCH_B, PERIOD))
                .isInstanceOf(ForbiddenException.class);
        verify(settlementPeriodRepository, never()).save(any());
    }

    @Test
    void branchCannotClosePeriods_itOnlyReads() {
        when(callerContextService.resolve(caller)).thenReturn(context(BRANCH_A, false));

        assertThatThrownBy(() -> service.closePeriod(caller, BRANCH_A, PERIOD))
                .isInstanceOf(ForbiddenException.class);
        verify(settlementPeriodRepository, never()).save(any());
    }

    @Test
    void markingTransferred_movesClosedToSettled_andKeepsTheProof() {
        rootCaller();
        var row = closedPeriod(BRANCH_A, "10000000", "700000", "10000000", "9300000");
        row.setId(55L);
        when(settlementPeriodRepository.findById(55L)).thenReturn(Optional.of(row));
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.of());
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.of());
        when(settlementPeriodRepository.findAllByRootIdAndPeriod(ROOT_ID, PERIOD)).thenReturn(List.of(row));
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00"));

        var report = service.markSettled(caller, 55L, "  https://drive/proof.png  ");

        assertThat(row.getStatus()).isEqualTo(BranchSettlementPeriod.Status.SETTLED);
        assertThat(row.getSettledAt()).isNotNull();
        assertThat(row.getProofUrl()).isEqualTo("https://drive/proof.png");
        assertThat(report.branches().get(0).status()).isEqualTo(SettlementStatus.SETTLED);
    }

    @Test
    void markingTransferred_onAnAlreadySettledPeriod_isRefused() {
        rootCaller();
        var row = closedPeriod(BRANCH_A, "1", "0", "1", "1");
        row.setId(56L);
        row.setStatus(BranchSettlementPeriod.Status.SETTLED);
        when(settlementPeriodRepository.findById(56L)).thenReturn(Optional.of(row));

        assertThatThrownBy(() -> service.markSettled(caller, 56L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CLOSED");
    }

    @Test
    void markingTransferred_onAnotherChainsPeriod_isRefused() {
        rootCaller();
        var row = closedPeriod(BRANCH_A, "1", "0", "1", "1");
        row.setId(57L);
        row.setRootId(999);
        when(settlementPeriodRepository.findById(57L)).thenReturn(Optional.of(row));

        assertThatThrownBy(() -> service.markSettled(caller, 57L, null))
                .isInstanceOf(ForbiddenException.class);
    }

    private static BranchSettlementPeriod closedPeriod(int branchId, String gross, String commission,
                                                       String heldByRoot, String net) {
        return BranchSettlementPeriod.builder()
                .rootId(ROOT_ID)
                .branchId(branchId)
                .period(PERIOD)
                .sellerGross(new BigDecimal(gross))
                .commission(new BigDecimal(commission))
                .heldByRoot(new BigDecimal(heldByRoot))
                .netTransfer(new BigDecimal(net))
                .direction(SettlementDirection.ROOT_PAYS_BRANCH)
                .currency("VND")
                .status(BranchSettlementPeriod.Status.CLOSED)
                .closedAt(LocalDateTime.of(2026, 10, 1, 9, 0))
                .build();
    }

    // ──────────────────── helpers ────────────────────

    private void rootCaller() {
        when(callerContextService.resolve(caller)).thenReturn(context(ROOT_ID, true));
    }

    private void branches(Partner... list) {
        when(partnerRepository.findAllById(any())).thenReturn(List.of(list));
    }

    private static CallerContext context(Integer nodeId, boolean isRoot) {
        return new CallerContext(
                isRoot ? CallerContext.Persona.ROOT_OWNER : CallerContext.Persona.BRANCH_OWNER,
                nodeId, isRoot ? nodeId : ROOT_ID, isRoot, null, (StaffRole) null, true,
                "node", "root", List.of(), null, null, List.of());
    }

    /**
     * Node con mặc định là KHU CHO THUÊ (THIRD_PARTY): từ P4.3 chỉ đơn vị vận hành có đối soát, mà
     * root trong fixture là COMPLEX — khu tự vận hành của nó không có kỳ nào (xem ca P4.3 bên dưới).
     */
    private static Partner partner(int id, PartnerType type, Integer parentId, String commissionPercent) {
        Partner p = Partner.builder().type(type).parentId(parentId)
                .operatedBy(parentId != null ? OperatedBy.THIRD_PARTY : OperatedBy.ROOT)
                .commissionPercent(new BigDecimal(commissionPercent)).country("VN").name("Node " + id).build();
        p.setId(id);
        return p;
    }

    private static Partner selfOperatedZone(int id) {
        Partner p = partner(id, PartnerType.PARTNER, ROOT_ID, "0");
        p.setOperatedBy(OperatedBy.ROOT);
        return p;
    }

    // ──────────────────── P4.3: khu tự vận hành không có đối soát ────────────────────

    @Test
    void selfOperatedZone_isLeftOutOfTheRootReport_itsMoneyIsTheComplexs() {
        rootCaller();
        when(ledgerRepository.settlementByBranchComplex(eq(ROOT_ID), any(), any())).thenReturn(List.of(
                new Object[]{BRANCH_A, new BigDecimal("10000000"), new BigDecimal("700000"), 12L},
                new Object[]{BRANCH_B, new BigDecimal("5000000"), BigDecimal.ZERO, 4L}));
        when(ledgerRepository.custodyByBranchComplex(eq(ROOT_ID), any(), any(), any(), any())).thenReturn(List.of(
                new Object[]{BRANCH_A, ROOT_ID, new BigDecimal("10000000")},
                new Object[]{BRANCH_B, ROOT_ID, new BigDecimal("5000000")}));
        branches(partner(BRANCH_A, PartnerType.PARTNER, ROOT_ID, "7.00"), selfOperatedZone(BRANCH_B));

        var report = service.getBranchSettlement(caller, PERIOD);

        assertThat(report.branches()).extracting(r -> r.branchId()).containsExactly(BRANCH_A);
        assertThat(report.totalHeldByRoot()).isEqualByComparingTo("10000000");
    }

    @Test
    void selfOperatedZone_cannotBeClosed() {
        rootCaller();
        when(partnerRepository.findById(BRANCH_B)).thenReturn(Optional.of(selfOperatedZone(BRANCH_B)));

        assertThatThrownBy(() -> service.closePeriod(caller, BRANCH_B, PERIOD))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("self-operated");
        verify(settlementPeriodRepository, never()).save(any());
    }

    @Test
    void selfOperatedZone_hasNoSettlementScreen() {
        when(callerContextService.resolve(caller)).thenReturn(context(BRANCH_B, false));
        when(partnerRepository.findById(BRANCH_B)).thenReturn(Optional.of(selfOperatedZone(BRANCH_B)));

        assertThatThrownBy(() -> service.getBranchSettlement(caller, PERIOD))
                .isInstanceOf(ForbiddenException.class);
    }

    private static PlatformFeeCalculator.FeeAccrual accrual(BigDecimal base) {
        return new PlatformFeeCalculator.FeeAccrual(
                java.time.LocalDate.of(2026, 9, 15), "VND", ROOT_ID, "Node", "COMPLEX",
                base, new BigDecimal("0.05"), base.multiply(new BigDecimal("0.05")), false);
    }
}
