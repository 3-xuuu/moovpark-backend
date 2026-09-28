package com.moovpark.moovparkbackend.services.executive;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bảo vệ 2 chỗ dễ sai nhất trong ma trận: percentile khi có TIE, và tie giữa các
 * BigDecimal khác SCALE nhưng cùng giá trị (0 vs 0.00) — {@code BigDecimal.equals()}
 * coi 2 số này KHÁC NHAU dù {@code compareTo() == 0}. Dùng distinct()/HashMap trực
 * tiếp trên BigDecimal sẽ tách nhầm thành 2 nhóm và làm lệch percentile của MỌI
 * branch phía trên nhóm bị tách sai — đúng dạng lỗi "số liệu sai mà nhìn vẫn hợp lý"
 * cảnh báo ở docs/EXECUTIVE_DASHBOARD_PLAN.md §7.
 */
class ExecutiveMatrixAssemblerTest {

    private final ExecutiveMatrixAssembler assembler = new ExecutiveMatrixAssembler();

    private static ExecutiveScope scope(Integer rootId, List<Integer> branchIds) {
        return ExecutiveScope.of(rootId, branchIds, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), "VND");
    }

    @Test
    void threeDistinctValues_getPercentiles0_50_100() {
        Map<Integer, MetricCell> revenue = Map.of(
                1, MetricCell.of(new BigDecimal("100"), BigDecimal.ZERO),
                2, MetricCell.of(new BigDecimal("300"), BigDecimal.ZERO),
                3, MetricCell.of(new BigDecimal("200"), BigDecimal.ZERO)
        );

        List<BranchMatrixRow> rows = assembler.assemble(
                scope(1, List.of(1, 2, 3)),
                Map.of(MetricKey.REVENUE, revenue),
                Map.of(1, "A", 2, "B", 3, "C"));

        assertThat(percentileOf(rows, 1)).isEqualTo(0.0);
        assertThat(percentileOf(rows, 3)).isEqualTo(50.0);
        assertThat(percentileOf(rows, 2)).isEqualTo(100.0);
    }

    @Test
    void tiedValuesWithDifferentScale_areTreatedAsOneGroup_notSplit() {
        // Branch 1 chưa phát sinh gì → seed BigDecimal.ZERO (scale 0, "0").
        // Branch 2 DB trả về COALESCE(SUM(...), 0) cho ra "0.00" (scale 2).
        // Cả 2 CÙNG GIÁ TRỊ theo compareTo() nhưng equals() coi là khác nhau.
        Map<Integer, MetricCell> revenue = Map.of(
                1, MetricCell.of(BigDecimal.ZERO, BigDecimal.ZERO),
                2, MetricCell.of(new BigDecimal("0.00"), BigDecimal.ZERO),
                3, MetricCell.of(new BigDecimal("500"), BigDecimal.ZERO)
        );

        List<BranchMatrixRow> rows = assembler.assemble(
                scope(1, List.of(1, 2, 3)),
                Map.of(MetricKey.REVENUE, revenue),
                Map.of(1, "A", 2, "B", 3, "C"));

        // 2 branch hoà (mean rank của nhóm {0,1} = 0.5) → cùng 1 percentile,
        // KHÔNG phải 2 nhóm riêng (sẽ cho 0.0 và 50.0 nếu bị tách nhầm).
        double expectedTiePercentile = 0.5 * 100.0 / 2; // meanRank=0.5, n=3 → 25.0
        assertThat(percentileOf(rows, 1)).isEqualTo(expectedTiePercentile);
        assertThat(percentileOf(rows, 2)).isEqualTo(expectedTiePercentile);
        assertThat(percentileOf(rows, 3)).isEqualTo(100.0);
    }

    @Test
    void singleBranchScope_percentileIsNull_notMisleadingNumber() {
        Map<Integer, MetricCell> revenue = Map.of(
                7, MetricCell.of(new BigDecimal("999"), BigDecimal.ZERO)
        );

        List<BranchMatrixRow> rows = assembler.assemble(
                scope(1, List.of(7)),
                Map.of(MetricKey.REVENUE, revenue),
                Map.of(7, "Solo Branch"));

        assertThat(percentileOf(rows, 7)).isNull();
    }

    @Test
    void missingBranch_doesNotParticipateInPercentile() {
        Map<Integer, MetricCell> revenue = Map.of(
                1, MetricCell.of(new BigDecimal("100"), BigDecimal.ZERO),
                2, MetricCell.of(new BigDecimal("300"), BigDecimal.ZERO)
        );

        List<BranchMatrixRow> rows = assembler.assemble(
                scope(1, List.of(1, 2, 3)),
                Map.of(MetricKey.REVENUE, revenue),
                Map.of(1, "A", 2, "B", 3, "Not launched"));

        assertThat(percentileOf(rows, 1)).isEqualTo(0.0);
        assertThat(percentileOf(rows, 2)).isEqualTo(100.0);
        assertThat(rows.stream().filter(r -> r.branchId().equals(3)).findFirst().orElseThrow().metrics())
                .doesNotContainKey(MetricKey.REVENUE);
    }

    @Test
    void assemble_flagsRootRow_andSkipsBranchMissingFromProviderMap() {
        // Provider RECEIVABLE_OVERDUE chỉ trả về cho branch 2 — branch 1 (root)
        // KHÔNG có trong map (vd provider tương lai chưa phủ hết mọi loại branch).
        Map<Integer, MetricCell> receivable = Map.of(2, MetricCell.snapshot(new BigDecimal("1000")));

        List<BranchMatrixRow> rows = assembler.assemble(
                scope(1, List.of(1, 2)),
                Map.of(MetricKey.RECEIVABLE_OVERDUE, receivable),
                Map.of(1, "Root Direct", 2, "Zone B"));

        BranchMatrixRow rootRow = rows.stream().filter(r -> r.branchId().equals(1)).findFirst().orElseThrow();
        BranchMatrixRow zoneRow = rows.stream().filter(r -> r.branchId().equals(2)).findFirst().orElseThrow();

        assertThat(rootRow.isRoot()).isTrue();
        assertThat(rootRow.metrics()).doesNotContainKey(MetricKey.RECEIVABLE_OVERDUE);
        assertThat(zoneRow.isRoot()).isFalse();
        assertThat(zoneRow.metrics()).containsKey(MetricKey.RECEIVABLE_OVERDUE);
    }

    @Test
    void sortBy_descending_putsHighestValueFirst_missingColumnSortsLast() {
        BranchMatrixRow high = row(1, "High", MetricKey.REVENUE, new BigDecimal("500"));
        BranchMatrixRow low = row(2, "Low", MetricKey.REVENUE, new BigDecimal("100"));
        BranchMatrixRow missing = new BranchMatrixRow(3, "Missing", false, Map.of());

        List<BranchMatrixRow> sorted = assembler.sortBy(List.of(low, missing, high), MetricKey.REVENUE, true);

        assertThat(sorted).extracting(BranchMatrixRow::branchId).containsExactly(1, 2, 3);
    }

    @Test
    void sortBy_ascending_alsoPutsMissingColumnLast() {
        BranchMatrixRow positive = row(1, "Positive", MetricKey.ENROLLMENT_NET, new BigDecimal("5"));
        BranchMatrixRow negative = row(2, "Negative", MetricKey.ENROLLMENT_NET, new BigDecimal("-2"));
        BranchMatrixRow missing = new BranchMatrixRow(3, "Missing", false, Map.of());

        List<BranchMatrixRow> sorted = assembler.sortBy(
                List.of(positive, missing, negative), MetricKey.ENROLLMENT_NET, false);

        assertThat(sorted).extracting(BranchMatrixRow::branchId).containsExactly(2, 1, 3);
    }

    private static BranchMatrixRow row(int id, String name, MetricKey key, BigDecimal value) {
        return new BranchMatrixRow(id, name, false, Map.of(key, MetricCell.of(value, BigDecimal.ZERO)));
    }

    private static Double percentileOf(List<BranchMatrixRow> rows, int branchId) {
        return rows.stream()
                .filter(r -> r.branchId().equals(branchId))
                .findFirst().orElseThrow()
                .metrics().get(MetricKey.REVENUE)
                .percentile();
    }
}
