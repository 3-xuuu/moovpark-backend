package com.moovpark.moovparkbackend.assessment;

import java.util.Set;

/**
 * Nguồn dữ liệu hệ thống cho mục {@code AUTO} của khung đánh giá (docs/HOC_BA_DIEN_TU_PLAN.md §3.5c). Giá trị tính trong kỳ của
 * lớp, từ sổ điểm danh.
 */
public final class AutoSources {

    private AutoSources() {}

    /** Tỉ lệ có mặt (có mặt + đi muộn) trên số buổi có mặt hoặc vắng, tính %. Nghỉ có phép không tính vào mẫu số. */
    public static final String ATTENDANCE_PRESENT_PCT = "attendance.present_pct";
    public static final String ATTENDANCE_PRESENT_COUNT = "attendance.present_count";
    public static final String ATTENDANCE_ABSENT_COUNT = "attendance.absent_count";
    public static final String ATTENDANCE_EXCUSED_COUNT = "attendance.excused_count";
    /** Tổng số buổi đã điểm danh. */
    public static final String ATTENDANCE_SESSIONS_COUNT = "attendance.sessions_count";

    public static final Set<String> ALL = Set.of(ATTENDANCE_PRESENT_PCT, ATTENDANCE_PRESENT_COUNT, ATTENDANCE_ABSENT_COUNT,
            ATTENDANCE_EXCUSED_COUNT, ATTENDANCE_SESSIONS_COUNT);
}
