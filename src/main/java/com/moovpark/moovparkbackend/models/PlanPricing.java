package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Lịch sử giá của 1 SubscriptionPlan — APPEND-ONLY.
 *
 * WHY không UPDATE giá trực tiếp mà luôn INSERT row mới?
 * -> 1. Invoice đã issue tham chiếu pricing_id snapshot tại lúc mua. Nếu
 *      UPDATE giá → invoice cũ tự dưng "đổi giá", audit/legal fail.
 *    2. Schedule promo trước: SYSTEM_ADMIN tạo row với valid_from='2026-11-25 00:00'
 *      → tự kích hoạt đúng giờ.
 *    3. Rollback dễ: row promo lỗi → set valid_to=now → tự fallback row trước đó.
 *
 * WHY 2 currency dual storage thay vì conversion runtime?
 * -> Tỷ giá biến động hằng giờ. Nếu store 1 currency + convert → 2 user mua
 *    cùng 1 lúc có thể ra giá khác do tỷ giá cache khác. Store cứng cả 2
 *    giá đảm bảo deterministic. SGD lưu cents (long) cho khớp Stripe API.
 */
@Entity
@Table(name = "plan_pricing")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanPricing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "plan_id", nullable = false)
    private Integer planId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", insertable = false, updatable = false)
    private SubscriptionPlan plan;

    /** Monthly base price cho user country=VN — đơn vị VND (whole). */
    @Column(name = "base_price_vnd", nullable = false)
    @Builder.Default
    private Long basePriceVnd = 0L;

    /** Monthly base price cho user country=INTERNATIONAL (ngoài Eurozone) — đơn vị USD cents (tên cột "sgd" là legacy). */
    @Column(name = "base_price_sgd_cents", nullable = false)
    @Builder.Default
    private Long basePriceSgdCents = 0L;

    /**
     * Monthly base price cho user Eurozone — đơn vị EUR cents.
     * Tầng giá thứ 3 (bên cạnh VND/USD) từ 2026-09-05 — xem migration V20260905_05.
     */
    @Column(name = "base_price_eur_cents", nullable = false)
    @Builder.Default
    private Long basePriceEurCents = 0L;

    /** Phí cộng thêm mỗi Partner vượt minPartners (VND). 0 cho plan single-tenant. */
    @Column(name = "extra_partner_price_vnd", nullable = false)
    @Builder.Default
    private Long extraPartnerPriceVnd = 0L;

    @Column(name = "extra_partner_price_sgd_cents", nullable = false)
    @Builder.Default
    private Long extraPartnerPriceSgdCents = 0L;

    @Column(name = "extra_partner_price_eur_cents", nullable = false)
    @Builder.Default
    private Long extraPartnerPriceEurCents = 0L;

    /**
     * Promo discount 0-100%. 0 = giá gốc, 30 = giảm 30%.
     * WHY không tách bảng "promotions" riêng?
     * -> Promo = 1 pricing row có discount > 0. Hết promo → INSERT row mới
     *    discount=0. Giữ flat structure, dễ query active pricing.
     */
    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal discountPercent = BigDecimal.ZERO;

    /** Pricing row active khi valid_from <= now < valid_to (NULL = vĩnh viễn). */
    @Column(name = "valid_from", nullable = false)
    private LocalDateTime validFrom;

    @Column(name = "valid_to")
    private LocalDateTime validTo;

    /**
     * % tiết kiệm khi mua YEARLY thay vì 12 tháng MONTHLY.
     *
     * WHY tách khỏi {@link #discountPercent}?
     * -> discountPercent = PROMO (Black Friday, flash sale), áp lên cả monthly + yearly.
     *    yearlyDiscountPercent = STRUCTURAL (mua dài hạn thì rẻ hơn). Tách 2 concept
     *    cho phép admin cấu hình độc lập: Pro save 17% vs Plus save 25% (vd).
     *
     *    Cùng tồn tại: monthly=3M, yearlySave=16.67% → yearly gross=30M.
     *    Apply promo -30% → final yearly=21M.
     */
    @Column(name = "yearly_discount_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal yearlyDiscountPercent = new BigDecimal("16.67");

    /**
     * Giá YEARLY LIST trực tiếp (tổng 12 tháng, TRƯỚC promo) — VND.
     *
     * WHY thêm field này thay vì luôn suy từ yearlyDiscountPercent?
     * -> Model % không cho số tròn: 2,400,000 × 12 × (1-16.67%) = 23,999,... (lẻ).
     *    Business muốn niêm yết giá năm CHỐT (vd 24,000,000₫ = 2,000,000/tháng).
     *    NULL hoặc 0 = fallback computeYearly (% structural). Set > 0 = dùng thẳng.
     *    Song song với basePrice* (= LIST), discountedYearly() vẫn áp promo discount.
     */
    @Column(name = "yearly_price_vnd")
    private Long yearlyPriceVnd;

    @Column(name = "yearly_price_sgd_cents")
    private Long yearlyPriceSgdCents;

    @Column(name = "yearly_price_eur_cents")
    private Long yearlyPriceEurCents;

    /** Số học viên mỗi block mua thêm + mỗi partner gồm sẵn. Business constant. */
    public static final int STUDENTS_PER_BLOCK = 500;

    /**
     * Giá 1 block {@value #STUDENTS_PER_BLOCK} học viên mua thêm/tháng (LIST, trước promo) — VND.
     *
     * WHY?
     * -> Mỗi partner gồm sẵn {@value #STUDENTS_PER_BLOCK} HS. Center 1 partner muốn
     *    thêm HS mà KHÔNG thêm partner → mua block HS lẻ. 0 = gói không bán block HS.
     *    Promo discountPercent áp lên giá này (song song base/extra).
     */
    @Column(name = "student_block_price_vnd", nullable = false)
    @Builder.Default
    private Long studentBlockPriceVnd = 0L;

    @Column(name = "student_block_price_sgd_cents", nullable = false)
    @Builder.Default
    private Long studentBlockPriceSgdCents = 0L;

    @Column(name = "student_block_price_eur_cents", nullable = false)
    @Builder.Default
    private Long studentBlockPriceEurCents = 0L;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    // ──────────────── Domain helpers ────────────────

    /** Giá VND sau discount (làm tròn xuống, không tạo fraction VND). */
    public long discountedBaseVnd() {
        return applyDiscount(basePriceVnd);
    }

    public long discountedBaseSgdCents() {
        return applyDiscount(basePriceSgdCents);
    }

    public long discountedBaseEurCents() {
        return applyDiscount(basePriceEurCents);
    }

    public long discountedExtraPartnerVnd() {
        return applyDiscount(extraPartnerPriceVnd);
    }

    public long discountedExtraPartnerSgdCents() {
        return applyDiscount(extraPartnerPriceSgdCents);
    }

    public long discountedExtraPartnerEurCents() {
        return applyDiscount(extraPartnerPriceEurCents);
    }

    public long discountedStudentBlockVnd() {
        return applyDiscount(studentBlockPriceVnd);
    }

    public long discountedStudentBlockSgdCents() {
        return applyDiscount(studentBlockPriceSgdCents);
    }

    public long discountedStudentBlockEurCents() {
        return applyDiscount(studentBlockPriceEurCents);
    }

    /**
     * Accessor tổng quát theo currency ISO — dùng ở SubscriptionServiceImpl thay
     * cho chuỗi ternary isVn ? ...Vnd() : ...SgdCents() giờ đã thành 3 nhánh.
     * WHY switch thay vì Map<String,Supplier>? -> 3 nhánh cố định, switch rõ ràng
     * hơn, không cần build map mỗi lần gọi.
     */
    public long discountedBase(String currency) {
        return switch (currency) {
            case "VND" -> discountedBaseVnd();
            case "EUR" -> discountedBaseEurCents();
            default -> discountedBaseSgdCents();
        };
    }

    public long discountedExtraPartner(String currency) {
        return switch (currency) {
            case "VND" -> discountedExtraPartnerVnd();
            case "EUR" -> discountedExtraPartnerEurCents();
            default -> discountedExtraPartnerSgdCents();
        };
    }

    public long discountedStudentBlock(String currency) {
        return switch (currency) {
            case "VND" -> discountedStudentBlockVnd();
            case "EUR" -> discountedStudentBlockEurCents();
            default -> discountedStudentBlockSgdCents();
        };
    }

    public long discountedYearly(String currency) {
        return switch (currency) {
            case "VND" -> discountedYearlyVnd();
            case "EUR" -> discountedYearlyEurCents();
            default -> discountedYearlySgdCents();
        };
    }

    /**
     * Áp discount: amount * (1 - discount/100).
     * WHY round HALF_DOWN? Tránh charge user nhiều hơn quảng cáo — banker-friendly.
     */
    private long applyDiscount(long amount) {
        if (amount == 0 || discountPercent == null || discountPercent.signum() == 0) return amount;
        BigDecimal multiplier = BigDecimal.ONE.subtract(discountPercent.divide(BigDecimal.valueOf(100)));
        return BigDecimal.valueOf(amount).multiply(multiplier).longValue();
    }

    // ──────────────── Yearly pricing ────────────────

    /**
     * Tổng giá YEARLY (đã apply cả promo + yearly structural discount).
     *
     * Formula: monthly × 12 × (1 - promoDiscount/100) × (1 - yearlyDiscount/100)
     *
     * WHY apply 2 discount lần lượt thay vì cộng %?
     * -> Multiplicative compose chuẩn (giảm 30% + 17% ≠ giảm 47%).
     *    monthly=3M, promo=30%, yearlySave=16.67%
     *    yearly = 3M × 12 × 0.7 × 0.8333 = 21M (đúng business intent)
     */
    public long discountedYearlyVnd() {
        if (yearlyPriceVnd != null && yearlyPriceVnd > 0) return applyDiscount(yearlyPriceVnd);
        return computeYearly(basePriceVnd);
    }

    public long discountedYearlySgdCents() {
        if (yearlyPriceSgdCents != null && yearlyPriceSgdCents > 0) return applyDiscount(yearlyPriceSgdCents);
        return computeYearly(basePriceSgdCents);
    }

    public long discountedYearlyEurCents() {
        if (yearlyPriceEurCents != null && yearlyPriceEurCents > 0) return applyDiscount(yearlyPriceEurCents);
        return computeYearly(basePriceEurCents);
    }

    /**
     * % tổng tiết kiệm so với mua 12 tháng monthly liên tiếp.
     * Dùng để display badge "Save X%" trên UI.
     *
     * WHY tính từ giá thực thay vì trả thẳng yearlyDiscountPercent?
     * -> Khi set yearlyPrice* explicit, % cấu trúc không còn là source of truth.
     *    Suy ngược từ (1 - yearly/(monthly×12)) đúng cho CẢ 2 mode (explicit + %).
     *    Round về int cho badge gọn.
     */
    public int totalYearlySavingsPercent() {
        long yr = discountedYearlyVnd();
        long mo = discountedBaseVnd();
        if (mo == 0 || yr == 0) {
            yr = discountedYearlySgdCents();
            mo = discountedBaseSgdCents();
        }
        long full = mo * 12;
        if (full <= 0 || yr <= 0) return 0;
        return (int) Math.round((1.0 - (double) yr / full) * 100);
    }

    private long computeYearly(long monthlyAmount) {
        if (monthlyAmount == 0) return 0;
        return toYearly(applyDiscount(monthlyAmount));
    }

    /**
     * Quy đổi 1 khoản giá THÁNG (đã trừ promo) sang giá NĂM: ×12 rồi áp
     * yearlyDiscountPercent.
     *
     * WHY public + nhận đầu vào ĐÃ trừ promo?
     * -> Dùng chung cho 2 nơi: (1) computeYearly (base plan) và (2) top-up
     *    Partner slot. Cả hai cùng công thức yearly để slot mua thêm không bị
     *    lệch giá so với mua kèm gói. Input đã-trừ-promo vì caller top-up cầm sẵn
     *    discountedExtraPartner* (đã promo), tránh trừ promo 2 lần.
     */
    public long toYearly(long discountedMonthlyAmount) {
        if (discountedMonthlyAmount == 0) return 0;
        BigDecimal yearlyMul = yearlyDiscountPercent == null
                ? BigDecimal.ONE
                : BigDecimal.ONE.subtract(yearlyDiscountPercent.divide(BigDecimal.valueOf(100)));
        return BigDecimal.valueOf(discountedMonthlyAmount)
                .multiply(BigDecimal.valueOf(12))
                .multiply(yearlyMul)
                .longValue();
    }
}
