package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public class PayrollRequests {

    private PayrollRequests() {}

    /** Ký/điều chỉnh hợp đồng lương cứng của một staff. */
    public record SetCompensationRequest(
            @NotNull Integer staffId,
            @NotNull @Positive BigDecimal baseAmount,
            /** Ngày bắt đầu áp dụng; mặc định hôm nay nếu null. */
            String effectiveFrom,
            String note
    ) {}

    /** Tạo kỳ lương tháng (generate BASE cho toàn bộ staff đang active). */
    public record GeneratePeriodRequest(
            @NotBlank String period // yyyy-MM
    ) {}

    /** Thêm 1 dòng lương (phụ cấp/thưởng/trừ/điều chỉnh) — nhập tay. */
    public record AddItemRequest(
            @NotNull Integer staffId,
            @NotNull PayrollItemType itemType,
            @NotNull BigDecimal amount,
            String label,
            String note
    ) {}

    public record BranchProposalRequest(
            @NotNull Integer staffId,
            @NotBlank String period,
            @NotNull PayrollItemType itemType,
            @NotNull @Positive BigDecimal amount,
            String label,
            String note
    ) {}
}
