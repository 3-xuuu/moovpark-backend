package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EnrollmentMetricProviderTest {

    private RegistrationRequestRepository registrationRequestRepository;
    private RevenueLedgerRepository revenueLedgerRepository;
    private EnrollmentMetricProvider provider;

    @BeforeEach
    void setUp() {
        registrationRequestRepository = mock(RegistrationRequestRepository.class);
        revenueLedgerRepository = mock(RevenueLedgerRepository.class);
        provider = new EnrollmentMetricProvider(registrationRequestRepository, revenueLedgerRepository);
    }

    private static ExecutiveScope scope(List<Integer> branchIds) {
        return ExecutiveScope.of(1, branchIds, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), "VND");
    }

    private static RegistrationRequestRepository.BranchCountRow newRow(int branchId, long cur, long prev) {
        RegistrationRequestRepository.BranchCountRow r = mock(RegistrationRequestRepository.BranchCountRow.class);
        when(r.getBranchId()).thenReturn(branchId);
        when(r.getCurValue()).thenReturn(cur);
        when(r.getPrevValue()).thenReturn(prev);
        return r;
    }

    private static RevenueLedgerRepository.BranchCountRow churnRow(int branchId, long cur, long prev) {
        RevenueLedgerRepository.BranchCountRow r = mock(RevenueLedgerRepository.BranchCountRow.class);
        when(r.getBranchId()).thenReturn(branchId);
        when(r.getCurValue()).thenReturn(cur);
        when(r.getPrevValue()).thenReturn(prev);
        return r;
    }

    @Test
    void net_isNewMinusChurn_forCurrentAndPreviousPeriod() {
        // Branch 1: kỳ này 10 mới - 3 nghỉ = net 7. Kỳ trước: 8 mới - 6 nghỉ = net 2.
        //
        // WHY dựng row ở statement RIÊNG trước khi when(...).thenReturn(...)?
        //   newRow()/churnRow() tự gọi mock()+when() — gọi lồng bên trong 1 when()
        //   khác đang chờ thenReturn() làm hỏng recorder stubbing toàn cục của
        //   Mockito (UnfinishedStubbingException).
        RegistrationRequestRepository.BranchCountRow newCount = newRow(1, 10, 8);
        when(registrationRequestRepository.countNewConfirmedByBranch(anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(newCount));
        RevenueLedgerRepository.BranchCountRow churnCount = churnRow(1, 3, 6);
        when(revenueLedgerRepository.aggregateReversalCountByBranch(any(), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(churnCount));

        Map<Integer, MetricCell> result = provider.compute(scope(List.of(1)));

        assertThat(result.get(1).value()).isEqualByComparingTo("7");
        assertThat(result.get(1).previousValue()).isEqualByComparingTo("2");
    }

    @Test
    void churnExceedsNew_netIsNegative_notClampedToZero() {
        // Branch co lại thật sự (nhiều học sinh nghỉ hơn học sinh mới) — net ÂM
        // phải được giữ nguyên, không clamp về 0 (clamp sẽ che mất tín hiệu xấu
        // CEO cần thấy).
        RegistrationRequestRepository.BranchCountRow newCount = newRow(1, 2, 5);
        when(registrationRequestRepository.countNewConfirmedByBranch(anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(newCount));
        RevenueLedgerRepository.BranchCountRow churnCount = churnRow(1, 9, 1);
        when(revenueLedgerRepository.aggregateReversalCountByBranch(any(), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(churnCount));

        Map<Integer, MetricCell> result = provider.compute(scope(List.of(1)));

        assertThat(result.get(1).value()).isEqualByComparingTo("-7");
    }

    @Test
    void branchWithNoActivityInEitherSource_isZeroZero_notMissing() {
        when(registrationRequestRepository.countNewConfirmedByBranch(anyList(), any(), any(), any(), any()))
                .thenReturn(List.of());
        when(revenueLedgerRepository.aggregateReversalCountByBranch(any(), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of());

        Map<Integer, MetricCell> result = provider.compute(scope(List.of(1, 2)));

        assertThat(result.get(1).value()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.get(2).value()).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
