package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.*;

class ClassTransferPricingTest {
    @Test void moreExpensiveClassCollectsOnlyTheDifference() {
        var price=ClassTransferPricing.calculate(new BigDecimal("800000"),8,new BigDecimal("200000"),"VND");
        assertThat(price.difference()).isEqualByComparingTo("800000");
        assertThat(price.destinationValue()).isEqualByComparingTo("1600000");
    }
    @Test void cheaperClassCreditsTheDifference() {
        var price=ClassTransferPricing.calculate(new BigDecimal("800000"),8,new BigDecimal("50000"),"VND");
        assertThat(price.difference()).isEqualByComparingTo("-400000");
        assertThat(price.destinationValue()).isEqualByComparingTo("400000");
    }
    @Test void fractionalHistoricDongStayInTheDestinationRatherThanDisappear() {
        var price=ClassTransferPricing.calculate(new BigDecimal("666666.67"),2,new BigDecimal("400000"),"VND");
        assertThat(price.difference()).isEqualByComparingTo("133333");
        assertThat(price.destinationValue()).isEqualByComparingTo("799999.67");
        var free=ClassTransferPricing.calculate(new BigDecimal("0.67"),1,BigDecimal.ZERO,"VND");
        assertThat(free.destinationValue()).isEqualByComparingTo("0.67");
        assertThat(free.difference()).isZero();
    }
    @Test void totalAndOverridePlansDivideBeforeMultiplyingAndRoundOnlyAtSettlement() {
        var clazz=new ClassEntity();clazz.setNumberOfSessions(3);
        var plan=TuitionPlan.builder().chargeType(TuitionChargeType.ONE_TIME).price(new BigDecimal("1000000")).build();
        var link=ClassTuitionPlan.builder().tuitionPlan(plan).build();
        BigDecimal unit=ClassTransferPricing.unitPrice(link,clazz);
        assertThat(ClassTransferPricing.calculate(BigDecimal.ZERO,3,unit,"VND").catalogValue()).isEqualByComparingTo("1000000");
        link.setPriceOverride(new BigDecimal("900000"));
        assertThat(ClassTransferPricing.unitPrice(link,clazz)).isEqualByComparingTo("300000");
    }
    @Test void onlyPaidSessionsAreRepricedAndCentCurrenciesKeepCents() {
        var price=ClassTransferPricing.calculate(new BigDecimal("80.20"),8,new BigDecimal("12.55"),"USD");
        assertThat(price.catalogValue()).isEqualByComparingTo("100.40");
        assertThat(price.difference()).isEqualByComparingTo("20.20");
        assertThat(ClassTransferPricing.calculate(BigDecimal.ZERO,0,new BigDecimal("200000"),"VND").difference()).isZero();
    }
}
