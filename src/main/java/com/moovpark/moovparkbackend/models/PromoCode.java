package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PromoDiscountType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Promo / voucher code áp cho subscription (upgrade gói + top-up slot).
 *
 * WHY tách khỏi {@link PlanPricing}?
 * -> plan_pricing.discountPercent = promo TOÀN GÓI (ai mua cũng được, là 1 phiên
 *    bản giá). PromoCode = mã USER TỰ NHẬP, có giới hạn lượt/hạn dùng/điều kiện
 *    đơn riêng → vòng đời + ràng buộc khác hẳn. Chỉ SYSTEM_ADMIN tạo.
 *
 * WHY dual-currency (VND + SGD cents) thay vì convert runtime?
 * -> Giống plan_pricing: tỷ giá biến động → lưu cứng cả 2 giá cho deterministic.
 *    Country VN → dùng nhánh VND, còn lại → SGD cents (khớp Stripe).
 */
@Entity
@Table(name = "promo_codes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromoCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Mã user nhập — LUÔN lưu UPPERCASE để so khớp case-insensitive. */
    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 16)
    private PromoDiscountType discountType;

    /** % giảm (0..100) — chỉ dùng khi discountType = PERCENT. */
    @Column(name = "percent_off", precision = 5, scale = 2)
    private BigDecimal percentOff;

    /** Trần giảm tối đa khi PERCENT (null = không giới hạn). */
    @Column(name = "max_discount_vnd")
    private Long maxDiscountVnd;

    @Column(name = "max_discount_sgd_cents")
    private Long maxDiscountSgdCents;

    /** Số tiền giảm cố định khi FIXED. */
    @Column(name = "amount_off_vnd")
    private Long amountOffVnd;

    @Column(name = "amount_off_sgd_cents")
    private Long amountOffSgdCents;

    /** Đơn tối thiểu để áp mã (null = không ràng buộc). */
    @Column(name = "min_order_vnd")
    private Long minOrderVnd;

    @Column(name = "min_order_sgd_cents")
    private Long minOrderSgdCents;

    /** Code gói áp dụng (PlanType.name()). null/empty = mọi gói. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "applicable_plans", columnDefinition = "jsonb")
    @Builder.Default
    private List<String> applicablePlans = new ArrayList<>();

    /** Billing period áp dụng (MONTHLY/YEARLY). null/empty = cả 2. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "applicable_periods", columnDefinition = "jsonb")
    @Builder.Default
    private List<String> applicablePeriods = new ArrayList<>();

    /** Mã có dùng cho top-up Partner slot không. */
    @Column(name = "applies_to_topup", nullable = false)
    @Builder.Default
    private Boolean appliesToTopup = true;

    @Column(name = "valid_from", nullable = false)
    @Builder.Default
    private LocalDateTime validFrom = LocalDateTime.now();

    /** null = vĩnh viễn. */
    @Column(name = "valid_to")
    private LocalDateTime validTo;

    /** Tổng lượt toàn hệ thống (null = ∞). */
    @Column(name = "max_redemptions")
    private Integer maxRedemptions;

    /**
     * Số lượt tối đa MỘT KHÁCH được dùng mã này (null = ∞).
     *
     * <p>WHY cần tách khỏi {@link #maxRedemptions}? -> Trần toàn hệ thống không
     * chặn được 1 partner dùng lại mã nhiều lần. Với {@link #appliesToTopup}=true
     * (mặc định), 1 center có thể mua top-up slot nhiều đợt và ăn giảm giá mọi
     * đợt. Đây là trần theo KHÁCH, đếm từ invoice_subscriptions đã PAID.</p>
     *
     * <p>NULL giữ hành vi cũ (không giới hạn) để không đổi luật chơi của mã đang
     * chạy trên prod; form tạo mã mới prefill sẵn 1 — xem promo-client.tsx.</p>
     */
    @Column(name = "max_redemptions_per_partner")
    private Integer maxRedemptionsPerPartner;

    @Column(name = "redeemed_count", nullable = false)
    @Builder.Default
    private Integer redeemedCount = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    // ──────────────── Domain helpers ────────────────

    /** Mã còn hiệu lực về mặt trạng thái + thời gian (CHƯA xét điều kiện đơn). */
    public boolean isLiveAt(LocalDateTime now) {
        if (!Boolean.TRUE.equals(isActive)) return false;
        if (validFrom != null && validFrom.isAfter(now)) return false;
        if (validTo != null && !validTo.isAfter(now)) return false;
        return true;
    }

    /** Còn lượt dùng (max_redemptions null = ∞). */
    public boolean hasRemainingRedemptions() {
        return maxRedemptions == null || (redeemedCount != null ? redeemedCount : 0) < maxRedemptions;
    }

    /** Mã có áp cho gói {@code planCode} không. */
    public boolean appliesToPlan(String planCode) {
        return applicablePlans == null || applicablePlans.isEmpty()
                || applicablePlans.contains(planCode);
    }

    /** Mã có áp cho period {@code period} (vd "YEARLY") không. */
    public boolean appliesToPeriod(String period) {
        return applicablePeriods == null || applicablePeriods.isEmpty()
                || applicablePeriods.contains(period);
    }

    /** Đơn tối thiểu theo currency (null = không ràng buộc). */
    public Long minOrder(boolean isVnd) {
        return isVnd ? minOrderVnd : minOrderSgdCents;
    }

    /**
     * Tính số tiền giảm cho 1 đơn giá {@code baseAmount} (đơn vị nhỏ nhất theo
     * currency: VND nguyên, SGD cents). KHÔNG bao giờ vượt quá baseAmount —
     * tránh total âm.
     *
     * WHY round HALF_DOWN cho PERCENT?
     * -> Đồng bộ với {@link PlanPricing}: làm tròn xuống tiền GIẢM nghĩa là user
     *    được lợi nhẹ thay vì bị charge dư. Banker-friendly + tránh fraction VND.
     */
    public long computeDiscount(long baseAmount, boolean isVnd) {
        if (baseAmount <= 0) return 0;
        long discount;
        if (discountType == PromoDiscountType.FIXED) {
            Long off = isVnd ? amountOffVnd : amountOffSgdCents;
            discount = off != null ? off : 0L;
        } else { // PERCENT
            if (percentOff == null || percentOff.signum() <= 0) return 0;
            discount = BigDecimal.valueOf(baseAmount)
                    .multiply(percentOff)
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                    .longValue();
            Long cap = isVnd ? maxDiscountVnd : maxDiscountSgdCents;
            if (cap != null && discount > cap) discount = cap;
        }
        // Không giảm quá giá trị đơn.
        return Math.min(discount, baseAmount);
    }
}
