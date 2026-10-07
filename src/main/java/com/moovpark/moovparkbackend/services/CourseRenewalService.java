package com.moovpark.moovparkbackend.services;

import java.time.LocalDate;
import java.util.List;

/**
 * AI_INSIGHTS_PROPOSAL §3 — gợi ý khóa học tiếp cho lớp sắp kết thúc (tái ghi danh).
 * Tất định hoàn toàn: không gọi AI, không trừ credit.
 */
public interface CourseRenewalService {

    /** Lớp còn ≤ {@code maxRemainingSessions} buổi; mỗi học viên kèm tối đa 3 khóa gợi ý. */
    List<EndingClass> endingClasses(Integer rootTenantId, Integer branchId, LocalDate today);

    record EndingClass(Integer classId, String className, Integer branchId, Integer courseId, String courseTitle,
                       int remainingSessions, LocalDate lastSessionDate, List<StudentRenewal> students) {}

    record StudentRenewal(Integer studentId, String studentName, Integer age, boolean missingBirthDate,
                          List<CourseSuggestion> suggestions) {}

    record CourseSuggestion(Integer courseId, String title, String level, boolean nextCourse,
                            List<String> reasons) {}
}
