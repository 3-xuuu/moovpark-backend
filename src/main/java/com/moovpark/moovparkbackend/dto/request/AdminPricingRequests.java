package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Request DTOs cho Admin Pricing module.
 *
 * WHY tách file riêng (không gộp vào SubscriptionRequests)?
 * -> Endpoint user-facing (subscription upgrade) vs admin-facing (pricing CRUD)
 *    có security context khác hẳn. Tách giúp dev đọc code biết ngay đây là
 *    admin domain — tránh nhầm lẫn permission scope.
 */
public class AdminPricingRequests {

    /**
     * Create new pricing version cho 1 plan.
     *
     * WHY autoCloseCurrent default true?
     * -> Use case phổ biến nhất: admin "đổi giá" = đóng row cũ + tạo row mới.
     *    Set false khi muốn schedule promo CHỒNG LẤN giá gốc (e.g., Black Friday
     *    overlap với giá thường, hết promo về giá thường tự động) — case này
     *    admin tự set validTo cho promo row.
     *
     * WHY validFrom nullable?
     * -> Null = áp dụng ngay (now). Specific datetime = schedule trước.
     */
    public record CreatePricingRequest(
            @PositiveOrZero(message = "basePriceVnd phải >= 0")
            long basePriceVnd,

            @PositiveOrZero(message = "basePriceSgdCents phải >= 0")
            long basePriceSgdCents,

            /** Giá EUR cho khách Eurozone — song song basePriceSgdCents (USD). Từ 2026-09-05. */
            @PositiveOrZero(message = "basePriceEurCents phải >= 0")
            long basePriceEurCents,

            @PositiveOrZero
            long extraPartnerPriceVnd,

            @PositiveOrZero
            long extraPartnerPriceSgdCents,

            @PositiveOrZero
            long extraPartnerPriceEurCents,

            /** Giá 1 block 500 HS mua thêm (LIST, trước promo). 0 = gói không bán block HS. */
            @PositiveOrZero
            long studentBlockPriceVnd,

            @PositiveOrZero
            long studentBlockPriceSgdCents,

            @PositiveOrZero
            long studentBlockPriceEurCents,

            @DecimalMin(value = "0.00", message = "discountPercent phải >= 0")
            @DecimalMax(value = "100.00", message = "discountPercent phải <= 100")
            BigDecimal discountPercent,

            /**
             * % tiết kiệm khi mua YEARLY thay vì 12 tháng monthly. Default 16.67
             * (10/12 — giữ behavior cũ).
             * WHY tách khỏi discountPercent?
             *   discountPercent = promo (áp cả monthly + yearly).
             *   yearlyDiscountPercent = structural (chỉ áp khi mua yearly).
             */
            @DecimalMin(value = "0.00", message = "yearlyDiscountPercent phải >= 0")
            @DecimalMax(value = "100.00", message = "yearlyDiscountPercent phải <= 100")
            BigDecimal yearlyDiscountPercent,

            /**
             * Giá năm LIST explicit (tổng 12 tháng, TRƯỚC promo). null/0 = suy theo
             * yearlyDiscountPercent (% cấu trúc). Set > 0 = niêm yết giá năm chốt
             * (số tròn), discountedYearly() vẫn áp promo discountPercent lên nó.
             */
            @PositiveOrZero(message = "yearlyPriceVnd phải >= 0")
            Long yearlyPriceVnd,

            @PositiveOrZero(message = "yearlyPriceSgdCents phải >= 0")
            Long yearlyPriceSgdCents,

            @PositiveOrZero(message = "yearlyPriceEurCents phải >= 0")
            Long yearlyPriceEurCents,

            LocalDateTime validFrom,
            LocalDateTime validTo,

            @Size(max = 255)
            String note,

            // WHY default true (qua effective() helper)?
            // -> Mặc định auto-close row active cũ → đơn giản cho admin: "đổi giá xong".
            //    Edge case schedule promo overlap → explicit false.
            Boolean autoCloseCurrent
    ) {
        public boolean effectiveAutoClose() {
            return autoCloseCurrent == null || autoCloseCurrent;
        }
        public BigDecimal effectiveDiscount() {
            return discountPercent != null ? discountPercent : BigDecimal.ZERO;
        }
        public BigDecimal effectiveYearlyDiscount() {
            // Default 16.67% (= 10/12) khớp behavior cũ của BillingPeriod.YEARLY.
            return yearlyDiscountPercent != null
                    ? yearlyDiscountPercent
                    : new BigDecimal("16.67");
        }
    }

    /** Update metadata của plan (KHÔNG đụng pricing). */
    public record UpdatePlanRequest(
            @Size(max = 100)
            String displayName,
            @Min(1)
            Integer minPartners,
            Boolean isPurchasable,
            Boolean isActive,
            Integer sortOrder,
            /**
             * Features list — null = giu nguyen, [] = xoa het, [...] = replace toan bo.
             * KHONG ho tro append/remove partial — admin gui ca array moi (don gian,
             * tranh race condition tu 2 admin edit cung luc).
             */
            java.util.List<String> features
    ) {}
}
