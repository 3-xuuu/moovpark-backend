package com.moovpark.moovparkbackend.services.executive.metrics;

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

class RevenueMetricProviderTest {

    private RevenueLedgerRepository revenueLedgerRepository;
    private RevenueMetricProvider provider;

    @BeforeEach
    void setUp() {
        revenueLedgerRepository = mock(RevenueLedgerRepository.class);
        provider = new RevenueMetricProvider(revenueLedgerRepository);
    }

    private static ExecutiveScope scope(Integer rootId, List<Integer> branchIds) {
        return ExecutiveScope.of(rootId, branchIds, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), "VND");
    }

    private static RevenueLedgerRepository.BranchAmountRow row(int branchId, String cur, String prev) {
        RevenueLedgerRepository.BranchAmountRow r = mock(RevenueLedgerRepository.BranchAmountRow.class);
        when(r.getBranchId()).thenReturn(branchId);
        when(r.getCurValue()).thenReturn(new BigDecimal(cur));
        when(r.getPrevValue()).thenReturn(new BigDecimal(prev));
        return r;
    }

    @Test
    void branchWithNoLedgerEntries_stillAppearsInResult_withZero() {
        // Branch 2 KHÔNG có entry nào trong revenue_ledger ở cả 2 kỳ — SQL GROUP BY
        // sẽ không sinh row cho nó. Provider PHẢI tự điền 0, không được để biến mất
        // khỏi map (xem BranchMetricProvider#compute javadoc).
        //
        // WHY dựng row() ở statement RIÊNG (không gọi lồng trong when(...).thenReturn()):
        //   row() tự nó gọi mock()+when() — lồng vào bên trong 1 when(...) khác đang
        //   "chờ" thenReturn() làm hỏng recorder stubbing toàn cục của Mockito
        //   (UnfinishedStubbingException), vì tham số được Java eval TRƯỚC khi
        //   thenReturn() của lời gọi ngoài được ghi nhận.
        RevenueLedgerRepository.BranchAmountRow branch1Row = row(1, "500000", "400000");
        when(revenueLedgerRepository.aggregateGrossByBranch(any(), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(branch1Row));

        Map<Integer, MetricCell> result = provider.compute(scope(1, List.of(1, 2)));

        assertThat(result).containsKeys(1, 2);
        assertThat(result.get(2).value()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.get(1).value()).isEqualByComparingTo("500000");
        assertThat(result.get(1).previousValue()).isEqualByComparingTo("400000");
    }

    @Test
    void key_and_direction_areCorrect() {
        assertThat(provider.key()).isEqualTo(com.moovpark.moovparkbackend.services.executive.MetricKey.REVENUE);
        assertThat(provider.direction())
                .isEqualTo(com.moovpark.moovparkbackend.services.executive.MetricDirection.HIGHER_IS_BETTER);
    }
}
