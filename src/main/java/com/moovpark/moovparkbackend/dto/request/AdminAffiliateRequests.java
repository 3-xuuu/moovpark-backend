package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Request DTOs cho Admin Affiliate module (SYSTEM_ADMIN). Mirror pattern của
 * AdminPricingRequests (append-only rule) + PromoRequests (CRUD account).
 */
public class AdminAffiliateRequests {

    /** Tạo tỷ lệ hoa hồng mới — APPEND-ONLY, xem AffiliateRule. */
    public record CreateRuleRequest(
            @NotNull AffiliateProductLine productLine,

            @NotNull @DecimalMin(value = "0.01", message = "commissionPercent phải > 0")
            @DecimalMax(value = "100", message = "commissionPercent phải <= 100")
            BigDecimal commissionPercent,

            /** NULL = trọn đời hợp đồng (chỉ có ý nghĩa với MOOVOS_FRANCHISE). */
            @Min(value = 0, message = "recurringMonths phải >= 0")
            Integer recurringMonths,

            LocalDateTime validFrom,
            LocalDateTime validTo,
            String note,

            /** true (mặc định) = tự đóng rule cũ cùng productLine đang active. */
            Boolean autoClose
    ) {
        public boolean effectiveAutoClose() {
            return autoClose == null || autoClose;
        }
    }

    public record CreateAccountRequest(
            @NotNull AffiliateReferrerType referrerType,

            /** NULL chỉ hợp lệ khi referrerType=STANDALONE. */
            Integer referrerRefId,

            @NotBlank String displayName,
            String email,
            String phone,
            String bankInfo,
            String taxId,

            /**
             * % giảm giá cho KHÁCH khi dùng mã của KOL này lúc checkout — mức đàm
             * phán riêng, KHÔNG có mức chung (10%/5%/3%...). Null/0 = mã chỉ gắn
             * referral, không giảm giá gì. Không giới hạn trần — admin tự chịu
             * trách nhiệm khi đàm phán.
             */
            @DecimalMin(value = "0", message = "customerDiscountPercent phải >= 0")
            @DecimalMax(value = "100", message = "customerDiscountPercent phải <= 100")
            BigDecimal customerDiscountPercent,

            /**
             * % hoa hồng riêng cho affiliate này — đè mức chung của AffiliateRule.
             * Null/0 = ăn theo rule chung.
             */
            @DecimalMin(value = "0", message = "commissionPercentOverride phải >= 0")
            @DecimalMax(value = "100", message = "commissionPercentOverride phải <= 100")
            BigDecimal commissionPercentOverride
    ) {}

    /** PATCH — null = giữ nguyên. */
    public record UpdateAccountRequest(
            String displayName,
            String email,
            String phone,
            String bankInfo,
            String taxId,
            String status, // ACTIVE | SUSPENDED

            /** PATCH — null = giữ nguyên. Truyền 0 tường minh để TẮT giảm giá. */
            @DecimalMin(value = "0", message = "customerDiscountPercent phải >= 0")
            @DecimalMax(value = "100", message = "customerDiscountPercent phải <= 100")
            BigDecimal customerDiscountPercent,

            /** PATCH — null = giữ nguyên. Truyền 0 tường minh để về lại rule chung. */
            @DecimalMin(value = "0", message = "commissionPercentOverride phải >= 0")
            @DecimalMax(value = "100", message = "commissionPercentOverride phải <= 100")
            BigDecimal commissionPercentOverride
    ) {}

    /** Admin Override — gán tay 1 khách cho affiliate (chốt deal qua điện thoại/Hyper Live). */
    public record AdminAttributeRequest(
            @NotNull AffiliateReferredType referredType,
            @NotNull Integer referredRefId
    ) {}

    /** Từ chối 1 dòng hoa hồng đang HOLD/APPROVED — kèm lý do cho audit. */
    public record RejectCommissionRequest(
            @NotBlank String reason
    ) {}

    /** Từ chối 1 hồ sơ KOL tự đăng ký — lý do được gửi kèm trong mail báo. */
    public record RejectAccountRequest(
            @NotBlank String reason
    ) {}

    /** Gộp mọi commission APPROVED cùng affiliate + currency thành 1 payout DRAFT. */
    public record CreatePayoutRequest(
            @NotNull Long affiliateId,
            @NotBlank String currency,
            String note
    ) {}

    /** Đánh dấu payout đã chi — bắt buộc chứng từ. */
    public record MarkPayoutPaidRequest(
            @NotBlank String proofUrl,
            String note
    ) {}
}
