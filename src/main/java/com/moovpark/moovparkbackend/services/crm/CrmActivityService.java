package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AddNote;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.NoteView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TaskView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TaskWithContact;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TimelineItem;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TimelineSlice;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmNote;
import com.moovpark.moovparkbackend.models.CrmTask;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmNoteRepository;
import com.moovpark.moovparkbackend.repositories.CrmStageEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Ghi chú, việc cần làm và dòng thời gian của một khách. */
@Service
@RequiredArgsConstructor
public class CrmActivityService {

    /** Cho phép lệch đồng hồ giữa trình duyệt và máy chủ khi nhân viên chọn "bây giờ". */
    private static final long CLOCK_SKEW_MINUTES = 5;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int TIMELINE_DETAIL_MAX = 500;
    /** Mốc cuối cùng có thể: không có con trỏ thì lấy mọi dòng. Năm 9999 vẫn nằm trong khoảng của timestamp Postgres. */
    private static final LocalDateTime NO_CURSOR = LocalDateTime.of(9999, 12, 31, 0, 0);

    private final CrmContactService contactService;
    private final CrmContactRepository contactRepository;
    private final CrmNoteRepository noteRepository;
    private final CrmTaskRepository taskRepository;
    private final CrmMessageRepository messageRepository;
    private final CrmStageEventRepository stageEventRepository;
    private final UserRepository userRepository;
    private final CrmSlaService slaService;

    @Transactional
    public NoteView addNote(Integer contactId, AddNote request, Integer actorUserId) {
        CrmContact contact = contactService.require(contactId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime occurredAt = request.occurredAt() == null ? now : request.occurredAt();
        if (occurredAt.isAfter(now.plusMinutes(CLOCK_SKEW_MINUTES))) {
            throw new BusinessException("CRM_NOTE_IN_FUTURE", "Thời điểm ghi chú không được ở tương lai");
        }

        // Bấm Lưu hai lần: trả lại ghi chú đã có, không ghi thêm và không đụng tới khách lần nữa.
        if (request.clientRequestId() != null) {
            var existing = noteRepository.findByAuthorUserIdAndClientRequestId(actorUserId, request.clientRequestId());
            if (existing.isPresent()) {
                if (!existing.get().getContactId().equals(contactId)) {
                    throw new BusinessException("CRM_CLIENT_REQUEST_REUSED", "Khoá yêu cầu này đã dùng cho khách khác");
                }
                return toView(existing.get());
            }
        }

        CrmNote note = noteRepository.save(CrmNote.builder()
                .contactId(contactId).type(request.type()).content(request.content().trim())
                .authorUserId(actorUserId).occurredAt(occurredAt)
                .outcome(request.outcome() == null || request.outcome().isBlank() ? null : request.outcome().trim())
                .durationSeconds(request.durationSeconds()).clientRequestId(request.clientRequestId()).build());

        // Mốc hoạt động chỉ đi tới: ghi bù một cuộc gọi hôm qua không được kéo "lần liên hệ cuối" lùi lại.
        if (contact.getLastActivityAt() == null || occurredAt.isAfter(contact.getLastActivityAt())) {
            contact.setLastActivityAt(occurredAt);
        }
        if (request.nextFollowUpAt() != null) {
            contact.setNextFollowUpAt(request.nextFollowUpAt());
        } else if (request.type() != CrmNoteType.NOTE) {
            // Đã liên hệ thật mà không hẹn lại: hẹn cũ đã quá hạn thì coi như xong, kẻo khách nằm mãi trong "cần theo dõi".
            contact.clearFollowUpIfDue(now);
        }
        // Ghi chú thường (NOTE) không phải là liên hệ khách, nên không đẩy giai đoạn.
        if (request.type() != CrmNoteType.NOTE) {
            contactService.markContactedIfNew(contact, actorUserId);
            // Phase C: chỉ hoạt động của CHÍNH người phụ trách mới tính là phản hồi SLA.
            if (actorUserId != null && actorUserId.equals(contact.getOwnerUserId())) {
                slaService.recordResponse(contact, occurredAt);
            }
        }
        contactRepository.save(contact);
        return toView(note);
    }

    /** Việc chưa xong của một người, hạn gần nhất trước. */
    @Transactional(readOnly = true)
    public PageResult<TaskWithContact> openTasks(Integer assigneeUserId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        var tasks = taskRepository.findByAssigneeUserIdAndDoneAtIsNull(assigneeUserId,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "dueAt")
                        .and(Sort.by(Sort.Direction.ASC, "id"))));
        var contacts = contactRepository.findAllById(tasks.stream().map(CrmTask::getContactId).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(CrmContact::getId, c -> c));
        List<TaskWithContact> items = tasks.stream().map(t -> {
            CrmContact c = contacts.get(t.getContactId());
            return new TaskWithContact(t.getId(), t.getContactId(), c == null ? null : c.getCenterName(),
                    c == null ? null : c.getContactName(), t.getTitle(), t.getDueAt());
        }).toList();
        return new PageResult<>(items, safePage, safeSize, tasks.getTotalElements());
    }

    @Transactional
    public TaskView createTask(Integer contactId, CreateTask request, Integer actorUserId) {
        contactService.require(contactId);
        Integer assigneeId = request.assigneeUserId() == null ? actorUserId : request.assigneeUserId();
        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng " + assigneeId));
        if (!CrmAccess.canOwn(assignee)) {
            throw new BusinessException("CRM_ASSIGNEE_INVALID", "Việc chỉ giao được cho sales hệ thống đang hoạt động");
        }
        return toView(taskRepository.save(CrmTask.builder()
                .contactId(contactId).title(request.title().trim()).dueAt(request.dueAt())
                .assigneeUserId(assigneeId).createdByUserId(actorUserId).build()));
    }

    @Transactional
    public TaskView completeTask(Integer taskId) {
        CrmTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy việc " + taskId));
        if (task.getDoneAt() == null) {
            task.setDoneAt(LocalDateTime.now());
        }
        return toView(taskRepository.save(task));
    }

    /**
     * Một trang dòng thời gian, mới nhất trước. Bốn nguồn (thư, ghi chú, đổi giai đoạn, việc) nằm ở bốn bảng nên không
     * phân trang được bằng một câu SQL. Mỗi nguồn được sắp đúng theo mốc {@code at} của nó; dòng đứng thứ n trong bản
     * gộp thì đứng thứ ≤ n trong nguồn của chính nó. Vì vậy lấy {@code (page+1)*size} dòng đầu của MỖI nguồn là đủ để
     * dựng đúng trang này, và số dòng đọc ra bị chặn theo trang được xin, không theo tổng lịch sử của khách.
     */
    @Transactional(readOnly = true)
    public PageResult<TimelineItem> timeline(Integer contactId, int page, int size) {
        return timeline(contactId, page, size, null);
    }

    /**
     * Như trên, lọc theo loại: {@code kinds} gồm MESSAGE, NOTE, STAGE, TASK (rỗng hoặc null = tất cả). Nguồn không được chọn
     * không bị đọc, nên lọc "chỉ thư" cũng nhẹ như lọc ít nguồn.
     */
    @Transactional(readOnly = true)
    public PageResult<TimelineItem> timeline(Integer contactId, int page, int size, Set<String> kinds) {
        contactService.require(contactId);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        long from = (long) safePage * safeSize;
        int window = (int) Math.min(from + safeSize, Integer.MAX_VALUE);
        // Hoà nhau về giờ thì id giảm dần, để hai lần gọi liền nhau không lặp hay mất dòng ở ranh giới trang.
        Sort byId = Sort.by(Sort.Direction.DESC, "id");
        List<TimelineItem> items = new ArrayList<>();

        var messages = wants(kinds, "MESSAGE") ? messageRepository.findTimelinePage(contactId, PageRequest.of(0, window))
                : org.springframework.data.domain.Page.<CrmMessage>empty();
        messages.forEach(m -> items.add(messageItem(m)));
        var notes = !wants(kinds, "NOTE") ? org.springframework.data.domain.Page.<CrmNote>empty() : noteRepository.findByContactId(contactId,
                PageRequest.of(0, window, Sort.by(Sort.Direction.DESC, "occurredAt").and(byId)));
        notes.forEach(n -> items.add(noteItem(n)));
        var stages = !wants(kinds, "STAGE") ? org.springframework.data.domain.Page.<com.moovpark.moovparkbackend.models.CrmStageEvent>empty() : stageEventRepository.findByContactId(contactId,
                PageRequest.of(0, window, Sort.by(Sort.Direction.DESC, "createdAt").and(byId)));
        stages.forEach(e -> items.add(stageItem(e)));
        var tasks = !wants(kinds, "TASK") ? org.springframework.data.domain.Page.<CrmTask>empty() : taskRepository.findByContactId(contactId,
                PageRequest.of(0, window, Sort.by(Sort.Direction.DESC, "dueAt").and(byId)));
        tasks.forEach(t -> items.add(taskItem(t)));

        // List.sort ổn định: dòng cùng giờ giữ thứ tự nguồn đã nối ở trên, nên thứ tự gộp không đổi giữa các lần gọi.
        items.sort(Comparator.comparing(TimelineItem::at).reversed());
        long total = messages.getTotalElements() + notes.getTotalElements()
                + stages.getTotalElements() + tasks.getTotalElements();
        List<TimelineItem> pageItems = from >= items.size()
                ? List.of() : items.subList((int) from, (int) Math.min(from + safeSize, items.size()));
        return new PageResult<>(List.copyOf(pageItems), safePage, safeSize, total);
    }

    // ───────────────────────── ánh xạ một dòng (dùng chung cho timeline trang và timeline con trỏ) ─────────────────────────

    private TimelineItem messageItem(CrmMessage m) {
        boolean incoming = m.getDirection() == CrmMessageDirection.IN;
        // Thư chiến dịch và thư tự động (vắng mặt, bounce) là do hệ thống sinh, không phải một người làm.
        // Thư tự động của chuỗi là thư hệ thống: không hiện như một lần sales nhắn khách trong dòng thời gian.
        boolean system = m.getCampaignId() != null || m.getSequenceEnrollmentId() != null
                || CrmScoreService.AUTO_REPLY_SENDER.equals(m.getFromAddress());
        return new TimelineItem(incoming ? "MESSAGE_IN" : "MESSAGE_OUT",
                m.getSentAt() != null ? m.getSentAt() : m.getCreatedAt(), m.getSubject(),
                incoming || !"EMAIL".equals(m.getChannel()) ? plainPreview(m) : null, m.getSentByUserId(), m.getStatus().name(), m.getId(),
                m.getChannel(), "MESSAGE:" + m.getId(), null, null, null, null, system);
    }

    private TimelineItem noteItem(CrmNote n) {
        return new TimelineItem("NOTE", n.getOccurredAt(), n.getType().name(), n.getContent(), n.getAuthorUserId(), null, null,
                null, "NOTE:" + n.getId(), null, null, n.getOutcome(), n.getDurationSeconds(), false);
    }

    private TimelineItem stageItem(com.moovpark.moovparkbackend.models.CrmStageEvent e) {
        String from = e.getFromStage() == null ? null : e.getFromStage().name();
        return new TimelineItem("STAGE", e.getCreatedAt(), (from == null ? "—" : from) + " → " + e.getToStage().name(), null,
                e.getActorUserId(), null, null, null, "STAGE:" + e.getId(), from, e.getToStage().name(), null, null,
                e.getActorUserId() == null);
    }

    private TimelineItem taskItem(CrmTask t) {
        return new TimelineItem("TASK", t.getDueAt(), t.getTitle(), null, t.getAssigneeUserId(),
                t.getDoneAt() == null ? "OPEN" : "DONE", null, null, "TASK:" + t.getId(), null, null, null, null, false);
    }

    /**
     * Dòng thời gian theo CON TRỎ: {@code before} là {@code nextBefore} của lát trước (null = từ mới nhất). Khác bản trang ở
     * hai điểm: không đọc lại lịch sử đã xem khi cuộn xuống sâu (bản trang đọc {@code (page+1)*size} dòng mỗi nguồn), và
     * thêm dòng mới ở đầu không làm lặp hay mất dòng ở ranh giới.
     *
     * <p>Con trỏ là {@code <giờ ISO>|<LOẠI>:<id số>}. Thứ tự gộp là (giờ giảm, loại giảm, id SỐ giảm): một thứ tự toàn phần, và
     * trong cùng một loại trùng với thứ tự mỗi nguồn được đọc ({@code id DESC} theo số), nên không dòng nào bị bỏ ở ranh giới.
     * Mỗi nguồn đọc {@code limit+1} dòng SỚM HƠN con trỏ, cộng riêng MỌI dòng đúng bằng giờ của con trỏ (thường chỉ vài dòng; nhập
     * hàng loạt có thể nhiều): lọc theo id trong bộ nhớ, nên số dòng đồng giờ không bao giờ làm hụt trang.</p>
     */
    @Transactional(readOnly = true)
    public TimelineSlice timelineBefore(Integer contactId, String before, int limit, Set<String> kinds) {
        contactService.require(contactId);
        int safe = Math.min(Math.max(limit, 1), MAX_PAGE_SIZE);
        LocalDateTime cursorAt = NO_CURSOR;
        String cursorKind = null;
        long cursorId = 0;
        boolean hasCursor = before != null && !before.isBlank();
        if (hasCursor) {
            try {
                String[] parts = before.split("\\|", 2);
                String[] ref = parts.length == 2 ? parts[1].split(":", 2) : new String[0];
                if (ref.length != 2 || !ref[0].matches("[A-Z]+")) throw new IllegalArgumentException("cursor");
                cursorAt = LocalDateTime.parse(parts[0]);
                cursorKind = ref[0];
                cursorId = Long.parseLong(ref[1]);
            } catch (RuntimeException e) {
                throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CRM_TIMELINE_CURSOR", "Con trỏ dòng thời gian không hợp lệ");
            }
        }
        final LocalDateTime at0 = cursorAt;
        int fetchSize = safe + 1;
        Sort byId = Sort.by(Sort.Direction.DESC, "id");

        List<TimelineItem> items = new ArrayList<>();
        if (wants(kinds, "MESSAGE")) {
            messageRepository.findTimelineBefore(contactId, at0, PageRequest.of(0, fetchSize)).forEach(m -> items.add(messageItem(m)));
            if (hasCursor) messageRepository.findTimelineAt(contactId, at0).forEach(m -> items.add(messageItem(m)));
        }
        if (wants(kinds, "NOTE")) {
            noteRepository.findByContactIdAndOccurredAtLessThan(contactId, at0,
                    PageRequest.of(0, fetchSize, Sort.by(Sort.Direction.DESC, "occurredAt").and(byId))).forEach(n -> items.add(noteItem(n)));
            if (hasCursor) noteRepository.findByContactIdAndOccurredAt(contactId, at0).forEach(n -> items.add(noteItem(n)));
        }
        if (wants(kinds, "STAGE")) {
            stageEventRepository.findByContactIdAndCreatedAtLessThan(contactId, at0,
                    PageRequest.of(0, fetchSize, Sort.by(Sort.Direction.DESC, "createdAt").and(byId))).forEach(e -> items.add(stageItem(e)));
            if (hasCursor) stageEventRepository.findByContactIdAndCreatedAt(contactId, at0).forEach(e -> items.add(stageItem(e)));
        }
        if (wants(kinds, "TASK")) {
            taskRepository.findByContactIdAndDueAtLessThan(contactId, at0,
                    PageRequest.of(0, fetchSize, Sort.by(Sort.Direction.DESC, "dueAt").and(byId))).forEach(t -> items.add(taskItem(t)));
            if (hasCursor) taskRepository.findByContactIdAndDueAt(contactId, at0).forEach(t -> items.add(taskItem(t)));
        }

        items.sort(TIMELINE_ORDER);
        final String kind0 = cursorKind;
        final long id0 = cursorId;
        List<TimelineItem> after = items.stream().filter(i -> !hasCursor || TIMELINE_ORDER.compare(i, cursorStub(at0, kind0, id0)) > 0).toList();
        boolean more = after.size() > safe;
        List<TimelineItem> page = List.copyOf(after.subList(0, Math.min(safe, after.size())));
        String next = more ? page.get(page.size() - 1).at() + "|" + page.get(page.size() - 1).id() : null;
        return new TimelineSlice(page, next);
    }

    /** (giờ giảm, loại giảm, id số giảm): thứ tự toàn phần của dòng thời gian gộp. Id có dạng {@code LOẠI:số}. */
    private static final Comparator<TimelineItem> TIMELINE_ORDER = Comparator
            .comparing(TimelineItem::at).reversed()
            .thenComparing(Comparator.comparing((TimelineItem i) -> kindOf(i.id())).reversed())
            .thenComparing(Comparator.comparingLong((TimelineItem i) -> numberOf(i.id())).reversed());

    private static String kindOf(String id) {
        return id.substring(0, id.indexOf(':'));
    }

    private static long numberOf(String id) {
        return Long.parseLong(id.substring(id.indexOf(':') + 1));
    }

    /** Dòng giả đứng đúng vị trí của con trỏ trong thứ tự, để so sánh bằng cùng một Comparator. */
    private static TimelineItem cursorStub(LocalDateTime at, String kind, long id) {
        return new TimelineItem("CURSOR", at, null, null, null, null, null, null, kind + ":" + id, null, null, null, null, false);
    }

    /**
     * HTML của một thư, để xem nguyên văn. Thư đến đã được lọc lúc lưu ({@code InboundHtmlSanitizer}); thư đi là bản ta tự
     * dựng. Controller vẫn gắn CSP và hiển thị trong iframe sandbox ở web — hai lớp phòng thủ.
     */
    @Transactional(readOnly = true)
    public String messageHtml(Integer messageId) {
        CrmMessage m = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thư " + messageId));
        return m.getHtml() == null ? "" : m.getHtml();
    }

    /**
     * Thư đến do người lạ gửi: chỉ trả CHỮ THUẦN, cắt ngắn, không bao giờ trả HTML gốc ra API timeline.
     * WHY: HTML của người lạ có thể chứa mã độc; hiển thị đầy đủ (đã lọc, trong iframe sandbox) làm ở bước 3.
     */
    private String plainPreview(CrmMessage m) {
        String text = m.getTextBody() != null && !m.getTextBody().isBlank()
                ? m.getTextBody() : EmailLayout.toPlainText(m.getHtml());
        // Tin Zalo/WhatsApp tối đa 2.000/4.096 ký tự: đủ ngắn để trả nguyên, nếu không khung đọc không có chỗ nào xem được phần sau.
        int max = "WHATSAPP".equals(m.getChannel()) ? 4_096 : "ZALO".equals(m.getChannel()) ? 2_000 : TIMELINE_DETAIL_MAX;
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    private static boolean wants(Set<String> kinds, String kind) {
        return kinds == null || kinds.isEmpty() || kinds.contains(kind);
    }

    private NoteView toView(CrmNote n) {
        return new NoteView(n.getId(), n.getType(), n.getContent(), n.getAuthorUserId(), n.getOccurredAt());
    }

    private TaskView toView(CrmTask t) {
        return new TaskView(t.getId(), t.getContactId(), t.getTitle(), t.getDueAt(), t.getAssigneeUserId(), t.getDoneAt());
    }
}
