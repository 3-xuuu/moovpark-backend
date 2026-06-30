package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AssignmentService {

    // ── [WEB] ──
    List<AssignmentSummary> getAssignments(Integer partnerId);

    AssignmentDetail getAssignment(Integer id);

    void deleteAssignment(Integer id);

    // ── [APP] Mobile Parent ──

    /**
     * [APP] Lấy danh sách assignment theo các class schedule IDs.
     * Dùng khi mobile đã có list schedule của tuần → fetch assignment tương ứng.
     */
    List<AssignmentSummary> getAssignmentsByClassSchedules(List<Integer> classScheduleIds);

    /**
     * [APP] Parent/Student submit bài tập kèm file (multipart).
     * <p>Logic: lưu {@link com.moovpark.moovparkbackend.models.AssignmentSubmission}
     * trước, rồi tạo polymorphic Attachment cho từng file với
     * {@code attachableType = SUBMISSION}.</p>
     *
     * <p><b>WHY return {@link SubmissionSummary} thay vì id:</b> RESTful POST-create
     * chuẩn là trả entity vừa tạo. FE cần submittedAt + attachments để render
     * ngay UI "đã nộp" — nếu chỉ trả id thì client phải GET lại (1 round-trip thừa
     * và race condition với listing cache).</p>
     *
     * @return {@link SubmissionSummary} của bản ghi vừa được persist.
     */
    SubmissionSummary submitAssignment(Integer assignmentId, Integer studentId, Integer parentId,
                                       String textAnswer, List<MultipartFile> files);

    /**
     * [APP] Lấy submissions theo list assignmentIds.
     */
    List<SubmissionSummary> getSubmissionsByAssignments(List<Integer> assignmentIds);

    /**
     * [APP - Teacher] Danh sách assignment do 1 giáo viên tạo.
     * <p>WHY tách khỏi {@link #getAssignments(Integer)}: web list theo partner,
     * mobile teacher list theo chính mình → khác filter, khác audience.</p>
     */
    List<AssignmentSummary> getAssignmentsByTeacher(Integer teacherId);

    /**
     * [APP - Teacher] Lấy submission theo list submissionIds.
     * <p>WHY khác {@link #getSubmissionsByAssignments(List)}: teacher có thể
     * chọn vài submission cụ thể (UI chấm bài) thay vì theo assignment.</p>
     */
    List<SubmissionSummary> getSubmissionsByIds(List<Integer> submissionIds);

    /**
     * [APP - Teacher] Tạo assignment mới + upload file attachments (multipart).
     *
     * @param assignmentJson JSON chứa classScheduleId, teacherId, title, description, assignedAt, dueAt
     * @param files          file attachments (optional)
     * @return id của assignment vừa tạo
     */
    Integer createAssignment(String assignmentJson, List<MultipartFile> files);

    /**
     * [APP - Teacher] Update assignment (title, description, due) + add/remove attachments.
     *
     * @param assignmentJson JSON chứa id + các field cần update + {@code removeAttachmentIds} (optional)
     * @param files          file attachments mới (optional)
     */
    void updateAssignment(Integer id, String assignmentJson, List<MultipartFile> files);

    /**
     * [APP - Teacher] Cham bai 1 submission.
     *
     * <p>Set {@code grade} (null/blank = clear/un-grade), {@code gradedAt = now},
     * {@code gradedBy = teacherUserId}. Return refreshed {@link SubmissionSummary}.</p>
     *
     * <p><b>WHY tra ve full DTO chu khong phai void:</b> FE optimistic update
     * can dong bo gradedAt/status sau khi cham. Tra DTO giup FE merge thang vao
     * cache khong can re-fetch list.</p>
     *
     * @param submissionId id bai nop can cham
     * @param grade chuoi grade ("A", "A-", "85"); null/blank = un-grade
     * @param feedback nhan xet GV (kem grade); null/blank = khong co nhan xet
     * @param teacherUserId user id cua teacher dang cham (audit; FK users.id)
     */
    SubmissionSummary gradeSubmission(Integer submissionId, String grade, String feedback, Integer teacherUserId);
}
