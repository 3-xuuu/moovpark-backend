package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.PromoDiscountType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Request DTOs cho Promo / voucher code.
 *
 * Gồm 2 nhóm:
 *   • {@link ValidatePromoRequest}  — user check mã trước khi thanh toán (preview).
 *   • {@link CreatePromoRequest} / {@link UpdatePromoRequest} — SYSTEM_ADMIN CRUD.
 */
public class PromoRequests {

    /**
     * User nhập mã + ngữ cảnh đơn để server tính thử mức giảm.
     *
     * WHY gửi đủ planName/billingPeriod/centerCount thay vì chỉ code?
     * -> Server PHẢI tính lại base total y hệt lúc checkout rồi mới áp promo →
     *    preview === checkout. Không tin số tiền do FE gửi (chống tamper).
     */
    public record ValidatePromoRequest(
            @NotBlank(message = "Discount code is required")
            @Size(max = 40)
            String code,

            // UPGRADE: cần planName + billingPeriod (+ centerCount cho Plus).
            String planName,
            BillingPeriod billingPeriod,
            Integer centerCount,

            // "UPGRADE" | "TOP_UP" — null → UPGRADE.
            String purchaseType,
            // TOP_UP: số slot thêm.
            Integer additionalPartners
    ) {
        public String effectivePurchaseType() {
            return purchaseType != null && !purchaseType.isBlank() ? purchaseType : "UPGRADE";
        }
        public BillingPeriod effectiveBillingPeriod() {
            return billingPeriod != null ? billingPeriod : BillingPeriod.MONTHLY;
        }
    }

    /**
     * Tạo mã mới (SYSTEM_ADMIN).
     *
     * WHY KHÔNG validate cross-field (PERCENT cần percentOff, FIXED cần amountOff)
     * tại bean-validation?
     * -> Ràng buộc phụ thuộc discountType → validate ở service (throw BusinessException
     *    message rõ). Bean-validation chỉ lo range từng field độc lập.
     */
    public record CreatePromoRequest(
            @NotBlank(message = "Code is required")
            @Size(max = 40)
            String code,

            @NotNull(message = "discountType is required")
            PromoDiscountType discountType,

            @DecimalMin(value = "0.00") @DecimalMax(value = "100.00")
            BigDecimal percentOff,
            Long maxDiscountVnd,
            Long maxDiscountSgdCents,

            Long amountOffVnd,
            Long amountOffSgdCents,

            Long minOrderVnd,
            Long minOrderSgdCents,

            List<String> applicablePlans,
            List<String> applicablePeriods,
            Boolean appliesToTopup,

            LocalDateTime validFrom,
            LocalDateTime validTo,

            Integer maxRedemptions,

            /**
             * Trần lượt cho MỘT khách (null = không giới hạn). Khác
             * {@link #maxRedemptions} là trần toàn hệ thống — trần đó không ngăn
             * được 1 partner dùng lại mã nhiều lần, nhất là với mã cho phép top-up.
             */
            @Min(value = 1, message = "maxRedemptionsPerPartner must be >= 1")
            Integer maxRedemptionsPerPartner,

            Boolean isActive,

            @Size(max = 255)
            String note
    ) {}

    /**
     * Cập nhật mã (PATCH — null = giữ nguyên).
     *
     * WHY không cho đổi {@code code}? -> Code là khóa user đã dùng / quảng bá.
     * Đổi code = tạo mã mới rõ ràng hơn. Chỉ cho sửa thuộc tính + bật/tắt.
     */
    public record UpdatePromoRequest(
            PromoDiscountType discountType,
            @DecimalMin(value = "0.00") @DecimalMax(value = "100.00")
            BigDecimal percentOff,
            Long maxDiscountVnd,
            Long maxDiscountSgdCents,
            Long amountOffVnd,
            Long amountOffSgdCents,
            Long minOrderVnd,
            Long minOrderSgdCents,
            List<String> applicablePlans,
            List<String> applicablePeriods,
            Boolean appliesToTopup,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            Integer maxRedemptions,
            /** PATCH — null = giữ nguyên. Truyền 0 tường minh để BỎ trần lượt/khách. */
            @Min(value = 0, message = "maxRedemptionsPerPartner must be >= 0")
            Integer maxRedemptionsPerPartner,
            Boolean isActive,
            @Size(max = 255)
            String note
    ) {}
}
