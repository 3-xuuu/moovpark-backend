package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Phụ huynh XIN nạp thêm buổi vào thẻ Session Pass — tạo request PENDING chờ
 * staff duyệt, KHÔNG trả tiền ngay (docs/TUITION_PLAN.md Pha 3).
 *
 * @param parentId          phụ huynh đang thao tác — guard đối chiếu với token
 * @param requestedSessions số buổi muốn xin. Trần 100 để một lần bấm nhầm
 *                          không tạo ra một yêu cầu khổng lồ; staff vẫn nạp
 *                          tay số lớn hơn qua {@code topUpSessions}. Con số
 *                          này chỉ để tham khảo — staff chốt số buổi thật lúc
 *                          duyệt, có thể khác
 */
public record AppMoovPassTopUpRequest(
        @NotNull(message = "parentId is required") Integer parentId,
        @NotNull(message = "requestedSessions is required")
        @Min(value = 1, message = "Number of sessions must be greater than 0")
        @Max(value = 100, message = "Maximum 100 sessions per top-up")
        Integer requestedSessions
) {}
