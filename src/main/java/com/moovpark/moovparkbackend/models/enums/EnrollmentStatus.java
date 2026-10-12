package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái ghi danh của một học viên trong một lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §3.4).
 *
 * <p>Chỉ hai giá trị có code xử lý hiện nay. Hoàn thành / bảo lưu / chuyển lớp được thêm cùng đợt có code dùng chúng
 * (migration mở rộng CHECK {@code ck_student_classes_status} và biểu thức cột tính {@code is_withdrawn}).</p>
 */
public enum EnrollmentStatus {
    /** Đang học. */
    ACTIVE,
    /** Bảo lưu: tạm rời lớp, còn quyền quay lại. Nhả chỗ như đã rút nhưng buổi còn lại được giữ (V51). */
    FROZEN,
    /** Đã rút / bị huỷ đơn. Dòng được giữ làm lịch sử và mở lại khi học viên vào lại lớp. */
    WITHDRAWN
}
