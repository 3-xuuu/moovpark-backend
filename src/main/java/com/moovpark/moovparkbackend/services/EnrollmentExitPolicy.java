package com.moovpark.moovparkbackend.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Mức tín dụng hệ thống GỢI Ý khi học viên rút lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6). Mặc định không hoàn tiền; gợi ý
 * chỉ để nhân viên có con số khi quyết định. Các tham số là mặc định trong code cho tới khi có {@code academic_policies}
 * theo trung tâm (học bạ H3).
 *
 * <ul>
 *   <li>{@link Rule#BEFORE_START}: chưa tiêu buổi nào → toàn bộ số đã thu, trừ phí xử lý.</li>
 *   <li>{@link Rule#UNUSED_SESSIONS}: đã học nhưng còn ít nhất {@code credit-min-remaining-percent} số buổi → phần buổi
 *       chưa dùng theo giá trị mỗi buổi.</li>
 *   <li>{@link Rule#TOO_LATE}: còn ít hơn ngưỡng đó → không gợi ý tín dụng, buổi còn lại mất quyền dùng.</li>
 * </ul>
 */
@Component
public class EnrollmentExitPolicy {

    public enum Rule { BEFORE_START, UNUSED_SESSIONS, TOO_LATE, NOTHING_PAID, PRICING_REVIEW_REQUIRED }

    public record Suggestion(BigDecimal amount, Rule rule) {}

    private final int creditMinRemainingPercent;
    private final int adminFeePercent;

    public EnrollmentExitPolicy(
            @Value("${app.enrollment.credit-min-remaining-percent:50}") int creditMinRemainingPercent,
            @Value("${app.enrollment.admin-fee-percent:0}") int adminFeePercent) {
        this.creditMinRemainingPercent = creditMinRemainingPercent;
        this.adminFeePercent = adminFeePercent;
    }

    /** Giá trị một buổi = tiền đã thu ÷ tổng số buổi, làm tròn 2 chữ số. 0 khi chưa thu hoặc không có buổi. */
    public BigDecimal valuePerSession(BigDecimal paid, int totalSessions) {
        return totalSessions > 0 && paid.signum() > 0
                ? paid.divide(BigDecimal.valueOf(totalSessions), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    public Suggestion suggest(BigDecimal paid, int totalSessions, int usedSessions, int remainingSessions) {
        return suggest(paid, totalSessions, usedSessions, remainingSessions,
                creditMinRemainingPercent, adminFeePercent);
    }

    public Suggestion suggest(BigDecimal paid, int totalSessions, int usedSessions, int remainingSessions,
                              int creditMinRemainingPercent, int adminFeePercent) {
        if (paid.signum() <= 0) {
            return new Suggestion(BigDecimal.ZERO, Rule.NOTHING_PAID);
        }
        if (usedSessions <= 0) {
            BigDecimal fee = paid.multiply(BigDecimal.valueOf(adminFeePercent)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            return new Suggestion(paid.subtract(fee).setScale(2, RoundingMode.DOWN), Rule.BEFORE_START);
        }
        boolean enoughLeft = totalSessions > 0 && remainingSessions * 100 >= creditMinRemainingPercent * totalSessions;
        if (!enoughLeft || remainingSessions <= 0) {
            return new Suggestion(BigDecimal.ZERO, Rule.TOO_LATE);
        }
        BigDecimal unused = valuePerSession(paid, totalSessions).multiply(BigDecimal.valueOf(remainingSessions))
                .setScale(2, RoundingMode.DOWN);
        return new Suggestion(unused.min(paid), Rule.UNUSED_SESSIONS);
    }

    /** C2: use the exact sum of remaining FIFO lots; unit-price averages are display-only. */
    public Suggestion suggestLots(BigDecimal paid, BigDecimal unused, int paidSessions, int usedSessions,
                                  int paidRemaining, String currency, int minPercent, int feePercent) {
        if (paid.signum() <= 0) return new Suggestion(BigDecimal.ZERO, Rule.NOTHING_PAID);
        if (usedSessions <= 0) {
            BigDecimal afterFee = unused.multiply(BigDecimal.valueOf(100L - feePercent))
                    .divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP);
            return new Suggestion(roundMoney(afterFee, currency), Rule.BEFORE_START);
        }
        if (paidSessions <= 0 || paidRemaining <= 0 || (long) paidRemaining * 100 < (long) minPercent * paidSessions) {
            return new Suggestion(BigDecimal.ZERO, Rule.TOO_LATE);
        }
        return new Suggestion(roundMoney(unused.min(paid), currency), Rule.UNUSED_SESSIONS);
    }

    static BigDecimal roundMoney(BigDecimal amount, String currency) {
        int scale = com.moovpark.moovparkbackend.utils.CurrencyResolver.minorUnitsPerMajor(currency) == 1 ? 0 : 2;
        return amount.setScale(scale, RoundingMode.DOWN);
    }

    int defaultCreditMinRemainingPercent() { return creditMinRemainingPercent; }
    int defaultAdminFeePercent() { return adminFeePercent; }
}
