package com.moovpark.moovparkbackend.models.enums;

/**
 * Trang thai phan cong (vi du: TeacherZoneAssignment).
 *
 * WHY khong dung boolean isActive?
 * -> Tuong lai co the mo rong: PENDING (cho zone admin xac nhan), SUSPENDED
 *    (vi pham tam ngung). Enum extensible hon boolean.
 */
public enum AssignmentStatus {
    /** Dang day o zone nay. */
    ACTIVE,
    /** Da bo gan nhung giu record cho audit + co the kich hoat lai. */
    INACTIVE
}
