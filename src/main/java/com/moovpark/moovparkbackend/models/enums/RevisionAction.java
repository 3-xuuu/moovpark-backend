package com.moovpark.moovparkbackend.models.enums;

/** Hành động ghi vào nhật ký revision của phiếu kỳ (docs/HOC_BA_DIEN_TU_PLAN.md §3.3 luật 3). */
public enum RevisionAction {
    SUBMIT,
    /** Duyệt một bước trung gian. */
    APPROVE_STEP,
    /** Duyệt bước cuối: revision này là bản chụp đã phát hành. */
    APPROVE,
    RETURN,
    /** Mở đính chính phiếu đã duyệt. */
    REOPEN,
    /** Công bố hàng loạt (MANUAL_BULK). */
    RELEASE
}
