package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Pure transfer pricing: gifts remain gifts, discounts already paid stay in the source value. */
public final class ClassTransferPricing {
    private ClassTransferPricing() {}
    public record Amounts(BigDecimal catalogValue, BigDecimal difference, BigDecimal destinationValue) {}

    public static BigDecimal unitPrice(ClassTuitionPlan link, ClassEntity clazz) {
        var plan=link.getTuitionPlan();
        if (plan==null || !plan.isActive()) throw new BusinessException("TRANSFER_PLAN_INVALID", "Choose an active tuition plan.");
        BigDecimal unit;
        if (link.getPriceOverride()==null && plan.getChargeType()==TuitionChargeType.PER_SESSION) unit=plan.getPricePerSession();
        else {
            BigDecimal total=link.getPriceOverride()!=null ? link.getPriceOverride() : plan.getPrice();
            Integer sessions=plan.getSessions()!=null ? plan.getSessions() : clazz.getNumberOfSessions();
            if (total==null || sessions==null || sessions<=0) throw new BusinessException("TRANSFER_PRICE_REQUIRED", "The destination plan needs a price and session count.");
            unit=total.divide(BigDecimal.valueOf(sessions),8,RoundingMode.HALF_UP);
        }
        if (unit==null || unit.signum()<0) throw new BusinessException("TRANSFER_PRICE_REQUIRED", "The destination session price is missing.");
        return unit;
    }

    public static Amounts calculate(BigDecimal sourceValue, int paidSessions, BigDecimal unitPrice, String currency) {
        if (sourceValue.signum()<0 || paidSessions<0 || unitPrice.signum()<0) throw new IllegalArgumentException("Negative transfer pricing input");
        int scale=CurrencyResolver.minorUnitsPerMajor(currency)==1 ? 0 : 2;
        BigDecimal catalog=unitPrice.multiply(BigDecimal.valueOf(paidSessions)).setScale(scale,RoundingMode.HALF_UP);
        BigDecimal difference=catalog.subtract(sourceValue).setScale(scale,RoundingMode.HALF_UP);
        // Historical lots can contain fractions of a dong. Keep that residual in session value rather than lose/create money.
        BigDecimal destination=sourceValue.add(difference);
        if (destination.signum()<0) {
            difference=sourceValue.setScale(scale,RoundingMode.DOWN).negate();
            destination=sourceValue.add(difference);
        }
        return new Amounts(catalog,difference,destination);
    }
}
