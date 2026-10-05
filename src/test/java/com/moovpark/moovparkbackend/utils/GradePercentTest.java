package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GradePercentTest {

    @Test
    void lettersNumbersFractionsAndPercents() {
        assertThat(GradePercent.of("A+")).isEqualTo(97);
        assertThat(GradePercent.of(" b- ")).isEqualTo(80);
        assertThat(GradePercent.of("9")).isEqualTo(90);        // thang 10
        assertThat(GradePercent.of("8,5")).isEqualTo(85);
        assertThat(GradePercent.of("85")).isEqualTo(85);       // thang 100
        assertThat(GradePercent.of("9/10")).isEqualTo(90);
        assertThat(GradePercent.of("45 / 50")).isEqualTo(90);
        assertThat(GradePercent.of("85%")).isEqualTo(85);
    }

    @Test
    void unreadableGradesAreIgnored() {
        assertThat(GradePercent.of(null)).isNull();
        assertThat(GradePercent.of("")).isNull();
        assertThat(GradePercent.of("Giỏi")).isNull();
        assertThat(GradePercent.of("120")).isNull();
        assertThat(GradePercent.of("11/10")).isNull();
        assertThat(GradePercent.of("150%")).isNull();
    }
}
