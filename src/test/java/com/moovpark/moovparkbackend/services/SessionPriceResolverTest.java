package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A3-02: giá nạp thêm buổi theo gói học phí của lớp, giá thẻ chung chỉ là dự phòng. */
class SessionPriceResolverTest {

    private static final BigDecimal CENTER_PRICE = new BigDecimal("150000");

    private ClassTuitionPlanRepository classPlans;
    private TuitionChargeRepository charges;
    private ClassRepository classes;
    private SessionPriceResolver resolver;

    @BeforeEach
    void setUp() {
        classPlans = mock(ClassTuitionPlanRepository.class);
        charges = mock(TuitionChargeRepository.class);
        classes = mock(ClassRepository.class);
        resolver = new SessionPriceResolver(classPlans, charges, classes);
        when(charges.findFirstByStudentIdAndClassIdAndStatusAndTuitionPlanIdIsNotNullOrderByPaidAtDesc(
                any(), any(), eq(TuitionChargeStatus.PAID))).thenReturn(Optional.empty());
    }

    private MoovPassKey key() {
        return MoovPassKey.builder().classId(5).studentId(9).build();
    }

    private ClassTuitionPlan link(int planId, TuitionPlan plan, String override) {
        ClassTuitionPlan link = new ClassTuitionPlan();
        link.setClassId(5);
        link.setTuitionPlanId(planId);
        link.setTuitionPlan(plan);
        link.setPriceOverride(override == null ? null : new BigDecimal(override));
        return link;
    }

    private TuitionPlan perSession(String price) {
        return TuitionPlan.builder().chargeType(TuitionChargeType.PER_SESSION)
                .pricePerSession(new BigDecimal(price)).build();
    }

    @Test
    void classWithoutPlanFallsBackToTheCenterPrice() {
        when(classPlans.findActiveByClassId(5)).thenReturn(List.of());

        assertThat(resolver.unitPriceFor(key(), CENTER_PRICE)).isEqualByComparingTo("150000");
    }

    @Test
    void keyWithoutClassFallsBackToTheCenterPrice() {
        assertThat(resolver.unitPriceFor(MoovPassKey.builder().build(), CENTER_PRICE)).isEqualByComparingTo("150000");
    }

    @Test
    void perSessionPlanPriceWinsOverTheCenterPrice() {
        when(classPlans.findActiveByClassId(5)).thenReturn(List.of(link(1, perSession("300000"), null)));

        assertThat(resolver.unitPriceFor(key(), CENTER_PRICE)).isEqualByComparingTo("300000");
    }

    @Test
    void oneTimePlanPriceIsSpreadOverItsSessions() {
        TuitionPlan plan = TuitionPlan.builder().chargeType(TuitionChargeType.ONE_TIME)
                .price(new BigDecimal("3600000")).sessions(12).build();
        when(classPlans.findActiveByClassId(5)).thenReturn(List.of(link(1, plan, null)));

        assertThat(resolver.unitPriceFor(key(), CENTER_PRICE)).isEqualByComparingTo("300000");
    }

    @Test
    void classPriceOverrideIsTheWholePackagePrice() {
        ClassEntity clazz = ClassEntity.builder().numberOfSessions(10).build();
        when(classes.findById(5)).thenReturn(Optional.of(clazz));
        when(classPlans.findActiveByClassId(5)).thenReturn(List.of(link(1, perSession("999"), "2000000")));

        assertThat(resolver.unitPriceFor(key(), CENTER_PRICE)).isEqualByComparingTo("200000");
    }

    @Test
    void planWithoutAComputableUnitPriceFallsBackToTheCenterPrice() {
        TuitionPlan plan = TuitionPlan.builder().chargeType(TuitionChargeType.ONE_TIME)
                .price(new BigDecimal("3600000")).build(); // không biết số buổi
        when(classes.findById(5)).thenReturn(Optional.of(ClassEntity.builder().build()));
        when(classPlans.findActiveByClassId(5)).thenReturn(List.of(link(1, plan, null)));

        assertThat(resolver.unitPriceFor(key(), CENTER_PRICE)).isEqualByComparingTo("150000");
    }

    @Test
    void thePlanTheStudentAlreadyPaidForIsPreferred() {
        when(classPlans.findActiveByClassId(5)).thenReturn(List.of(
                link(1, perSession("100000"), null), link(2, perSession("250000"), null)));
        TuitionCharge paid = TuitionCharge.builder().tuitionPlanId(2).build();
        when(charges.findFirstByStudentIdAndClassIdAndStatusAndTuitionPlanIdIsNotNullOrderByPaidAtDesc(
                9, 5, TuitionChargeStatus.PAID)).thenReturn(Optional.of(paid));

        assertThat(resolver.unitPriceFor(key(), CENTER_PRICE)).isEqualByComparingTo("250000");
    }

    @Test
    void withoutAPaidChargeTheLowestPlanIdIsUsed() {
        when(classPlans.findActiveByClassId(5)).thenReturn(List.of(
                link(2, perSession("250000"), null), link(1, perSession("100000"), null)));

        assertThat(resolver.unitPriceFor(key(), CENTER_PRICE)).isEqualByComparingTo("100000");
    }
}
