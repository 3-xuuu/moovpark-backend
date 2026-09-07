package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Phụ huynh tự nạp thêm buổi vào thẻ Session Pass (docs/TUITION_PLAN.md Pha 3).
 *
 * <p><b>WHY chỉ nhận số buổi, KHÔNG nhận số tiền?</b> Cùng nguyên tắc đã áp ở
 * {@code AppTuitionChargeController}: số tiền luôn do server nhân từ đơn giá trong
 * bảng giá của trung tâm. Nhận số tiền từ client là mở đường mua 10 buổi giá 1 đồng.</p>
 *
 * @param parentId          phụ huynh đang thao tác — guard đối chiếu với token
 * @param additionalSessions số buổi muốn mua thêm. Trần 100 để một lần bấm nhầm
 *                          không tạo ra hoá đơn khổng lồ; staff vẫn nạp tay được
 *                          số lớn hơn qua màn quản trị
 */
public record AppMoovPassTopUpRequest(
        @NotNull(message = "parentId is required") Integer parentId,
        @NotNull(message = "additionalSessions is required")
        @Min(value = 1, message = "Số buổi phải lớn hơn 0")
        @Max(value = 100, message = "Tối đa 100 buổi mỗi lần")
        Integer additionalSessions
) {}
