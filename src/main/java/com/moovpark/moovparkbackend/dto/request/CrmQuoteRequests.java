package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Yêu cầu ghi của báo giá (Phase D).
 *
 * <p>Không có trường đơn giá: sales chỉ chọn gói, chu kỳ, số lượng. Đơn giá lấy từ {@code plan_pricing} đang hiệu lực ở
 * server, nếu không sales tự sửa được giá niêm yết.</p>
 */
public final class CrmQuoteRequests {

    private CrmQuoteRequests() {
    }

    public record QuoteLineInput(
            @NotNull Integer planId,
            @NotNull CrmBillingCycle billingCycle,
            @NotNull @Min(1) @Max(100000) Integer quantity) {}

    public record CreateQuote(
            @NotNull Integer dealId,
            @NotNull @FutureOrPresent LocalDate validUntil,
            /** Chiết khấu trên toàn báo giá, 0-100%. Null = 0. */
            @DecimalMin("0") @DecimalMax("100") BigDecimal discountPct,
            /** Ghi chú in ở chân báo giá; null = không in. */
            @Size(max = 1000) String note,
            /** Idempotency của nút Tạo: gửi lại cùng id trả báo giá cũ, không tiêu thêm số. */
            @Size(max = 100) String clientRequestId,
            @NotEmpty @Size(max = 50) List<@Valid QuoteLineInput> lines) {

        /** Giữ constructor cũ cho caller/test chưa dùng ghi chú/idempotency. */
        public CreateQuote(Integer dealId, LocalDate validUntil, BigDecimal discountPct, List<QuoteLineInput> lines) {
            this(dealId, validUntil, discountPct, null, null, lines);
        }

        public CreateQuote(Integer dealId, LocalDate validUntil, BigDecimal discountPct, String note,
                           List<QuoteLineInput> lines) {
            this(dealId, validUntil, discountPct, note, null, lines);
        }
    }

    /** Sửa báo giá: thay toàn bộ dòng và tính lại tổng. Báo giá đã duyệt sẽ quay về DRAFT. */
    public record UpdateQuote(
            @NotNull @FutureOrPresent LocalDate validUntil,
            @DecimalMin("0") @DecimalMax("100") BigDecimal discountPct,
            @Size(max = 1000) String note,
            /** Revision client đã đọc; lệch thì 409, tránh hai người sửa cùng bản ghi đè nhau. Null = không kiểm. */
            Integer expectedRevision,
            @NotEmpty @Size(max = 50) List<@Valid QuoteLineInput> lines) {

        /** Giữ constructor cũ cho caller/test chưa dùng ghi chú/revision. */
        public UpdateQuote(LocalDate validUntil, BigDecimal discountPct, List<QuoteLineInput> lines) {
            this(validUntil, discountPct, null, null, lines);
        }

        public UpdateQuote(LocalDate validUntil, BigDecimal discountPct, String note, List<QuoteLineInput> lines) {
            this(validUntil, discountPct, note, null, lines);
        }
    }

    public record ApproveQuote(@Size(max = 500) String reason) {}

    public record RejectQuote(@NotBlank @Size(max = 500) String reason) {}

    /** Khách từ chối trên link công khai: lý do không bắt buộc. */
    public record PublicRejectQuote(@Size(max = 500) String reason) {}

    /**
     * Admin đặt/sửa khung chiết khấu. country null = toàn cầu, planId null = mọi gói. Cùng một cặp (country, planId)
     * chỉ có một dòng: gửi lại là sửa, không tạo trùng.
     */
    public record UpsertDiscountPolicy(
            @Size(max = 10) String country,
            Integer planId,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal repMaxPct,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal managerMaxPct) {}
}
