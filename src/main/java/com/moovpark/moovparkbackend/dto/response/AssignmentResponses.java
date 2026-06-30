package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Assignment module.
 */
public class AssignmentResponses {

    /**
     * <b>Derived status</b> (computed in service, not persisted):
     * <ul>
     *   <li>{@code draft}  — {@code assignedAt} is in the future (chưa publish).</li>
     *   <li>{@code done}   — {@code dueAt != null && dueAt < now} (đã hết hạn).</li>
     *   <li>{@code active} — đang nhận submission.</li>
     * </ul>
     *
     * <p><b>WHY derive thay vì thêm column:</b> 100% có thể tính từ
     * {@code assignedAt} + {@code dueAt} — thêm column sẽ thừa và buộc migration.
     * Nếu sau này có state khác (eg. "archived" do teacher chủ động đóng),
     * mới cần persist.</p>
     *
     * <p><b>{@code totalStudents}:</b> số học viên trong lớp (đếm
     * student_classes theo class của classSchedule). Dùng cho UI "X/Y đã nộp".</p>
     */
    /**
     * <b>WHY include {@code description} in Summary:</b> mobile parent app opens
     * detail screen directly from the list (no extra GET-by-id round-trip).
     * The TEXT column is small per row and the list endpoints are scoped (by
     * partner / by classScheduleIds / by teacher) — payload stays bounded.
     */
    public record AssignmentSummary(
            Integer id,
            String title,
            String description,
            Integer classScheduleId,
            Integer teacherId,
            String teacherName,
            String className,
            LocalDateTime assignedAt,
            LocalDateTime dueAt,
            int submissionCount,
            /**
             * Số submission có {@code is_late = true} của assignment.
             *
             * <p><b>WHY persist + return:</b> KPI "Late assignments" trên màn
             * class-detail cần aggregate theo buổi (classSchedule). Nếu derive
             * read-time bằng JOIN dueAt vs submittedAt sẽ tốn JOIN cho mọi
             * assignment trong list. Field {@code is_late} đã persist tại lúc
             * submit ({@link com.moovpark.moovparkbackend.services.impl.AssignmentServiceImpl#submitAssignment}),
             * nên chỉ cần count thẳng từ rows đã load.</p>
             */
            int lateSubmissionCount,
            int totalStudents,
            String status,
            List<AssignmentAttachmentInfo> attachments,
            LocalDateTime createdAt
    ) {}

    public record AssignmentDetail(
            Integer id,
            String title,
            String description,
            Integer classScheduleId,
            Integer teacherId,
            String teacherName,
            String className,
            LocalDateTime assignedAt,
            LocalDateTime dueAt,
            List<AssignmentAttachmentInfo> attachments,
            List<SubmissionSummary> submissions,
            /**
             * Học viên trong lớp nhưng CHƯA nộp bài (active roster trừ đi
             * những HS đã có submission row).
             *
             * <p><b>WHY trả về tu BE chu khong derive o FE:</b> FE detail
             * endpoint hien tai chi co {@code submissions} (HS da nop). Roster
             * day du nam o {@code student_classes} — neu derive o FE phai mo
             * them 1 API call get roster, cong 1 vong round-trip. BE co san ca
             * 2 nguon trong cung transaction → tinh 1 lan, tra ket qua dung.</p>
             *
             * <p><b>WHY chi tra id + name:</b> day la "non-submitter info" cho
             * teacher xem ai chua nop — khong can grade/attachment fields nhu
             * SubmissionSummary. Type rieng (MissingStudentInfo) tranh nhin
             * roi "nua submission nua khong".</p>
             */
            List<MissingStudentInfo> missingStudents,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    /**
     * Học viên chưa nộp bài — minimal info cho teacher follow-up.
     *
     * <p>Khong ke thua SubmissionSummary vi:
     *   - Khong co submissionId (chua co row);
     *   - Khong co grade/attachment/late;
     *   - Type rieng giup FE biet chac "khong the cham" (khong show nut Grade).</p>
     */
    public record MissingStudentInfo(
            Integer studentId,
            String studentName
    ) {}

    public record SubmissionSummary(
            Integer id,
            Integer assignmentId,
            Integer studentId,
            String studentName,
            String parentName,
            String textAnswer,
            LocalDateTime submittedAt,
            /**
             * Grade chuoi tu do (vd "A", "A-", "85"). Null = chua cham.
             * <p><b>WHY String chu khong phai Double:</b> truong hoc Singapore
             * dung letter grade ("A+", "B-"); truong VN dung diem so. Schema
             * thong nhat la chuoi tu do, FE/admin renders theo locale.</p>
             */
            String grade,
            /** Nhan xet cua GV khi cham (kem grade). Null = chua nhap. */
            String feedback,
            /** True khi {@code submittedAt > assignment.dueAt}. Persisted, see migration. */
            boolean late,
            /** Khi nao bai duoc cham; null neu chua cham. */
            LocalDateTime gradedAt,
            /** Status derived tu (grade IS NULL): "pending" | "graded". */
            String status,
            List<SubmissionAttachmentInfo> attachments
    ) {}

    public record AssignmentAttachmentInfo(
            Integer id,
            Integer assignmentId,
            String fileUrl,
            String fileType,
            String description
    ) {}

    public record SubmissionAttachmentInfo(
            Integer id,
            Integer assignmentSubmissionId,
            String fileUrl,
            String fileType,
            String description
    ) {}
}
