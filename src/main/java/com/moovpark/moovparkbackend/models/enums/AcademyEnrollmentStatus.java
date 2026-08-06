package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái ghi danh.
 *
 * <p>WHY chỉ 2 giá trị: người học không "rớt" khoá nào — hoặc đang học, hoặc đã
 * hoàn thành. Trạng thái quiz pass/fail nằm ở {@code academy_quiz_attempts}
 * (Phase 4), không leo lên enrollment.</p>
 */
public enum AcademyEnrollmentStatus {
    IN_PROGRESS,
    COMPLETED
}
