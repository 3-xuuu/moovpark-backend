package com.moovpark.moovparkbackend.services.executive;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MetricCellTest {

    @Test
    void previousValueZero_deltaIsNull_notDivideByZero() {
        MetricCell cell = MetricCell.of(new BigDecimal("500"), BigDecimal.ZERO);

        assertThat(cell.deltaPercent()).isNull();
    }

    @Test
    void previousValueNull_deltaIsNull() {
        MetricCell cell = MetricCell.of(new BigDecimal("500"), null);

        assertThat(cell.deltaPercent()).isNull();
    }

    @Test
    void normalIncrease_computesCorrectPercent() {
        // 100 -> 150 = +50%
        MetricCell cell = MetricCell.of(new BigDecimal("150"), new BigDecimal("100"));

        assertThat(cell.deltaPercent()).isCloseTo(50.0, within(0.0001));
    }

    @Test
    void negativeBaseImproving_deltaReadsAsPositive_notInvertedSign() {
        // Chi nhánh đang co lại (-10 học sinh) kỳ trước, kỳ này hồi phục lên +5
        // → phải đọc là "cải thiện" (dương), KHÔNG phải 1 số âm kỳ quặc từ việc
        // chia cho previousValue âm trực tiếp. Xem MetricCell#of javadoc.
        MetricCell cell = MetricCell.of(new BigDecimal("5"), new BigDecimal("-10"));

        assertThat(cell.deltaPercent()).isPositive();
    }

    @Test
    void snapshot_hasNoPreviousValueOrDelta_onlyValue() {
        MetricCell cell = MetricCell.snapshot(new BigDecimal("1000"));

        assertThat(cell.value()).isEqualByComparingTo("1000");
        assertThat(cell.previousValue()).isNull();
        assertThat(cell.deltaPercent()).isNull();
        assertThat(cell.percentile()).isNull();
    }

    @Test
    void withPercentile_preservesOtherFields() {
        MetricCell original = MetricCell.of(new BigDecimal("150"), new BigDecimal("100"));

        MetricCell withPct = original.withPercentile(75.0);

        assertThat(withPct.value()).isEqualByComparingTo("150");
        assertThat(withPct.previousValue()).isEqualByComparingTo("100");
        assertThat(withPct.deltaPercent()).isEqualTo(original.deltaPercent());
        assertThat(withPct.percentile()).isEqualTo(75.0);
    }
}
