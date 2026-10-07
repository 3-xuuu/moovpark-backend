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

    /** Lớp đóng trong số ngày này vẫn hiện — đó là lúc sales gọi tái ghi danh và đã có câu trả lời khảo sát. */
    int CLOSED_LOOKBACK_DAYS = 14;

    /** {@code closed} = lớp đã đóng trong 14 ngày gần đây (lúc khảo sát cuối khóa có câu trả lời). */
    record EndingClass(Integer classId, String className, Integer branchId, Integer courseId, String courseTitle,
                       int remainingSessions, LocalDate lastSessionDate, boolean closed, List<StudentRenewal> students) {}

    /**
     * {@code continueIntent}: câu trả lời khảo sát cuối khóa của phụ huynh cho lớp này (YES | MAYBE | NO),
     * null khi chưa có. {@code surveyStatus}: PENDING | ANSWERED | EXPIRED | null (chưa gửi).
     */
    record StudentRenewal(Integer studentId, String studentName, Integer age, boolean missingBirthDate,
                          List<CourseSuggestion> suggestions, String continueIntent, String surveyStatus) {}

    record CourseSuggestion(Integer courseId, String title, String level, boolean nextCourse,
                            List<String> reasons) {}
}
