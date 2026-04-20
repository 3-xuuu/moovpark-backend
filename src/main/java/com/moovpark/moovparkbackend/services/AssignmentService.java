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
}
