package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmSequence;
import com.moovpark.moovparkbackend.models.CrmSequenceEnrollment;
import com.moovpark.moovparkbackend.models.CrmSequenceStep;
import com.moovpark.moovparkbackend.models.CrmSequenceStepRun;
import com.moovpark.moovparkbackend.models.CrmTask;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceRunStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTaskSource;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceEnrollmentRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceStepRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceStepRunRepository;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import com.moovpark.moovparkbackend.repositories.CrmTemplateRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chạy chuỗi (Phase 7a MANUAL + 7b AUTO_EMAIL). Mỗi lượt là một transaction riêng, khoá dòng {@code FOR UPDATE}; nhờ vậy
 * hai node/tick song song không tạo hai việc/thư cho cùng một bước. Unique {@code (enrollment, step)} là lớp chống trùng
 * cuối cùng nếu transaction phải chạy lại sau lỗi.
 *
 * <p>MANUAL: tạo {@code crm_tasks} nguồn SEQUENCE rồi CHỜ sales đánh dấu xong. AUTO_EMAIL: xếp một thư QUEUED mang
 * {@code sequence_enrollment_id} rồi CHỜ outbox/gửi xong (SENT/DELIVERED/BOUNCED/COMPLAINED); bước kế tính từ lúc thư đi.
 * Mọi veto/ngoài giờ/hạn mức đều dời {@code next_run_at} chứ không tạo thư, nên tick lặp vô hại.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrmSequenceRunner {

    private static final int BATCH = 500;
    private static final Set<CrmSequenceEnrollmentStatus> OPEN_STATUSES =
            Set.of(CrmSequenceEnrollmentStatus.ACTIVE, CrmSequenceEnrollmentStatus.PAUSED);
    private static final Set<CrmMessageStatus> SENT_TERMINAL = Set.of(
            CrmMessageStatus.SENT, CrmMessageStatus.DELIVERED, CrmMessageStatus.BOUNCED, CrmMessageStatus.COMPLAINED);

    private final CrmSequenceEnrollmentRepository enrollmentRepository;
    private final CrmSequenceStepRepository stepRepository;
    private final CrmSequenceStepRunRepository runRepository;
    private final CrmSequenceRepository sequenceRepository;
    private final CrmContactRepository contactRepository;
    private final CrmTaskRepository taskRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmTemplateRepository templateRepository;
    private final UserRepository userRepository;
    private final CrmSequenceService sequenceService;
    private final CrmMessageService messageService;
    private final CrmSequenceQuota quota;
    private final CrmDeliverabilityGuard deliverabilityGuard;
    private final CrmSequenceConfig config;
    private final CrmAuditService auditService;
    private final CrmMarkets markets;
    private final TransactionTemplate transactionTemplate;

    /** Xử lý một đợt lượt đang mở. Trả về số lượt đã được xét (kể cả lượt còn chờ việc/thư). */
    public int runDue(LocalDateTime now) {
        sequenceService.resumeAutoPaused(now);
        // Thứ tự xử lý: stale ACTIVE/PAUSED trước (không lọc nextRunAt, để WON/LOST/erased/unsub đóng ngay cả khi lượt
        // hẹn 10 ngày sau), rồi mới tới ACTIVE đúng hạn. LinkedHashSet khử trùng khi một lượt vừa stale vừa tới hạn.
        // Tách khỏi "mọi lượt mở" để một danh sách stale lớn không chiếm hết batch và làm đói lượt tới hạn.
        Set<Long> work = new LinkedHashSet<>();
        work.addAll(enrollmentRepository.findStaleActiveIds(PageRequest.of(0, BATCH)));
        work.addAll(enrollmentRepository.findStalePausedIds(PageRequest.of(0, BATCH)));
        work.addAll(enrollmentRepository.findDueIdsByStatus(
                CrmSequenceEnrollmentStatus.ACTIVE, now, PageRequest.of(0, BATCH)));
        int processed = 0;
        for (Long enrollmentId : work) {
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
     * Một lượt trong transaction đã khoá dòng. Idempotent: gọi lại khi việc/thư chưa xong chỉ trả về, không tạo thêm.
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
        if (contact.getComplainedAt() != null) {
            close(enrollment, CrmSequenceCloseReason.COMPLAINED, now);
            return true;
        }
        if (contact.getUnsubscribedAt() != null) {
            close(enrollment, CrmSequenceCloseReason.UNSUBSCRIBED, now);
            return true;
        }
        if (contact.getBouncedAt() != null) {
            close(enrollment, CrmSequenceCloseReason.BOUNCED, now);
            return true;
        }
        if (contact.getStage() != null && contact.getStage().isClosed()) {
            close(enrollment, CrmSequenceCloseReason.STAGE_CLOSED, now);
            return true;
        }
        // Đã đóng xong các trường hợp lỗi thời; PAUSED không được tạo việc/thư.
        if (enrollment.getStatus() == CrmSequenceEnrollmentStatus.PAUSED) return false;

        List<CrmSequenceStep> steps = stepRepository.findBySequenceIdOrderByStepNoAsc(enrollment.getSequenceId());
        if (steps.isEmpty()) {
            close(enrollment, CrmSequenceCloseReason.COMPLETED, now);
            return true;
        }

        CrmSequenceStepRun current = enrollment.getCurrentStepNo() > 0
                ? runRepository.findByEnrollmentIdAndStepNo(enrollmentId, enrollment.getCurrentStepNo()).orElse(null)
                : null;

        if (current != null && current.getMessageId() != null) {
            CrmMessage message = messageRepository.findById(current.getMessageId()).orElse(null);
            if (message == null) {
                current.setStatus(CrmSequenceRunStatus.FAILED);
                runRepository.saveAndFlush(current);
                close(enrollment, CrmSequenceCloseReason.ERROR, now);
                return true;
            }
            if (SENT_TERMINAL.contains(message.getStatus())) {
                current.setStatus(CrmSequenceRunStatus.COMPLETED);
                current.setCompletedAt(message.getSentAt() == null ? now : message.getSentAt());
                runRepository.saveAndFlush(current);
            } else if (message.getStatus() == CrmMessageStatus.FAILED
                    || message.getStatus() == CrmMessageStatus.CANCELLED) {
                current.setStatus(CrmSequenceRunStatus.FAILED);
                runRepository.saveAndFlush(current);
                handleFailedMessage(enrollment, current, message, now);
                return true;
            } else {
                // Thư còn QUEUED/đang gửi: chờ outbox, tick sau xét lại. Không tạo thư thứ hai.
                enrollment.setNextRunAt(now.plusMinutes(1));
                enrollmentRepository.saveAndFlush(enrollment);
                return true;
            }
        } else if (current != null && current.getStatus() == CrmSequenceRunStatus.TASK_CREATED) {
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
        } else if (current != null && current.getStatus() == CrmSequenceRunStatus.FAILED) {
            // Lượt lỗi đã được pause/close ở lần trước. Nếu người dùng đã resume thì không tự nhảy bước: đóng ERROR để
            // không gửi bước sau trong khi bước lỗi chưa xử lý.
            close(enrollment, CrmSequenceCloseReason.ERROR, now);
            return true;
        }

        if (current != null && current.getStatus() == CrmSequenceRunStatus.COMPLETED) {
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

        CrmSequenceStep next = stepRepository.findBySequenceIdAndStepNo(enrollment.getSequenceId(),
                enrollment.getCurrentStepNo() + 1).orElse(null);
        if (next == null) {
            close(enrollment, CrmSequenceCloseReason.COMPLETED, now);
            return true;
        }
        if (enrollment.getNextRunAt() != null && enrollment.getNextRunAt().isAfter(now)) return true;

        // Ngoài giờ làm của nước khách thì dời sang đầu giờ làm kế tiếp, không gửi/tạo việc lúc nửa đêm/cuối tuần.
        if (!markets.calendarFor(contact.getCountry()).isWorkingTime(now.atZone(ZoneId.systemDefault()).toInstant())) {
            enrollment.setNextRunAt(sequenceService.dueFor(contact.getCountry(), now, 0));
            enrollmentRepository.saveAndFlush(enrollment);
            return true;
        }

        // Chống trùng lớp cuối: nếu dòng run đã tồn tại (crash sau commit, tick khác vừa chạy) thì không tạo mới.
        CrmSequenceStepRun existing = runRepository.findByEnrollmentIdAndStepNo(enrollmentId, next.getStepNo())
                .orElse(null);
        if (existing != null) {
            // Dữ liệu có thể lệch nếu bản ghi run đã commit mà current_step chưa kịp ghi (bản cũ/lỗi thủ công):
            // đưa con trỏ về đúng bước để tick sau chờ thay vì quét lại mãi.
            enrollment.setCurrentStepNo(next.getStepNo());
            enrollment.setNextRunAt(now);
            enrollmentRepository.saveAndFlush(enrollment);
            return true;
        }

        Integer assignee = firstOwnable(contact.getOwnerUserId(), enrollment.getEnrolledByUserId(),
                sequence.getCreatedByUserId());
        if (assignee == null) {
            // Người tạo chuỗi có thể là marketing hoặc đã tắt: không giao việc/gửi thư dưới tên người không được nhận.
            close(enrollment, CrmSequenceCloseReason.ERROR, now);
            return true;
        }

        if (next.getKind() == CrmSequenceKind.AUTO_EMAIL) {
            return autoEmail(enrollment, sequence, contact, next, assignee, now);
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

    /**
     * Xếp một thư AUTO_EMAIL. Không tạo thư nếu mẫu archived, khách thiếu biến/đồng ý, vừa nhận chiến dịch trong 7 ngày,
     * ngoài giờ, cầu dao đang khoá hoặc đã đủ 40 thư/sales/ngày; các trường hợp đó chỉ dời/ pause để tick sau hoặc người
     * dùng sửa dữ liệu.
     */
    private boolean autoEmail(CrmSequenceEnrollment enrollment, CrmSequence sequence, CrmContact contact,
                              CrmSequenceStep step, Integer sender, LocalDateTime now) {
        if (!config.autoEmail()) {
            pause(enrollment, CrmSequencePauseReason.MANUAL, now);
            return true;
        }
        if (!CrmMessageService.hasDeliverableEmail(contact)) {
            // Khách chỉ có Zalo: cho sales cập nhật email rồi resume, không đẩy địa chỉ giả vào outbox.
            pause(enrollment, CrmSequencePauseReason.NO_EMAIL, now);
            return true;
        }
        CrmTemplate template = step.getTemplateId() == null ? null
                : templateRepository.findById(step.getTemplateId()).orElse(null);
        if (template == null || template.getKind() != CrmTemplateKind.ONE_TO_ONE || step.getThreadMode() == null) {
            close(enrollment, CrmSequenceCloseReason.ERROR, now);
            return true;
        }
        if (template.getArchivedAt() != null) {
            pause(enrollment, CrmSequencePauseReason.TEMPLATE_ARCHIVED, now);
            return true;
        }
        if (contact.getMarketingConsent() != com.moovpark.moovparkbackend.models.enums.CrmConsent.GRANTED) {
            close(enrollment, CrmSequenceCloseReason.CONSENT, now);
            return true;
        }
        if (config.respectCampaignCap()) {
            LocalDateTime lastCampaign = messageRepository.latestCampaignMailAt(contact.getId());
            if (lastCampaign != null && lastCampaign.isAfter(now.minusDays(7))) {
                enrollment.setNextRunAt(quota.nextWorkingTime(contact.getCountry(), lastCampaign.plusDays(7)));
                enrollmentRepository.saveAndFlush(enrollment);
                return true;
            }
        }
        if (!deliverabilityGuard.campaignSendingAllowed()) {
            enrollment.setNextRunAt(now.plusMinutes(config.guardRetryMinutes()));
            enrollmentRepository.saveAndFlush(enrollment);
            return true;
        }
        quota.lockOwner(sender);
        if (quota.capReached(sender, now, config.dailyCapPerOwner())) {
            enrollment.setNextRunAt(quota.nextWorkingDayStart(contact.getCountry(), now));
            enrollmentRepository.saveAndFlush(enrollment);
            return true;
        }
        try {
            Integer messageId = messageService.enqueueSequence(new CrmMessageService.SequenceDraft(
                    contact.getId(), enrollment.getId(), template.getId(), step.getStepNo(), step.getThreadMode(),
                    sender), now);
            runRepository.saveAndFlush(CrmSequenceStepRun.builder()
                    .enrollmentId(enrollment.getId()).stepId(step.getId()).stepNo(step.getStepNo())
                    .status(CrmSequenceRunStatus.MESSAGE_QUEUED).messageId(messageId).build());
            enrollment.setCurrentStepNo(step.getStepNo());
            enrollment.setNextRunAt(now.plusMinutes(1));
            enrollmentRepository.saveAndFlush(enrollment);
            return true;
        } catch (BusinessException ex) {
            switch (ex.getErrorCode()) {
                case "CRM_TEMPLATE_ARCHIVED" -> pause(enrollment, CrmSequencePauseReason.TEMPLATE_ARCHIVED, now);
                case "CRM_MESSAGE_MISSING_VARIABLES" -> pause(enrollment, CrmSequencePauseReason.MISSING_VARIABLES, now);
                case "CRM_CONTACT_NO_EMAIL" -> pause(enrollment, CrmSequencePauseReason.NO_EMAIL, now);
                case "CRM_TEMPLATE_NOT_ONE_TO_ONE", "CRM_SEQUENCE_NO_SENDER" ->
                        close(enrollment, CrmSequenceCloseReason.ERROR, now);
                default -> close(enrollment, CrmSequenceCloseReason.ERROR, now);
            }
            return true;
        }
    }

    /** Thư tự động FAILED/CANCELLED: pause nếu sửa được (mẫu/dữ liệu), đóng theo trạng thái khách nếu là veto cứng. */
    private void handleFailedMessage(CrmSequenceEnrollment enrollment, CrmSequenceStepRun run, CrmMessage message,
                                     LocalDateTime now) {
        String code = message.getFailureCode();
        if ("TEMPLATE_ARCHIVED".equals(code)) {
            retryablePause(enrollment, run, CrmSequencePauseReason.TEMPLATE_ARCHIVED, now);
            return;
        }
        if ("SEQUENCE_PAUSED".equals(code)) {
            retryablePause(enrollment, run, CrmSequencePauseReason.MANUAL, now);
            return;
        }
        if ("SEQUENCE_CONSENT".equals(code)) {
            close(enrollment, CrmSequenceCloseReason.CONSENT, now);
            return;
        }
        if ("SEQUENCE_NO_EMAIL".equals(code)) {
            retryablePause(enrollment, run, CrmSequencePauseReason.NO_EMAIL, now);
            return;
        }
        close(enrollment, closeReasonFor(enrollment, now), now);
    }

    /** Pause nhưng trả con trỏ về trước bước lỗi để resume chạy lại đúng bước (mẫu đã sửa/dữ liệu đã điền). */
    private void retryablePause(CrmSequenceEnrollment enrollment, CrmSequenceStepRun run, CrmSequencePauseReason reason,
                                LocalDateTime now) {
        runRepository.delete(run);
        runRepository.flush();
        enrollment.setCurrentStepNo(Math.max(0, run.getStepNo() - 1));
        pause(enrollment, reason, now);
    }

    private CrmSequenceCloseReason closeReasonFor(CrmSequenceEnrollment enrollment, LocalDateTime now) {
        CrmContact contact = contactRepository.findById(enrollment.getContactId()).orElse(null);
        if (contact == null || contact.getErasedAt() != null) return CrmSequenceCloseReason.CONTACT_ERASED;
        if (contact.getComplainedAt() != null) return CrmSequenceCloseReason.COMPLAINED;
        if (contact.getUnsubscribedAt() != null) return CrmSequenceCloseReason.UNSUBSCRIBED;
        if (contact.getBouncedAt() != null) return CrmSequenceCloseReason.BOUNCED;
        if (contact.getStage() != null && contact.getStage().isClosed()) return CrmSequenceCloseReason.STAGE_CLOSED;
        return CrmSequenceCloseReason.ERROR;
    }

    private Integer firstOwnable(Integer... userIds) {
        for (Integer id : userIds) {
            if (id == null) continue;
            User user = userRepository.findById(id).orElse(null);
            if (user != null && CrmAccess.canOwn(user)) return id;
        }
        return null;
    }

    private void pause(CrmSequenceEnrollment enrollment, CrmSequencePauseReason reason, LocalDateTime now) {
        enrollment.setStatus(CrmSequenceEnrollmentStatus.PAUSED);
        enrollment.setPauseReason(reason);
        enrollment.setPausedAt(now);
        enrollment.setPausedUntil(null);
        enrollmentRepository.saveAndFlush(enrollment);
        auditService.record(CrmAuditService.SEQUENCE_PAUSED, null, enrollment.getContactId(), null,
                Map.of("enrollmentId", enrollment.getId(), "reason", reason.name()));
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
