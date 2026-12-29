package com.moovpark.moovparkbackend.services.executive.impl;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.KpiTargetRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.models.KpiTarget;
import com.moovpark.moovparkbackend.models.enums.KpiMetric;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.executive.ExecutiveMatrixAssembler;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import com.moovpark.moovparkbackend.services.executive.metrics.BranchMetricProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Khoá bất biến bảo mật duy nhất của module: scope Branch Matrix LUÔN bằng
 * {@code CallerContext.visiblePartnerIds()}, không phụ thuộc bất kỳ tham số nào
 * từ client (endpoint không có param branchId — xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §3.6). BRANCH_OWNER PHẢI luôn nhận đúng 1
 * dòng, dù provider trả về dữ liệu của cả cây (mirror ROLE-AUDIT H11-R3).
 */
class ExecutiveDashboardServiceImplTest {

    private CallerContextService callerContextService;
    private PartnerRepository partnerRepository;
    private KpiTargetRepository kpiTargetRepository;
    private RevenueLedgerRepository revenueLedgerRepository;
    private RegistrationRequestRepository registrationRequestRepository;
    private ExecutiveDashboardServiceImpl service;

    private static final User CALLER = mock(User.class);

    @BeforeEach
    void setUp() {
        callerContextService = mock(CallerContextService.class);
        partnerRepository = mock(PartnerRepository.class);
        kpiTargetRepository = mock(KpiTargetRepository.class);
        revenueLedgerRepository = mock(RevenueLedgerRepository.class);
        registrationRequestRepository = mock(RegistrationRequestRepository.class);

        FakeRevenueProvider fakeProvider = new FakeRevenueProvider();
        service = new ExecutiveDashboardServiceImpl(
                callerContextService,
                partnerRepository,
                new ExecutiveMatrixAssembler(),
                List.of(fakeProvider),
                new ExecutiveMetricRunner(),
                kpiTargetRepository,
                revenueLedgerRepository,
                mock(ReviewRepository.class),
                registrationRequestRepository,
                mock(PayrollItemRepository.class));
    }

    private static CallerContext rootOwnerCtx(Integer rootId, List<Integer> children) {
        return new CallerContext(CallerContext.Persona.ROOT_OWNER, rootId, rootId, true,
                null, null, true, "Root", "Root", children, null, null, List.of());
    }

    private static CallerContext branchOwnerCtx(Integer branchId, Integer rootId) {
        return new CallerContext(CallerContext.Persona.BRANCH_OWNER, branchId, rootId, false,
                null, null, true, "Zone", "Root", List.of(), null, null, List.of());
    }

    private static Partner partner(int id, String name, String country) {
        return Partner.builder().id(id).name(name).country(country).build();
    }

    @Test
    void rootOwnerWithChildren_matrixContainsOnlyOperationalBranches() {
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101, 102)));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(101, 102))).thenReturn(List.of(
                partner(101, "Zone A", "VN"), partner(102, "Zone B", "VN")));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true);

        assertThat(response.rows()).extracting("branchId").containsExactlyInAnyOrder(101, 102);
    }

    @Test
    void chainRootThatBookedRevenue_keepsItsRow_soTotalsMatchTheLedger() {
        // TC-E-18: orders the head office creates itself are booked with zone_id NULL; without a root row
        // that money is missing from overview, matrix and export.
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101, 102)));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(100, 101, 102))).thenReturn(List.of(
                partner(100, "HQ", "VN"), partner(101, "Zone A", "VN"), partner(102, "Zone B", "VN")));
        when(revenueLedgerRepository.currencyGroupsForExecutiveTrend(
                org.mockito.ArgumentMatchers.eq(100), org.mockito.ArgumentMatchers.eq(List.of(100)),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.<Object[]>of(new Object[]{"VND", 2L}));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true);

        assertThat(response.rows()).extracting("branchId").containsExactlyInAnyOrder(100, 101, 102);
    }

    @Test
    void complexRootOwner_keepsTheComplexRow_forWhatTheVenueSellsItself() {
        // P4.4 (ROLE_FUNCTION_MAP §11.3 luật 5): tổ hợp là địa điểm — vé cổng, MoovPass, sự kiện
        // của tổ hợp ghi zone_id NULL nên nằm ở dòng root. Bỏ root như trụ sở CENTER là mất số này.
        Partner complex = partner(100, "Landmark", "VN");
        complex.setType(com.moovpark.moovparkbackend.models.enums.PartnerType.COMPLEX);
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101, 102)));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(complex));
        when(partnerRepository.findAllById(List.of(100, 101, 102))).thenReturn(List.of(
                complex, partner(101, "Zone A", "VN"), partner(102, "Zone B", "VN")));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true);

        assertThat(response.rows()).extracting("branchId").containsExactlyInAnyOrder(100, 101, 102);
        assertThat(response.rows()).filteredOn(r -> r.branchId().equals(100))
                .singleElement().satisfies(r -> assertThat(r.isRoot()).isTrue());
        assertThat(service.getBranchSnapshot(CALLER, 100, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30))
                .branchId()).isEqualTo(100);
    }

    @Test
    void branchOwner_matrixHasExactlyOneRow_theirOwnBranch_regardlessOfProviderData() {
        // Persona chi nhánh: visiblePartnerIds() CHỈ có đúng node của họ (101) dù
        // rootId (100) vẫn dùng để scope query ở tầng SQL cho COALESCE zone/complex.
        when(callerContextService.resolve(CALLER)).thenReturn(branchOwnerCtx(101, 100));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(101))).thenReturn(List.of(partner(101, "Zone A", "VN")));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true);

        // FakeRevenueProvider (bên dưới) CỐ Ý trả về dữ liệu cho branch 999 (giả lập
        // 1 provider bug/branch anh em lọt vào) — service KHÔNG được để lọt nó ra
        // ngoài vì assembler chỉ pivot theo scope.branchIds().
        assertThat(response.rows()).hasSize(1);
        assertThat(response.rows().get(0).branchId()).isEqualTo(101);
    }

    @Test
    void currencyCode_resolvedFromRootPartnerCountry_notFromCallerBranch() {
        when(callerContextService.resolve(CALLER)).thenReturn(branchOwnerCtx(101, 100));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "SG")));
        when(partnerRepository.findAllById(List.of(101))).thenReturn(List.of(partner(101, "Zone A", "SG")));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true);

        assertThat(response.currencyCode()).isEqualTo("SGD");
    }

    @Test
    void invalidSortKey_fallsBackToRevenue_doesNotThrow() {
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of()));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(100))).thenReturn(List.of(partner(100, "HQ", "VN")));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), MetricKey.RECEIVABLE_OVERDUE, true);

        // Chỉ FakeRevenueProvider được đăng ký (REVENUE) — cột RECEIVABLE_OVERDUE
        // không tồn tại trong raw map nên service phải fallback, không NPE.
        assertThat(response.columns()).extracting("key").containsExactly(MetricKey.REVENUE);
    }

    // ──────── Guard đa tiền tệ (PLAN §8.2 + rủi ro số 1 ở §7) ────────

    @Test
    void mixedCurrencyChain_throwsInsteadOfReturningASilentlyWrongMatrix() {
        // Root VN (VND) nhưng có 1 zone SG (SGD). revenue_ledger KHÔNG có cột currency
        // nên SUM() sẽ cộng thẳng VND với SGD rồi gắn nhãn "VND" — mọi thứ hạng sai.
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101, 102)));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(101, 102))).thenReturn(List.of(
                partner(101, "Zone VN", "VN"), partner(102, "Zone SG", "SG")));

        assertThatThrownBy(() -> service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Zone SG")
                .hasMessageContaining("SGD");
    }

    @Test
    void branchWithoutCountry_inheritsRootCurrency_doesNotTripTheGuard() {
        // Thiếu country là THIẾU DỮ LIỆU, không phải bằng chứng về tiền tệ khác.
        // Nếu guard coi null → "SGD" (default của CurrencyResolver) thì một chuỗi VN
        // chỉ cần 1 chi nhánh quên điền country là vỡ toàn bộ dashboard.
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101)));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(101))).thenReturn(List.of(
                partner(101, "Zone chưa khai country", null)));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true);

        assertThat(response.currencyCode()).isEqualTo("VND");
        assertThat(response.rows()).extracting("branchId").containsExactly(101);
    }

    @Test
    void singleCurrencyChain_passesGuard_soTodaysTenantsAreUnaffected() {
        // Kiểm trên prod 24/09/2026: KHÔNG chuỗi nào vượt quá 1 quốc gia (root 5 toàn SG,
        // root 4 toàn VN...). Test này khoá lại điều đó: guard KHÔNG được chặn ai hiện tại.
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101, 102)));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "SG")));
        when(partnerRepository.findAllById(List.of(101, 102))).thenReturn(List.of(
                partner(101, "Zone 1", "SG"), partner(102, "Zone 2", "SG")));

        BranchMatrixResponse response = service.getBranchMatrix(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), null, true);

        assertThat(response.currencyCode()).isEqualTo("SGD");
        assertThat(response.rows()).hasSize(2);
    }

    @Test
    void overview_ignoresRevenueTargetForAnotherCurrency() {
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of()));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(100))).thenReturn(List.of(partner(100, "HQ", "VN")));
        when(kpiTargetRepository.findByPartnerIdInAndPeriodAndStaffIdIsNull(
                List.of(100), LocalDate.of(2026, 9, 1))).thenReturn(List.of(KpiTarget.builder()
                .partnerId(100).period(LocalDate.of(2026, 9, 1)).metric(KpiMetric.REVENUE)
                .currencyCode("USD").target(new BigDecimal("200")).build()));

        var response = service.getOverview(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30));

        assertThat(response.anomalies()).isEmpty();
    }

    @Test
    void overview_flagsRevenueBelowBusinessTarget() {
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of()));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));
        when(partnerRepository.findAllById(List.of(100))).thenReturn(List.of(partner(100, "HQ", "VN")));
        when(kpiTargetRepository.findByPartnerIdInAndPeriodAndStaffIdIsNull(
                List.of(100), LocalDate.of(2026, 9, 1))).thenReturn(List.of(KpiTarget.builder()
                .partnerId(100).period(LocalDate.of(2026, 9, 1)).metric(KpiMetric.REVENUE)
                .target(new BigDecimal("200")).build()));

        var response = service.getOverview(
                CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30));

        assertThat(response.anomalies()).singleElement().satisfies(anomaly -> {
            assertThat(anomaly.branchId()).isEqualTo(100);
            assertThat(anomaly.reason()).isEqualTo("BELOW_TARGET");
            assertThat(anomaly.severity()).isEqualTo("SERIOUS");
        });
    }

    @Test
    void trend_rejectsAnyBranchOutsideVisibleScope() {
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101)));

        assertThatThrownBy(() -> service.getTrend(CALLER,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 9, 30), MetricKey.REVENUE, "MONTH", List.of(101, 999)))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class)
                .hasMessageContaining("outside your visible scope");
    }

    @Test
    void enrollmentTrendSubtractsReversalsFromConfirmedStudents() {
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101)));
        when(partnerRepository.findAllById(List.of(101))).thenReturn(List.of(partner(101, "Zone A", "VN")));
        when(partnerRepository.findById(100)).thenReturn(java.util.Optional.of(partner(100, "HQ", "VN")));

        RegistrationRequestRepository.BranchTrendRow confirmed = mock(RegistrationRequestRepository.BranchTrendRow.class);
        when(confirmed.getBranchId()).thenReturn(101);
        when(confirmed.getBucket()).thenReturn(LocalDate.of(2026, 9, 1));
        when(confirmed.getValue()).thenReturn(5L);
        RevenueLedgerRepository.BranchCountTrendRow reversed = mock(RevenueLedgerRepository.BranchCountTrendRow.class);
        when(reversed.getBranchId()).thenReturn(101);
        when(reversed.getBucket()).thenReturn(LocalDate.of(2026, 9, 1));
        when(reversed.getValue()).thenReturn(2L);

        when(registrationRequestRepository.confirmedTrend(
                List.of(101), LocalDate.of(2026, 9, 1).atStartOfDay(),
                LocalDate.of(2026, 10, 1).atStartOfDay().minusNanos(1), "month"))
                .thenReturn(List.of(confirmed));
        when(revenueLedgerRepository.reversalTrend(
                100, List.of(101), LocalDate.of(2026, 9, 1).atStartOfDay(),
                LocalDate.of(2026, 10, 1).atStartOfDay().minusNanos(1), "month"))
                .thenReturn(List.of(reversed));

        var response = service.getTrend(CALLER, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30),
                MetricKey.ENROLLMENT_NET, "MONTH", List.of(101));

        assertThat(response.series()).singleElement().satisfies(series ->
                assertThat(series.points()).singleElement().satisfies(point ->
                        assertThat(point.value()).isEqualByComparingTo("3")));
    }

    @Test
    void branchSnapshot_rejectsBranchOutsideVisibleScope() {
        when(callerContextService.resolve(CALLER)).thenReturn(rootOwnerCtx(100, List.of(101)));
        assertThatThrownBy(() -> service.getBranchSnapshot(CALLER, 999,
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
    }

    /** Fake provider cố tình "rò" dữ liệu của 1 branch NGOÀI scope để test guard. */
    private static class FakeRevenueProvider implements BranchMetricProvider {
        @Override
        public MetricKey key() {
            return MetricKey.REVENUE;
        }

        @Override
        public MetricDirection direction() {
            return MetricDirection.HIGHER_IS_BETTER;
        }

        @Override
        public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
            Map<Integer, MetricCell> out = new java.util.HashMap<>();
            for (Integer id : scope.branchIds()) {
                out.put(id, MetricCell.of(new BigDecimal("100"), BigDecimal.ZERO));
            }
            out.put(999, MetricCell.of(new BigDecimal("999999"), BigDecimal.ZERO)); // branch "lạ"
            return out;
        }
    }
}
