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
     * @return id của submission vừa tạo.
     */
    Integer submitAssignment(Integer assignmentId, Integer studentId, Integer parentId,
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
}
