package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AddNote;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.ActivityResult;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.TaskRow;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTask;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTaskSource;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;
import com.moovpark.moovparkbackend.repositories.CrmNoteRepository;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Việc hằng ngày của sales (Phase 2): danh sách có lọc, sửa, xong / mở lại, xoá, và "log nhanh" (ghi một hoạt động cùng bước
 * tiếp theo trong một transaction).
 *
 * <p>Ai được sửa một việc: người được giao, người tạo, hoặc giám đốc nước của khách (HQ mọi nước). Người chỉ "thấy" khách
 * (xem được hồ sơ) thì không sửa việc của người khác.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmTaskService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final long CLOCK_SKEW_MINUTES = 5;
    private static final Set<CrmNoteType> CONTACT_TYPES = Set.of(CrmNoteType.CALL, CrmNoteType.ZALO, CrmNoteType.MEETING);

    /** Bước tiếp theo của một lần log nhanh. {@code title} trống thì lấy tên theo loại. */
    public record NextStep(CrmTaskType type, String title, LocalDateTime dueAt) {
    }

    public record LogActivity(CrmNoteType type, String content, String outcome, Integer durationSeconds, LocalDateTime occurredAt,
                              String clientRequestId, NextStep nextStep) {
    }

    private final JdbcTemplate jdbc;
    private final CrmTaskRepository taskRepository;
    private final CrmNoteRepository noteRepository;
    private final CrmContactService contactService;
    private final CrmActivityService activityService;
    private final CrmInboxService inboxService;

    // ------------------------------------------------------------------ danh sách

    /**
     * @param scopeParam {@code mine} (việc giao cho tôi, mặc định) hoặc {@code country} (việc của khách trong nước tôi quản;
     *                   chỉ giám đốc và HQ)
     * @param status     {@code open} (mặc định), {@code done} hoặc {@code all}
     */
    @Transactional(readOnly = true)
    public PageResult<TaskRow> list(User viewer, CrmScope scope, String scopeParam, String status, CrmTaskType type,
                                    LocalDateTime dueFrom, LocalDateTime dueTo, String country, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE c.erased_at IS NULL");
        if ("country".equalsIgnoreCase(scopeParam)) {
            Set<String> countries = CrmLeadBoardService.managedCountries(scope, country);
            if (countries != null) {
                if (countries.isEmpty()) {
                    return new PageResult<>(List.of(), safePage, safeSize, 0);
                }
                where.append(" AND c.country IN (").append(String.join(",", java.util.Collections.nCopies(countries.size(), "?"))).append(')');
                args.addAll(countries.stream().sorted().toList());
            }
        } else {
            where.append(" AND t.assignee_user_id = ?");
            args.add(viewer.getId());
        }
        String st = status == null ? "open" : status.toLowerCase();
        if ("open".equals(st)) {
            where.append(" AND t.done_at IS NULL");
        } else if ("done".equals(st)) {
            where.append(" AND t.done_at IS NOT NULL");
        } else if (!"all".equals(st)) {
            throw new BusinessException("CRM_TASK_STATUS_INVALID", "status chỉ nhận open, done hoặc all");
        }
        if (type != null) {
            where.append(" AND t.type = ?");
            args.add(type.name());
        }
        if (dueFrom != null) {
            where.append(" AND t.due_at >= ?");
            args.add(Timestamp.valueOf(dueFrom));
        }
        if (dueTo != null) {
            where.append(" AND t.due_at < ?");
            args.add(Timestamp.valueOf(dueTo));
        }
        String from = " FROM crm_tasks t JOIN crm_contacts c ON c.id = t.contact_id";
        Long total = jdbc.queryForObject("SELECT count(*)" + from + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(safeSize);
        pageArgs.add((long) safePage * safeSize);
        List<TaskRow> items = jdbc.query("SELECT t.id, t.contact_id, c.center_name, c.contact_name, t.title, t.due_at, t.type, t.source, "
                        + "t.assignee_user_id, t.done_at" + from + where
                        + " ORDER BY t.due_at ASC, t.id ASC LIMIT ? OFFSET ?",
                (rs, i) -> new TaskRow(rs.getInt("id"), rs.getInt("contact_id"), rs.getString("center_name"), rs.getString("contact_name"),
                        rs.getString("title"), rs.getTimestamp("due_at").toLocalDateTime(), CrmTaskType.valueOf(rs.getString("type")),
                        CrmTaskSource.valueOf(rs.getString("source")), rs.getInt("assignee_user_id"),
                        rs.getTimestamp("done_at") == null ? null : rs.getTimestamp("done_at").toLocalDateTime()),
                pageArgs.toArray());
        return new PageResult<>(items, safePage, safeSize, total == null ? 0 : total);
    }

    // ------------------------------------------------------------------ sửa

    @Transactional
    public TaskRow patch(Integer taskId, User actor, CrmScope scope, String title, LocalDateTime dueAt, CrmTaskType type) {
        CrmTask task = mutable(taskId, actor, scope);
        if (title != null) {
            String clean = title.trim();
            if (clean.isEmpty() || clean.length() > 255) {
                throw new BusinessException("CRM_TASK_TITLE_INVALID", "Tiêu đề việc từ 1 đến 255 ký tự");
            }
            task.setTitle(clean);
        }
        if (dueAt != null) task.setDueAt(dueAt);
        if (type != null) task.setType(type);
        // saveAndFlush: các câu JDBC bên dưới đọc thẳng DB, nên thay đổi phải được ghi xuống trước.
        taskRepository.saveAndFlush(task);
        syncFollowUp(task);
        return row(task);
    }

    /** Đánh dấu xong. Gọi lại với việc đã xong không đổi gì (idempotent, để Hoàn tác và bấm đúp an toàn). */
    @Transactional
    public TaskRow done(Integer taskId, User actor, CrmScope scope) {
        CrmTask task = mutable(taskId, actor, scope);
        if (task.getDoneAt() == null) {
            // Cắt về micro giây như cột timestamp của Postgres, để giá trị trả về khớp giá trị đọc lại.
            task.setDoneAt(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
            task.setCompletedByUserId(actor.getId());
            taskRepository.saveAndFlush(task);
            // Lịch hẹn của khách do chính việc này đặt: xong thì bỏ, nếu không khách hiện lại như "hẹn quá hạn".
            jdbc.update("UPDATE crm_contacts SET next_follow_up_at = NULL WHERE id = ? AND next_follow_up_at <= ? "
                            + "AND NOT EXISTS (SELECT 1 FROM crm_tasks o WHERE o.contact_id = crm_contacts.id AND o.done_at IS NULL)",
                    task.getContactId(), Timestamp.valueOf(task.getDueAt()));
            // Việc "Trả lời khách" xong thì thư gốc cũng xong, nếu không Hộp thư vẫn đếm thư đó là chưa xử lý.
            if (task.getSource() == CrmTaskSource.REPLY && task.getSourceMessageId() != null) {
                inboxService.completeReplyArtifacts(task.getSourceMessageId(), actor.getId());
            }
        }
        return row(task);
    }

    @Transactional
    public TaskRow reopen(Integer taskId, User actor, CrmScope scope) {
        CrmTask task = mutable(taskId, actor, scope);
        if (task.getDoneAt() != null) {
            task.setDoneAt(null);
            task.setCompletedByUserId(null);
            taskRepository.saveAndFlush(task);
            syncFollowUp(task);
        }
        return row(task);
    }

    @Transactional
    public void delete(Integer taskId, User actor, CrmScope scope) {
        CrmTask task = mutable(taskId, actor, scope);
        taskRepository.delete(task);
    }

    // ------------------------------------------------------------------ log nhanh

    /**
     * Ghi một cuộc gọi / Zalo / họp / ghi chú và bước tiếp theo trong MỘT transaction: lỗi ở bước tiếp theo thì ghi chú cũng
     * không được lưu, để không có hoạt động "mồ côi" mà sales tưởng đã hẹn xong.
     *
     * <p>Bước tiếp theo bắt buộc với cuộc gọi, Zalo, họp, trừ khi khách đã WON/LOST hoặc đã có việc mở: nếu không khách rơi
     * khỏi mọi danh sách và không ai nhớ liên hệ lại.</p>
     */
    @Transactional
    public ActivityResult logActivity(Integer contactId, LogActivity request, User actor) {
        if (request.clientRequestId() != null) {
            var replay = noteRepository.findByAuthorUserIdAndClientRequestId(actor.getId(), request.clientRequestId());
            if (replay.isPresent()) {
                var n = replay.get();
                if (!n.getContactId().equals(contactId)) {
                    throw new BusinessException("CRM_CLIENT_REQUEST_REUSED", "Khoá yêu cầu này đã dùng cho khách khác");
                }
                return new ActivityResult(n.getId(), n.getType(), n.getOccurredAt(), null, true);
            }
        }
        CrmContact contact = contactService.require(contactId);
        NextStep next = request.nextStep();
        boolean contactActivity = CONTACT_TYPES.contains(request.type());
        boolean closed = contact.getStage() == CrmStage.WON || contact.getStage() == CrmStage.LOST;
        boolean hasOpenTask = Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM crm_tasks WHERE contact_id = ? AND done_at IS NULL)", Boolean.class, contactId));
        if (contactActivity && next == null && !closed && !hasOpenTask) {
            throw new BusinessException("CRM_NEXT_STEP_REQUIRED",
                    "Hãy hẹn bước tiếp theo (gọi lại, gửi báo giá...) để khách không bị bỏ quên");
        }
        if (next != null) {
            if (next.dueAt() == null) {
                throw new BusinessException("CRM_NEXT_STEP_INVALID", "Bước tiếp theo cần có hạn");
            }
            if (next.dueAt().isBefore(LocalDateTime.now().minusMinutes(CLOCK_SKEW_MINUTES))) {
                throw new BusinessException("CRM_NEXT_STEP_IN_PAST", "Hạn của bước tiếp theo không được ở quá khứ");
            }
        }

        var note = activityService.addNote(contactId, new AddNote(request.type(), request.content(), request.occurredAt(),
                next == null ? null : next.dueAt(), request.outcome(), request.durationSeconds(), request.clientRequestId()),
                actor.getId());

        TaskRow created = null;
        if (next != null) {
            CrmTaskType taskType = next.type() == null ? CrmTaskType.OTHER : next.type();
            String title = next.title() == null || next.title().isBlank() ? defaultTitle(taskType) : next.title().trim();
            if (title.length() > 255) {
                throw new BusinessException("CRM_TASK_TITLE_INVALID", "Tiêu đề việc từ 1 đến 255 ký tự");
            }
            CrmTask task = taskRepository.save(CrmTask.builder().contactId(contactId).title(title).dueAt(next.dueAt())
                    .assigneeUserId(actor.getId()).createdByUserId(actor.getId()).type(taskType)
                    .source(CrmTaskSource.QUICK_LOG).build());
            created = row(task);
        }
        return new ActivityResult(note.id(), note.type(), note.occurredAt(), created, false);
    }

    private static String defaultTitle(CrmTaskType type) {
        return switch (type) {
            case CALL -> "Gọi lại";
            case ZALO -> "Nhắn Zalo";
            case EMAIL -> "Gửi email";
            case MEETING -> "Họp / demo";
            case WHATSAPP -> "Nhắn WhatsApp";
            case OTHER -> "Theo dõi khách";
        };
    }

    // ------------------------------------------------------------------ nội bộ

    private CrmTask mutable(Integer taskId, User actor, CrmScope scope) {
        CrmTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy việc " + taskId));
        CrmContact contact = contactService.require(task.getContactId());
        boolean mine = actor.getId().equals(task.getAssigneeUserId()) || actor.getId().equals(task.getCreatedByUserId());
        if (!mine && !scope.canReassignIn(contact.getCountry())) {
            throw new ForbiddenException("Chỉ người được giao, người tạo hoặc giám đốc nước mới sửa được việc này");
        }
        return task;
    }

    /** Đổi hạn hoặc mở lại việc thì lịch hẹn của khách theo hạn việc sớm nhất còn mở (giữ màn cũ dùng lịch hẹn chạy đúng). */
    private void syncFollowUp(CrmTask task) {
        if (task.getDoneAt() != null) return;
        jdbc.update("UPDATE crm_contacts SET next_follow_up_at = (SELECT min(due_at) FROM crm_tasks o WHERE o.contact_id = crm_contacts.id AND o.done_at IS NULL) "
                + "WHERE id = ?", task.getContactId());
    }

    private TaskRow row(CrmTask t) {
        CrmContact c = contactService.require(t.getContactId());
        return new TaskRow(t.getId(), t.getContactId(), c.getCenterName(), c.getContactName(), t.getTitle(), t.getDueAt(), t.getType(),
                t.getSource(), t.getAssigneeUserId(), t.getDoneAt());
    }
}
