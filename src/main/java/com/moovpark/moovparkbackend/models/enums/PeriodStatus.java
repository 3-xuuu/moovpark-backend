package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái của một kỳ học (docs/HOC_BA_DIEN_TU_PLAN.md §3.2, §3.3 luật 6).
 *
 * <p>WHY khoá là trạng thái của KỲ chứ không của từng phiếu: lưu ở hai nơi sẽ lệch nhau. Kỳ {@link #LOCKED} chặn mọi
 * thay đổi của phiếu thuộc kỳ ở tầng service, không chỉ ở giao diện.</p>
 */
public enum PeriodStatus {
    /** Kỳ đang diễn ra; chưa chấm. */
    OPEN,
    /** Đang chấm / duyệt phiếu. */
    GRADING,
    /** Đã khoá sổ: không tạo, không sửa, không chuyển trạng thái phiếu. Mở khoá chỉ chủ trung tâm, có lý do. */
    LOCKED
}
