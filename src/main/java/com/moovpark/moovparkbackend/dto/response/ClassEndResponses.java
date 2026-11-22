package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CompletionResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ClassEndResponses {
    private ClassEndResponses() {}

    /**
     * Một học viên trong đợt rà soát. {@code suggested} là kết quả theo policy; {@code result} là kết quả đã chốt
     * (null nếu chưa chốt). {@code attendancePct} null khi lớp chưa có buổi nào tính được. {@code finalReportStatus} là trạng thái
     * phiếu kỳ ở kỳ cuối của lớp (null = chưa có phiếu), {@code classificationLevel} là mức xếp loại đầu tiên trên phiếu đó;
     * {@code meetsAssessment} = đạt yêu cầu phiếu / xếp loại của policy (luôn true khi policy không đòi).
     * {@code promote}: đề xuất lên level từ phiếu kỳ cuối ĐÃ DUYỆT — true khi mức xếp loại có cờ {@code promote}, false khi khung có
     * cờ này mà học viên không đạt mức nào có cờ, null khi khung không dùng cờ {@code promote} hoặc chưa có phiếu duyệt.
     * Các tiêu chí completion trên từng dòng lấy từ điều khoản đã ký của học viên.
     */
    public record StudentEndRow(Integer studentId, String studentName, int attended, int excused, int held,
                                Double attendancePct, boolean meetsAttendance, CompletionResult suggested,
                                CompletionResult result, LocalDateTime completedAt, boolean overridden,
                                String finalReportStatus, String classificationLevel, boolean meetsAssessment,
                                Boolean promote, int minAttendancePct, boolean requireFinalReport,
                                List<String> requiredClassificationCodes) {}

    /** Tiêu chí cấp lớp là chính sách hiện hành để tham khảo; tiêu chí thực tế nằm trên từng {@link StudentEndRow}. */
    public record EndReview(Integer classId, String className, LocalDate endDate, boolean ended, boolean classClosed,
                            String status, LocalDateTime openedAt, LocalDateTime completedAt, int minAttendancePct,
                            int heldSessions, List<StudentEndRow> students, List<ChecklistItem> checklist,
                            boolean requireFinalReport, List<String> requiredClassificationCodes,
                            /** TC-B-06: past sessions with no attendance row, shown before the class is completed. */
                            List<Integer> missingSessionIds, List<String> warnings) {}

    /**
     * Một mục checklist cuối khoá suy từ dữ liệu: RESULTS_CONFIRMED | CERTIFICATES_ISSUED | RENEWAL_OFFERED | PARENT_MEETING |
     * FINAL_REPORTS (mọi học viên đã có phiếu kỳ cuối được duyệt).
     */
    public record ChecklistItem(String key, boolean done) {}

    /** Một dòng trong danh sách lớp đã kết thúc cần xử lý. */
    public record PendingEnd(Integer classId, String className, LocalDate endDate, String status, LocalDateTime openedAt,
                             int activeStudents) {}

    /**
     * Result of closing a course. {@code missingSessionIds} lists past sessions that still
     * have no attendance row at all, and {@code warnings} is a small machine-readable list
     * (currently {@code UNATTENDED_SESSIONS}) so the UI can explain why they matter.
     */
    public record CompleteResult(Integer classId, int completed, int notCompleted, int overridden,
                                 List<Integer> missingSessionIds, List<String> warnings) {}
}
