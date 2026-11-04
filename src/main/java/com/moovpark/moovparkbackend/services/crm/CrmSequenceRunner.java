package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmSequence;
import com.moovpark.moovparkbackend.models.CrmSequenceEnrollment;
import com.moovpark.moovparkbackend.models.CrmSequenceStep;
import com.moovpark.moovparkbackend.models.CrmSequenceStepRun;
import com.moovpark.moovparkbackend.models.CrmTask;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceRunStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTaskSource;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceEnrollmentRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceStepRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceStepRunRepository;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chạy chuỗi MANUAL (Phase 7a). Mỗi lượt là một transaction riêng, khoá dòng {@code FOR UPDATE}; nhờ vậy hai node/tick
 * song song không tạo hai việc cho cùng một bước. Unique {@code (enrollment, step)} là lớp chống trùng cuối cùng nếu
 * transaction phải chạy lại sau lỗi.
 *
 * <p>Bước MANUAL chỉ tạo {@code crm_tasks} nguồn SEQUENCE rồi CHỜ sales đánh dấu xong. Việc treo bao lâu cũng không bị
 * tự bỏ qua; người dùng có thể pause/stop lượt bất kỳ lúc nào. Chỉ khi việc xong mới tính bước kế tiếp, theo ngày làm
 * việc của nước khách.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrmSequenceRunner {

    private static final int BATCH = 500;
    private static final Set<CrmSequenceEnrollmentStatus> OPEN_STATUSES =
            Set.of(CrmSequenceEnrollmentStatus.ACTIVE, CrmSequenceEnrollmentStatus.PAUSED);

    private final CrmSequenceEnrollmentRepository enrollmentRepository;
    private final CrmSequenceStepRepository stepRepository;
    private final CrmSequenceStepRunRepository runRepository;
    private final CrmSequenceRepository sequenceRepository;
    private final CrmContactRepository contactRepository;
    private final CrmTaskRepository taskRepository;
    private final UserRepository userRepository;
    private final CrmSequenceService sequenceService;
    private final CrmAuditService auditService;
    private final CrmMarkets markets;
    private final TransactionTemplate transactionTemplate;

    /** Xử lý một đợt lượt đang mở. Trả về số lượt đã được xét (kể cả lượt còn chờ việc). */
    public int runDue(LocalDateTime now) {
        sequenceService.resumeAutoPaused(now);
        // Quét ACTIVE + PAUSED: lượt PAUSED vẫn phải đóng khi khách WON/LOST, xoá GDPR hoặc chuỗi bị archive.
        List<Long> open = enrollmentRepository.findIdsByStatusIn(OPEN_STATUSES, PageRequest.of(0, BATCH));
        int processed = 0;
        for (Long enrollmentId : open) {
            try {
                Boolean handled = transactionTemplate.execute(status -> processOne(enrollmentId, now));
                if (Boolean.TRUE.equals(handled)) processed++;
            } catch (RuntimeException ex) {
                // Một lượt lỗi không được làm cả đợt dừng; tick sau thử lại đúng lượt đó.
                log.error("CRM sequence enrollment {} failed: {}", enrollmentId, ex.getClass().getSimpleName());
                log.debug("CRM sequence failure detail", ex);
            }
        }
        return processed;
    }

    /**
     * Một lượt trong transaction đã khoá dòng. Idempotent: gọi lại khi việc chưa xong chỉ trả về, không tạo thêm việc.
     */
    private boolean processOne(Long enrollmentId, LocalDateTime now) {
        CrmSequenceEnrollment enrollment = enrollmentRepository.lockById(enrollmentId).orElse(null);
        if (enrollment == null || !OPEN_STATUSES.contains(enrollment.getStatus())) {
            return false;
        }
        CrmSequence sequence = sequenceRepository.findById(enrollment.getSequenceId()).orElse(null);
        if (sequence == null || sequence.isArchived()) {
            close(enrollment, CrmSequenceCloseReason.ARCHIVED, now);
            return true;
        }
        CrmContact contact = contactRepository.findById(enrollment.getContactId()).orElse(null);
        if (contact == null || contact.getErasedAt() != null) {
            close(enrollment, CrmSequenceCloseReason.CONTACT_ERASED, now);
            return true;
        }
        if (contact.getStage() != null && contact.getStage().isClosed()) {
            close(enrollment, CrmSequenceCloseReason.STAGE_CLOSED, now);
            return true;
        }
        // Đã đóng xong các trường hợp lỗi thời; PAUSED không được tạo việc.
        if (enrollment.getStatus() == CrmSequenceEnrollmentStatus.PAUSED) return false;

        List<CrmSequenceStep> steps = stepRepository.findBySequenceIdOrderByStepNoAsc(enrollment.getSequenceId());
        if (steps.isEmpty()) {
            close(enrollment, CrmSequenceCloseReason.COMPLETED, now);
            return true;
        }

        CrmSequenceStepRun current = enrollment.getCurrentStepNo() > 0
                ? runRepository.findByEnrollmentIdAndStepNo(enrollmentId, enrollment.getCurrentStepNo()).orElse(null)
                : null;

        if (current != null) {
            if (current.getStatus() == CrmSequenceRunStatus.TASK_CREATED) {
                CrmTask task = current.getTaskId() == null ? null : taskRepository.findById(current.getTaskId()).orElse(null);
                if (task != null && task.getDoneAt() == null) {
                    // Việc còn mở: không tự bỏ qua. Đổi next_run_at để tick sau không quét lại quá dày.
                    enrollment.setNextRunAt(now.plusMinutes(1));
                    enrollmentRepository.saveAndFlush(enrollment);
                    return true;
                }
                current.setStatus(CrmSequenceRunStatus.COMPLETED);
                current.setCompletedAt(task == null ? now : task.getDoneAt());
                runRepository.saveAndFlush(current);
            }
            if (current.getStatus() == CrmSequenceRunStatus.COMPLETED) {
                CrmSequenceStep next = stepRepository.findBySequenceIdAndStepNo(enrollment.getSequenceId(),
                        enrollment.getCurrentStepNo() + 1).orElse(null);
                if (next == null) {
                    close(enrollment, CrmSequenceCloseReason.COMPLETED, now);
                    return true;
                }
                LocalDateTime completedAt = current.getCompletedAt() == null ? now : current.getCompletedAt();
                enrollment.setNextRunAt(sequenceService.dueFor(contact.getCountry(), completedAt,
                        next.getDelayWorkingDays()));
                enrollmentRepository.saveAndFlush(enrollment);
                if (enrollment.getNextRunAt().isAfter(now)) return true;
            }
        }

        CrmSequenceStep next = stepRepository.findBySequenceIdAndStepNo(enrollment.getSequenceId(),
                enrollment.getCurrentStepNo() + 1).orElse(null);
        if (next == null) {
            close(enrollment, CrmSequenceCloseReason.COMPLETED, now);
            return true;
        }
        if (enrollment.getNextRunAt() != null && enrollment.getNextRunAt().isAfter(now)) return true;

        // Ngoài giờ làm của nước khách thì dời sang đầu giờ làm kế tiếp, không tạo việc lúc nửa đêm/cuối tuần.
        if (!markets.calendarFor(contact.getCountry()).isWorkingTime(now.atZone(ZoneId.systemDefault()).toInstant())) {
            enrollment.setNextRunAt(sequenceService.dueFor(contact.getCountry(), now, 0));
            enrollmentRepository.saveAndFlush(enrollment);
            return true;
        }

        // Chống trùng lớp cuối: nếu dòng run đã tồn tại (crash sau commit, tick khác vừa chạy) thì không tạo việc mới.
        CrmSequenceStepRun existing = runRepository.findByEnrollmentIdAndStepNo(enrollmentId, next.getStepNo())
                .orElse(null);
        if (existing != null) {
            // Dữ liệu có thể lệch nếu bản ghi run đã commit mà current_step chưa kịp ghi (bản cũ/lỗi thủ công):
            // đưa con trỏ về đúng bước để tick sau chờ việc thay vì quét lại mãi.
            enrollment.setCurrentStepNo(next.getStepNo());
            enrollment.setNextRunAt(now);
            enrollmentRepository.saveAndFlush(enrollment);
            return true;
        }

        Integer assignee = firstOwnable(contact.getOwnerUserId(), enrollment.getEnrolledByUserId(),
                sequence.getCreatedByUserId());
        if (assignee == null) {
            // Người tạo chuỗi có thể là marketing hoặc đã tắt: không giao việc cho người không được nhận.
            close(enrollment, CrmSequenceCloseReason.ERROR, now);
            return true;
        }
        String title = next.getTitle() == null || next.getTitle().isBlank()
                ? "Bước " + next.getStepNo() + " chuỗi " + sequence.getName() : next.getTitle();
        CrmTask task = taskRepository.saveAndFlush(CrmTask.builder()
                .contactId(enrollment.getContactId()).title(title).dueAt(now)
                .assigneeUserId(assignee).createdByUserId(enrollment.getEnrolledByUserId() == null
                        ? assignee : enrollment.getEnrolledByUserId())
                .type(taskType(next.getChannel())).source(CrmTaskSource.SEQUENCE)
                .sequenceEnrollmentId(enrollment.getId()).build());

        runRepository.saveAndFlush(CrmSequenceStepRun.builder()
                .enrollmentId(enrollmentId).stepId(next.getId()).stepNo(next.getStepNo())
                .status(CrmSequenceRunStatus.TASK_CREATED).taskId(task.getId()).build());

        enrollment.setCurrentStepNo(next.getStepNo());
        enrollment.setNextRunAt(now);
        enrollmentRepository.saveAndFlush(enrollment);
        return true;
    }

    private Integer firstOwnable(Integer... userIds) {
        for (Integer id : userIds) {
            if (id == null) continue;
            User user = userRepository.findById(id).orElse(null);
            if (user != null && CrmAccess.canOwn(user)) return id;
        }
        return null;
    }

    private void close(CrmSequenceEnrollment enrollment, CrmSequenceCloseReason reason, LocalDateTime now) {
        enrollment.setStatus(reason == CrmSequenceCloseReason.COMPLETED
                ? CrmSequenceEnrollmentStatus.FINISHED : CrmSequenceEnrollmentStatus.STOPPED);
        enrollment.setCloseReason(reason);
        enrollment.setClosedAt(now);
        enrollment.setPauseReason(null);
        enrollment.setPausedAt(null);
        enrollment.setPausedUntil(null);
        enrollmentRepository.saveAndFlush(enrollment);
        if (reason != CrmSequenceCloseReason.COMPLETED) {
            auditService.record(CrmAuditService.SEQUENCE_STOPPED, null, enrollment.getContactId(), null,
                    Map.of("enrollmentId", enrollment.getId(), "reason", reason.name()));
        }
    }

    private static CrmTaskType taskType(CrmSequenceChannel channel) {
        if (channel == null) return CrmTaskType.OTHER;
        return switch (channel) {
            case CALL -> CrmTaskType.CALL;
            case ZALO -> CrmTaskType.ZALO;
            case EMAIL -> CrmTaskType.EMAIL;
            case OTHER -> CrmTaskType.OTHER;
        };
    }
}
