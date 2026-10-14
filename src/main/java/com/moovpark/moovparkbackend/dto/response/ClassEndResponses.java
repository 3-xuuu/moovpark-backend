package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CompletionResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ClassEndResponses {
    private ClassEndResponses() {}

    /**
     * Một học viên trong đợt rà soát. {@code suggested} là kết quả theo policy; {@code result} là kết quả đã chốt
     * (null nếu chưa chốt). {@code attendancePct} null khi lớp chưa có buổi nào tính được.
     */
    public record StudentEndRow(Integer studentId, String studentName, int attended, int excused, int held,
                                Double attendancePct, boolean meetsAttendance, CompletionResult suggested,
                                CompletionResult result, LocalDateTime completedAt, boolean overridden) {}

    public record EndReview(Integer classId, String className, LocalDate endDate, boolean ended, boolean classClosed,
                            String status, LocalDateTime openedAt, LocalDateTime completedAt, int minAttendancePct,
                            int heldSessions, List<StudentEndRow> students, List<ChecklistItem> checklist) {}

    /** Một mục checklist cuối khoá suy từ dữ liệu: RESULTS_CONFIRMED | CERTIFICATES_ISSUED | RENEWAL_OFFERED | PARENT_MEETING. */
    public record ChecklistItem(String key, boolean done) {}

    /** Một dòng trong danh sách lớp đã kết thúc cần xử lý. */
    public record PendingEnd(Integer classId, String className, LocalDate endDate, String status, LocalDateTime openedAt,
                             int activeStudents) {}

    public record CompleteResult(Integer classId, int completed, int notCompleted, int overridden) {}
}
