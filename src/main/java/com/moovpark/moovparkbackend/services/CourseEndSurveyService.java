package com.moovpark.moovparkbackend.services;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Khảo sát cuối khóa (AI_INSIGHTS_PROPOSAL §4.3, §6.2 mục 6): 3 câu ngắn gửi phụ huynh khi lớp
 * đóng, để phân tích hài lòng có đủ dữ liệu ngay cả khi phụ huynh ít viết review tự nguyện.
 */
public interface CourseEndSurveyService {

    /** Tạo khảo sát cho lớp đóng trong {@code lookbackDays} ngày và hết hạn khảo sát quá hạn. Trả số khảo sát mới. */
    int sendForRecentlyClosedClasses(LocalDateTime now);

    List<PendingSurvey> pendingForParent(Integer parentId, LocalDateTime now);

    PendingSurvey answer(Integer surveyId, Integer parentId, Answer answer, LocalDateTime now);

    record PendingSurvey(Integer id, Integer classId, String className, Integer studentId, String studentName,
                         LocalDateTime sentAt, LocalDateTime expiresAt) {}

    /** {@code continueIntent}: YES | MAYBE | NO. */
    record Answer(Integer overallRating, Integer teacherRating, String continueIntent, String comment) {}
}
