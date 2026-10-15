package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class GuaranteeRequests {
    private GuaranteeRequests() {}

    /** Kết quả đầu ra do trung tâm ghi: đạt hay không, kèm ghi chú và đường dẫn chứng từ (vd. bảng điểm IELTS). */
    public record OutcomeRequest(@NotNull Boolean achieved, @Size(max = 500) String note, @Size(max = 500) String evidenceUrl) {}

    /** Dùng quyền học lại: xếp học viên vào lớp {@code classId} không thu tiền. */
    public record RedeemRequest(@NotNull Integer classId) {}
}
