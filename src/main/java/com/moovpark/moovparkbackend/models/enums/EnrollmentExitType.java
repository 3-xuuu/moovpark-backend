package com.moovpark.moovparkbackend.models.enums;

/** Vì sao một ghi danh kết thúc giữa chừng ({@code enrollment_exits.exit_type}, V52). */
public enum EnrollmentExitType {
    /** Học viên hoặc nhân viên chủ động cho rút. */
    WITHDRAWN,
    /** Trung tâm huỷ lớp / không mở được lớp: học viên được tín dụng toàn bộ buổi chưa học (làm ở đợt sau). */
    CENTER_CANCELLED
}
