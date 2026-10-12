package com.moovpark.moovparkbackend.models.enums;

/** Khi nào phụ huynh thấy phiếu đã duyệt (docs/HOC_BA_DIEN_TU_PLAN.md §3.7g). */
public enum ReleaseMode {
    /** Duyệt bước cuối xong là phụ huynh thấy. */
    ON_APPROVE,
    /** Tới ngày công bố chung của kỳ ({@code academic_periods.release_at}). */
    SCHEDULED_DATE,
    /** Quản lý bấm công bố cho cả kỳ. */
    MANUAL_BULK
}
