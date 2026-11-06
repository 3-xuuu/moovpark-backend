package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Yêu cầu ghi của Account / Deal (Phase B). Tách file riêng khỏi {@link CrmRequests} cho đỡ phình. */
public final class CrmAccountRequests {

    private CrmAccountRequests() {
    }

    /**
     * Tạo deal mới cho một trung tâm. Tiền tệ không nhận từ client: suy từ nước của trung tâm để không có deal VN tính
     * USD hay ngược lại.
     */
    public record CreateDeal(
            Integer primaryContactId,
            Integer ownerUserId,
            @DecimalMin("0") @DecimalMax("999999999999.99") BigDecimal value,
            LocalDate expectedCloseOn,
            /** NEW (khách mới) hoặc RENEWAL (gia hạn). Trống: RENEWAL nếu trung tâm từng có deal WON, không thì NEW. */
            @jakarta.validation.constraints.Pattern(regexp = "NEW|RENEWAL") String dealKind) {}

    public record ChangeDealStage(
            @NotNull CrmStage stage,
            /** Bắt buộc khi stage = LOST: mã ổn định (PRICE, COMPETITOR, NO_BUDGET, NO_RESPONSE, NOT_A_FIT, OTHER). */
            @Size(max = 40) String lostReasonCode,
            @Size(max = 500) String lostNote,
            /** Tuỳ chọn: giai đoạn client đang thấy; khác giai đoạn hiện tại thì 409 CRM_CONFLICT. */
            CrmStage expectedStage,
            /** Chỉ có nghĩa khi stage = WON: giá trị thực chốt, ghi đè giá trị dự kiến của deal. */
            @DecimalMin("0") @DecimalMax("999999999999.99") BigDecimal wonValue) {
        public ChangeDealStage(CrmStage stage, String lostReasonCode, String lostNote, CrmStage expectedStage) {
            this(stage, lostReasonCode, lostNote, expectedStage, null);
        }
    }

    public record UpdateDeal(
            @DecimalMin("0") @DecimalMax("999999999999.99") BigDecimal value,
            LocalDate expectedCloseOn,
            /** Đặt true để xoá ngày dự kiến chốt (vì null trong JSON cũng là "không gửi"). */
            boolean clearExpectedCloseOn) {}

    public record ChangeLifecycle(@NotNull CrmLifecycle lifecycle) {}
}
