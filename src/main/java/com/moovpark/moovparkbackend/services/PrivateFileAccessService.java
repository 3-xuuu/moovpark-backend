package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AssignmentRepository;
import com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Quyền đọc file private của PHỤ HUYNH.
 *
 * <p>WHY tách khỏi controller: PARENT không có root tenant (xem CallerContext) nên kiểm tra
 * "cùng tenant" không áp dụng được. Phụ huynh chỉ được mở file gắn với con mình:
 * bài tập của lớp con đang học, hoặc bài nộp của chính con. Mặc định từ chối (fail-closed),
 * kể cả khi token hợp lệ.</p>
 */
@Service
@RequiredArgsConstructor
public class PrivateFileAccessService {

    private final AttachmentRepository attachments;
    private final AssignmentRepository assignments;
    private final AssignmentSubmissionRepository submissions;
    private final ClassScheduleRepository schedules;
    private final StudentClassRepository studentClasses;

    @Transactional(readOnly = true)
    public boolean parentMayRead(CallerContext ctx, UUID token) {
        if (ctx == null || !ctx.isParent() || ctx.studentIds().isEmpty()) return false;
        List<Attachment> rows = attachments.findByFileUrl("/api/files/private/" + token);
        for (Attachment a : rows) {
            if (a.getAttachableType() == AttachableType.SUBMISSION && submissionBelongsToChild(a.getAttachableId(), ctx)) {
                return true;
            }
            if (a.getAttachableType() == AttachableType.ASSIGNMENT && assignmentVisibleToChild(a.getAttachableId(), ctx)) {
                return true;
            }
        }
        return false;
    }

    private boolean submissionBelongsToChild(Integer submissionId, CallerContext ctx) {
        if (submissionId == null) return false;
        return submissions.findById(submissionId)
                .map(s -> ctx.studentIds().contains(s.getStudentId()))
                .orElse(false);
    }

    private boolean assignmentVisibleToChild(Integer assignmentId, CallerContext ctx) {
        if (assignmentId == null) return false;
        return assignments.findById(assignmentId)
                .flatMap(a -> schedules.findById(a.getClassScheduleId()))
                .map(sch -> ctx.studentIds().stream()
                        .anyMatch(sid -> studentClasses.existsByStudentIdAndClassId(sid, sch.getClassId())))
                .orElse(false);
    }
}
