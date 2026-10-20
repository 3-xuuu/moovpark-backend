package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A2-02/Q3: vào giữa khoá COHORT thu theo buổi còn lại. */
class CohortProrationTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 20);
    private static final Integer PARTNER = 10;

    private ClassScheduleRepository schedules;
    private AcademicPolicyService policies;
    private CohortProration proration;

    @BeforeEach
    void setUp() {
        schedules = mock(ClassScheduleRepository.class);
        policies = mock(AcademicPolicyService.class);
        PartnerRepository partners = mock(PartnerRepository.class);
        TenantClock clock = mock(TenantClock.class);
        when(partners.findById(PARTNER)).thenReturn(Optional.of(Partner.builder().id(PARTNER).build()));
        when(clock.today(PARTNER)).thenReturn(TODAY);
        when(policies.boolValue(any(), any(), any(), eq("tuition"), eq("prorateCohort"), eq(true))).thenReturn(true);
        proration = new CohortProration(schedules, policies, partners, clock);
    }

    private ClassEntity cohort() {
        return ClassEntity.builder().id(20).partnerId(PARTNER).classMode(ClassMode.COHORT).numberOfSessions(12).build();
    }

    @Test
    void chargesTheRemainingSessionsOfAPackage() {
        when(schedules.countUpcoming(20, TODAY)).thenReturn(8L);

        var r = proration.prorate(cohort(), PARTNER, new BigDecimal("3600000"), 12, "VND");

        assertThat(r.baseAmount()).isEqualByComparingTo("2400000");
        assertThat(r.sessions()).isEqualTo(8);
        assertThat(r.packageSessions()).isEqualTo(12);
    }

    @Test
    void roundsVndToTheNearestThousand() {
        when(schedules.countUpcoming(20, TODAY)).thenReturn(5L);

        var r = proration.prorate(cohort(), PARTNER, new BigDecimal("2000000"), 12, "VND");

        assertThat(r.baseAmount()).isEqualByComparingTo("833000"); // 833.333,33
    }

    @Test
    void otherCurrenciesRoundToTheMinorUnit() {
        when(schedules.countUpcoming(20, TODAY)).thenReturn(5L);

        var r = proration.prorate(cohort(), PARTNER, new BigDecimal("100.00"), 12, "SGD");

        assertThat(r.baseAmount()).isEqualByComparingTo("41.67");
    }

    @Test
    void doesNotApplyBeforeTheClassStartsOrWithoutASchedule() {
        when(schedules.countUpcoming(20, TODAY)).thenReturn(12L);
        assertThat(proration.prorate(cohort(), PARTNER, new BigDecimal("3600000"), 12, "VND")).isNull();

        when(schedules.countUpcoming(20, TODAY)).thenReturn(0L);
        assertThat(proration.prorate(cohort(), PARTNER, new BigDecimal("3600000"), 12, "VND")).isNull();
    }

    @Test
    void rollingClassesAndTheOffSwitchAreLeftAlone() {
        when(schedules.countUpcoming(20, TODAY)).thenReturn(8L);
        ClassEntity rolling = ClassEntity.builder().id(20).partnerId(PARTNER).classMode(ClassMode.ROLLING).build();
        assertThat(proration.prorate(rolling, PARTNER, new BigDecimal("3600000"), 12, "VND")).isNull();

        when(policies.boolValue(any(), any(), any(), eq("tuition"), eq("prorateCohort"), eq(true))).thenReturn(false);
        assertThat(proration.prorate(cohort(), PARTNER, new BigDecimal("3600000"), 12, "VND")).isNull();
    }
}
