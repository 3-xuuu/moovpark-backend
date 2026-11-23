package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Request DTOs cho Admin Royalty module (SYSTEM_ADMIN). Mirror AdminAffiliateRequests. */
public class AdminRoyaltyRequests {

    /** Tạo % phí nền tảng mới — APPEND-ONLY. partnerId null = quy tắc mặc định. */
    public record CreateFeeRuleRequest(
            Integer partnerId,

            @NotNull @DecimalMin(value = "0", message = "feePercent must be >= 0")
            @DecimalMax(value = "100", message = "feePercent must be <= 100")
            BigDecimal feePercent,

            LocalDateTime validFrom,
            LocalDateTime validTo,
            String note,

            /** true (mặc định) = tự đóng rule cũ cùng scope (partnerId) đang active. */
            Boolean autoClose
    ) {
        public boolean effectiveAutoClose() {
            return autoClose == null || autoClose;
        }
    }

    public record GetOrCreatePeriodRequest(
            @NotNull Integer partnerId,
            @NotBlank @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "period must be in YYYY-MM format")
            String period
    ) {}

    public record AddAdjustmentRequest(
            @NotNull Long amount,
            @NotBlank String reason
    ) {}

    public record ReopenPeriodRequest(
            // WHY không @NotBlank: để RoyaltyService trả mã ROYALTY_REOPEN_REASON_REQUIRED rõ nghĩa;
            // @NotBlank sẽ chặn trước bằng lỗi validation chung và client không phân biệt được.
            @jakarta.validation.constraints.Size(max = 500) String reason
    ) {}

    public record CollectPeriodRequest(
            @NotBlank String proofUrl
    ) {}
}
