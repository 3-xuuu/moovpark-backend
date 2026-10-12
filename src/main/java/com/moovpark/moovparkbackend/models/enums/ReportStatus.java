package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời phiếu kỳ (docs/HOC_BA_DIEN_TU_PLAN.md §3.2).
 *
 * <p>DRAFT → SUBMITTED → (duyệt từng bước) → APPROVED; người duyệt trả lại → RETURNED → giáo viên sửa, nộp lại. Phiếu
 * APPROVED mở đính chính → RETURNED (bản đã phát hành vẫn hiển thị cho tới khi bản mới được duyệt). Khoá là trạng thái
 * của KỲ ({@link PeriodStatus#LOCKED}), không phải của phiếu.</p>
 */
public enum ReportStatus {
    DRAFT,
    SUBMITTED,
    RETURNED,
    APPROVED;

    /** Chỉ DRAFT / RETURNED sửa được nội dung. */
    public boolean isEditable() {
        return this == DRAFT || this == RETURNED;
    }
}
