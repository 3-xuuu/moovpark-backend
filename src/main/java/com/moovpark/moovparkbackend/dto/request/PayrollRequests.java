package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPayType;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;

public class PayrollRequests {

    private PayrollRequests() {}

    /**
     * Ký/điều chỉnh hợp đồng lương cứng của một chủ thể (nhân sự hoặc giáo viên).
     *
     * <p>{@code subjectType} null = STAFF: giữ nguyên hợp đồng API cũ cho client
     * đã phát hành, không bắt sửa mới đồng loạt.</p>
     */
    public record SetCompensationRequest(
            @NotNull Integer staffId,
            PayrollSubjectType subjectType,
            @NotNull @Positive BigDecimal baseAmount,
            /** null = MONTHLY. PER_SESSION chỉ cho giáo viên: baseAmount = đơn giá/buổi. */
            PayrollPayType payType,
            /** Ngày bắt đầu áp dụng; mặc định hôm nay nếu null. */
            String effectiveFrom,
            String note,
            /** Phụ cấp/khấu trừ cố định sinh tự động mỗi kỳ. null/rỗng = không có. */
            List<AllowanceLine> allowances
    ) {}

    /** Một dòng phụ cấp (ALLOWANCE) hoặc khấu trừ (DEDUCTION) cố định gắn hợp đồng. */
    public record AllowanceLine(
            @NotNull PayrollItemType itemType,
            @NotBlank String label,
            @NotNull @Positive BigDecimal amount
    ) {}

    /** Quy tắc khấu trừ % lương cứng (tạo/sửa). appliesTo: STAFF | TEACHER | ALL. */
    public record DeductionRuleRequest(
            @NotBlank String label,
            @NotNull BigDecimal percent,
            BigDecimal capAmount,
            String appliesTo,
            Boolean active
    ) {}

    /** Ghi nhận đã chuyển tiền cho 1 người trong kỳ APPROVED. */
    public record PayoutRequest(
            @NotNull Integer staffId,
            PayrollSubjectType subjectType,
            String note
    ) {}

    /** Sửa 1 dòng nhập tay khi kỳ còn DRAFT. Trường null = giữ nguyên. */
    public record UpdateItemRequest(
            BigDecimal amount,
            String label,
            String note
    ) {}

    /** Ghi nhận số giờ/ngày/tuần thực tế cho BASE part-time trong kỳ DRAFT. */
    public record SetWorkUnitsRequest(
            @NotNull Integer staffId,
            PayrollSubjectType subjectType,
            @NotNull @PositiveOrZero BigDecimal workUnits
    ) {}

    /** Tạo kỳ lương tháng (generate BASE cho toàn bộ staff đang active). */
    public record GeneratePeriodRequest(
            @NotBlank String period // yyyy-MM
    ) {}

    /** Thêm 1 dòng lương (phụ cấp/thưởng/trừ/điều chỉnh) — nhập tay. */
    public record AddItemRequest(
            @NotNull Integer staffId,
            /** null = STAFF — xem SetCompensationRequest. */
            PayrollSubjectType subjectType,
            @NotNull PayrollItemType itemType,
            @NotNull BigDecimal amount,
            String label,
            String note
    ) {}

    /** Đặt % hoa hồng tái tục cho cả cây tenant. 0 = tắt. */
    public record SetRenewalCommissionRequest(
            @NotNull BigDecimal percent
    ) {}

    /** Xin nhận trước; {@code amount} null = toàn bộ phần còn xin được. */
    public record AdvanceRequest(BigDecimal amount) {}

    /** Trung tâm ghi nhận đã chuyển khoản hoặc từ chối; ghi chú tuỳ chọn (mã giao dịch, lý do). */
    public record AdvanceDecisionRequest(@jakarta.validation.constraints.Size(max = 500) String note) {}
}
