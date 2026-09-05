package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Promo / voucher code.
 */
public class PromoResponses {

    /**
     * Kết quả validate mã (user preview HOẶC server tự áp lúc checkout).
     *
     * WHY trả cả baseAmount + finalAmount thay vì chỉ discountAmount?
     * -> FE hiển thị "gạch giá cũ → giá mới" cần đủ 3 số. Currency để format đúng
     *    VND vs SGD. valid=false + message = lý do từ chối (i18n ở FE/BE catalog).
     */
    public record PromoValidation(
            boolean valid,
            String code,
            String discountType,     // "PERCENT" | "FIXED" — null khi invalid
            long discountAmount,     // đơn vị nhỏ nhất theo currency
            long baseAmount,
            long finalAmount,
            String currency,         // "VND" | "USD" | "EUR" (legacy "SGD" cho invoice cũ)
            String message           // label khi valid, lý do khi invalid
    ) {
        public static PromoValidation invalid(String code, String reason) {
            return new PromoValidation(false, code, null, 0, 0, 0, null, reason);
        }
    }

    /**
     * Full view 1 promo code cho admin list/detail.
     */
    public record PromoCodeView(
            Long id,
            String code,
            String discountType,
            BigDecimal percentOff,
            Long maxDiscountVnd,
            Long maxDiscountSgdCents,
            Long amountOffVnd,
            Long amountOffSgdCents,
            Long minOrderVnd,
            Long minOrderSgdCents,
            List<String> applicablePlans,
            List<String> applicablePeriods,
            boolean appliesToTopup,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            Integer maxRedemptions,
            /** Trần lượt cho MỘT khách (null = ∞) — khác maxRedemptions (toàn hệ thống). */
            Integer maxRedemptionsPerPartner,
            int redeemedCount,
            boolean isActive,
            String note,
            Integer createdByUserId,
            LocalDateTime createdAt,
            /** Tính sẵn cho UI: mã đang dùng được ở thời điểm hiện tại không. */
            boolean live
    ) {}
}
