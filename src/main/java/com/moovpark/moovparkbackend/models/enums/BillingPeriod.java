package com.moovpark.moovparkbackend.models.enums;

/**
 * Chu kỳ thanh toán subscription.
 *
 * WHY tách enum riêng thay vì boolean isYearly?
 * -> Mở rộng dễ nếu sau này thêm QUARTERLY, SEMI_ANNUAL...
 *    Enum cũng tự validate input (Jackson reject giá trị lạ).
 */
public enum BillingPeriod {

    MONTHLY(1, 1.0),
    YEARLY(12, 10.0 / 12.0);  // Trả 10 tháng cho 12 tháng → giảm ~17%

    private final int months;
    private final double priceMultiplier; // Per-month multiplier so với MONTHLY

    BillingPeriod(int months, double priceMultiplier) {
        this.months = months;
        this.priceMultiplier = priceMultiplier;
    }

    /** Số tháng subscription được cộng thêm khi thanh toán thành công. */
    public int getMonths() { return months; }

    /**
     * Tính tổng giá cho billing period từ giá monthly.
     * MONTHLY: monthlyPrice * 1 = monthlyPrice
     * YEARLY:  monthlyPrice * 10 (trả 10 tháng, dùng 12 tháng)
     */
    public long calculateTotal(long monthlyPrice) {
        return Math.round(monthlyPrice * priceMultiplier * months);
    }

    /** Phần trăm tiết kiệm so với MONTHLY (0 cho MONTHLY, ~17 cho YEARLY). */
    public int getSavingsPercent() {
        if (this == MONTHLY) return 0;
        return (int) Math.round((1.0 - priceMultiplier) * 100);
    }
}
