package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceThreadMode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Dữ liệu trả cho màn hình chuỗi (Phase 7a). */
public final class CrmSequenceResponses {

    private CrmSequenceResponses() {
    }

    public record SequenceRow(
            Integer id,
            String name,
            String description,
            CrmSequenceKind kind,
            CrmSequenceStatus status,
            Integer version,
            Integer createdByUserId,
            String createdByName,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime archivedAt,
            long stepCount,
            long activeEnrollments,
            long openEnrollments) {
    }

    public record SequenceStepView(
            Integer id,
            Integer stepNo,
            CrmSequenceKind kind,
            CrmSequenceChannel channel,
            String title,
            Integer delayWorkingDays,
            Integer templateId,
            CrmSequenceThreadMode threadMode) {
    }

    /** Số liệu thư của một bước AUTO_EMAIL; bước MANUAL trả toàn 0. */
    public record SequenceStepStats(
            Integer stepId,
            Integer stepNo,
            CrmSequenceKind kind,
            String title,
            long sent,
            long delivered,
            long opened,
            long clicked,
            long replied,
            long bounced,
            long complained,
            long unsubscribed,
            Double replyRate) {
    }

    /**
     * {@code total/active/paused/finished/stopped/tasks*} là toàn thời gian. {@code enrolledLastDays} và
     * {@code tasksCreatedLastDays}/{@code tasksDoneLastDays} chỉ tính trong {@code windowDays} gần nhất; trả rõ
     * {@code windowDays} để web không đoán. {@code finishRate} null khi chưa có lượt đóng nào.
     */
    public record SequenceStats(
            long total,
            long active,
            long paused,
            long finished,
            long stopped,
            int windowDays,
            long enrolledLastDays,
            long tasksCreated,
            long tasksDone,
            long tasksCreatedLastDays,
            long tasksDoneLastDays,
            long repliedStops,
            Double finishRate,
            Map<String, Integer> closeReasons,
            /** Thư tự động đã rời hệ thống (SENT/DELIVERED/BOUNCED/COMPLAINED), toàn thời gian. */
            long sent,
            long delivered,
            long opened,
            long clicked,
            long replied,
            long bounced,
            long complained,
            long unsubscribed,
            /** replied / sent; null khi chưa gửi thư nào. */
            Double replyRate,
            List<SequenceStepStats> stepStats) {
    }

    public record SequenceDetail(SequenceRow sequence, List<SequenceStepView> steps, SequenceStats stats) {
    }

    public record EnrollmentRow(
            Long id,
            Integer sequenceId,
            Integer contactId,
            String centerName,
            String contactName,
            String country,
            CrmSequenceEnrollmentStatus status,
            CrmSequenceCloseReason closeReason,
            CrmSequencePauseReason pauseReason,
            LocalDateTime pausedAt,
            LocalDateTime pausedUntil,
            int currentStepNo,
            long stepCount,
            LocalDateTime nextRunAt,
            Integer enrolledByUserId,
            String enrolledByName,
            Integer ownerUserId,
            LocalDateTime createdAt,
            LocalDateTime closedAt) {
    }

    public record EnrollSkip(Integer contactId, String reason) {
    }

    public record EnrollResult(Integer sequenceId, int enrolled, List<EnrollSkip> skipped) {
    }
}
