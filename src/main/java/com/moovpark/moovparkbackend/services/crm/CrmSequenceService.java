package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.CreateSequence;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.EnrollContacts;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.StepInput;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.UpdateSequence;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.EnrollResult;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.EnrollSkip;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.EnrollmentRow;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceDetail;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceRow;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceStats;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceStepStats;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceStepView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmSequence;
import com.moovpark.moovparkbackend.models.CrmSequenceEnrollment;
import com.moovpark.moovparkbackend.models.CrmSequenceStep;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceChannel;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmSequenceEnrollmentRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceStepRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chuỗi chăm sóc khách (Phase 7a MANUAL + 7b AUTO_EMAIL). API quản lý gọi {@link #requireEnabled()} để bật cờ là bật cả
 * cụm, không nửa bật nửa tắt. Các hook nội bộ {@code stopOpenForContact}/{@code onCustomerReply} cố ý KHÔNG kiểm cờ: dữ
 * liệu cũ vẫn phải được dọn khi tính năng đã tắt trên máy chủ.
 *
 * <p>Phạm vi: danh sách chuỗi ai trong CRM cũng xem; sửa/archiv do người tạo hoặc admin. Đăng ký khách do sales/admin;
 * sales chỉ đăng ký khách mình phụ trách, giám đốc nước được đăng ký khách trong nước mình. Danh sách lượt và thao tác
 * pause/resume/stop đi qua {@link CrmAccessGuard} nên khách ngoài phạm vi trả 404 như không tồn tại.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmSequenceService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_STEPS = 30;
    public static final int MAX_ENROLL = 100;

    private static final String SEQUENCE_SELECT = """
            SELECT s.id, s.name, s.description, s.kind, s.status, s.version, s.created_by_user_id,
                   u.full_name AS created_by_name, s.created_at, s.updated_at, s.archived_at,
                   (SELECT count(*) FROM crm_sequence_steps st WHERE st.sequence_id = s.id) AS step_count,
                   (SELECT count(*) FROM crm_sequence_enrollments e WHERE e.sequence_id = s.id
                        AND e.status = 'ACTIVE') AS active_enrollments,
                   (SELECT count(*) FROM crm_sequence_enrollments e WHERE e.sequence_id = s.id
                        AND e.status IN ('ACTIVE', 'PAUSED')) AS open_enrollments
              FROM crm_sequences s
              LEFT JOIN users u ON u.id = s.created_by_user_id
            """;

    private static final String ENROLLMENT_SELECT = """
            SELECT e.id, e.sequence_id, e.contact_id, c.center_name, c.contact_name, c.country,
                   e.status, e.close_reason, e.pause_reason, e.paused_at, e.paused_until,
                   e.current_step_no, e.next_run_at, e.enrolled_by_user_id, u.full_name AS enrolled_by_name,
                   c.owner_user_id, e.created_at, e.closed_at,
                   (SELECT count(*) FROM crm_sequence_steps st WHERE st.sequence_id = e.sequence_id) AS step_count
              FROM crm_sequence_enrollments e
              JOIN crm_contacts c ON c.id = e.contact_id
              LEFT JOIN users u ON u.id = e.enrolled_by_user_id
            """;

    private final CrmSequenceRepository sequenceRepository;
    private final CrmSequenceStepRepository stepRepository;
    private final CrmSequenceEnrollmentRepository enrollmentRepository;
    private final CrmContactRepository contactRepository;
    private final CrmSequenceConfig config;
    private final CrmMarkets markets;
    private final CrmTemplateService templateService;
    private final CrmAccessGuard guard;
    private final CrmAuditService auditService;
    private final NamedParameterJdbcTemplate jdbc;

    public void requireEnabled() {
        if (!config.enabled()) {
            throw new BusinessException("CRM_SEQUENCE_DISABLED", "Chuỗi chăm sóc chưa được bật trên máy chủ này");
        }
    }

    // ------------------------------------------------------------------ chuỗi

    @Transactional(readOnly = true)
    public PageResult<SequenceRow> list(boolean archived, String q, int page, int size) {
        requireEnabled();
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("status", (archived ? CrmSequenceStatus.ARCHIVED : CrmSequenceStatus.ACTIVE).name());
        StringBuilder where = new StringBuilder(" WHERE s.status = :status");
        if (q != null && !q.isBlank()) {
            where.append(" AND (lower(s.name) LIKE :q OR lower(coalesce(s.description, '')) LIKE :q)");
            p.addValue("q", "%" + q.trim().toLowerCase() + "%");
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM crm_sequences s" + where, p, Long.class);
        p.addValue("limit", safeSize).addValue("offset", (long) safePage * safeSize);
        List<SequenceRow> rows = jdbc.query(SEQUENCE_SELECT + where
                        + " ORDER BY s.updated_at DESC, s.id DESC LIMIT :limit OFFSET :offset",
                p, CrmSequenceService::mapSequence);
        return new PageResult<>(rows, safePage, safeSize, total == null ? 0 : total);
    }

    @Transactional
    public SequenceDetail create(CreateSequence request, User actor) {
        requireEnabled();
        validateSteps(request.steps());
        String name = cleanName(request.name());
        CrmSequence sequence = sequenceRepository.saveAndFlush(CrmSequence.builder()
                .name(name).description(cleanDescription(request.description()))
                .kind(kindOf(request.steps())).status(CrmSequenceStatus.ACTIVE)
                .createdByUserId(actor.getId()).build());
        saveSteps(sequence.getId(), request.steps());
        auditService.record(CrmAuditService.SEQUENCE_CREATED, actor.getId(), null, null,
                Map.of("sequenceId", sequence.getId(), "steps", request.steps().size()));
        return detail(sequence.getId());
    }

    @Transactional(readOnly = true)
    public SequenceDetail detail(Integer id) {
        requireEnabled();
        CrmSequence sequence = sequenceOr404(id);
        List<SequenceStepView> steps = stepRepository.findBySequenceIdOrderByStepNoAsc(id).stream()
                .map(s -> new SequenceStepView(s.getId(), s.getStepNo(), s.getKind(), s.getChannel(),
                        s.getTitle(), s.getDelayWorkingDays(), s.getTemplateId(), s.getThreadMode()))
                .toList();
        return new SequenceDetail(sequenceRow(sequence.getId()), steps, stats(id, 30));
    }

    @Transactional
    public SequenceDetail update(Integer id, UpdateSequence request, User actor) {
        requireEnabled();
        CrmSequence sequence = sequenceLockedOr404(id);
        requireEditable(sequence, actor);
        if (sequence.isArchived()) {
            throw new BusinessException("CRM_SEQUENCE_ARCHIVED", "Chuỗi đã lưu trữ, không sửa được");
        }
        if (request.expectedVersion() == null || !request.expectedVersion().equals(sequence.getVersion())) {
            throw new ConflictException("CRM_SEQUENCE_CONFLICT", "Chuỗi vừa được người khác sửa. Hãy tải lại rồi thử lại");
        }
        boolean stepsChanged = request.steps() != null;
        if (stepsChanged) {
            validateSteps(request.steps());
            if (enrollmentRepository.countBySequenceId(id) > 0) {
                throw new BusinessException("CRM_SEQUENCE_HAS_ENROLLMENTS",
                        "Chuỗi đã có khách đăng ký; không đổi bước được để giữ lịch sử");
            }
            stepRepository.deleteBySequenceId(id);
            // Flush deletes trước khi insert bước mới: Hibernate có thể xếp insert trước delete, đụng UNIQUE(sequence, step_no).
            stepRepository.flush();
        }
        sequence.setName(cleanName(request.name()));
        sequence.setDescription(cleanDescription(request.description()));
        if (stepsChanged) sequence.setKind(kindOf(request.steps()));
        try {
            sequenceRepository.saveAndFlush(sequence);
            if (stepsChanged) saveSteps(id, request.steps());
        } catch (OptimisticLockingFailureException conflict) {
            throw new ConflictException("CRM_SEQUENCE_CONFLICT", "Chuỗi vừa được người khác sửa. Hãy tải lại rồi thử lại");
        }
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("sequenceId", id);
        detail.put("stepsChanged", stepsChanged);
        auditService.record(CrmAuditService.SEQUENCE_UPDATED, actor.getId(), null, null, detail);
        return detail(id);
    }

    @Transactional
    public SequenceDetail archive(Integer id, User actor) {
        requireEnabled();
        CrmSequence sequence = sequenceLockedOr404(id);
        requireEditable(sequence, actor);
        LocalDateTime now = LocalDateTime.now();
        boolean changed = !sequence.isArchived();
        if (changed) {
            sequence.setStatus(CrmSequenceStatus.ARCHIVED);
            sequence.setArchivedAt(now);
            try {
                sequenceRepository.saveAndFlush(sequence);
            } catch (OptimisticLockingFailureException conflict) {
                throw new ConflictException("CRM_SEQUENCE_CONFLICT",
                        "Chuỗi vừa được người khác sửa. Hãy tải lại rồi thử lại");
            }
        }
        // Dừng mọi lượt đang mở: chuỗi đã lưu trữ thì không được tạo thêm việc nữa. Gọi cả khi đã ARCHIVED để dọn
        // dữ liệu lệch (lượt mở còn sót) mà không tạo thêm nhật ký rỗng.
        int stopped = enrollmentRepository.stopOpenForSequence(id, CrmSequenceCloseReason.ARCHIVED, now);
        if (changed || stopped > 0) {
            auditService.record(CrmAuditService.SEQUENCE_ARCHIVED, actor.getId(), null, null,
                    Map.of("sequenceId", id, "stoppedEnrollments", stopped));
        }
        return detail(id);
    }

    @Transactional
    public SequenceDetail duplicate(Integer id, User actor) {
        requireEnabled();
        CrmSequence source = sequenceOr404(id);
        if (source.getKind() == CrmSequenceKind.AUTO_EMAIL && !config.autoEmail()) {
            throw new BusinessException("CRM_SEQUENCE_AUTO_EMAIL_DISABLED",
                    "Bước tự động gửi thư chưa được bật trên máy chủ này");
        }
        String copyName = source.getName() + " (bản sao)";
        if (copyName.length() > 160) copyName = copyName.substring(0, 160);
        CrmSequence copy = sequenceRepository.saveAndFlush(CrmSequence.builder()
                .name(copyName).description(source.getDescription())
                .kind(source.getKind()).status(CrmSequenceStatus.ACTIVE)
                .createdByUserId(actor.getId()).build());
        List<StepInput> inputs = stepRepository.findBySequenceIdOrderByStepNoAsc(id).stream()
                .map(s -> new StepInput(s.getTitle(), s.getChannel(), s.getDelayWorkingDays(), s.getKind(),
                        s.getTemplateId(), s.getThreadMode()))
                .toList();
        saveSteps(copy.getId(), inputs);
        auditService.record(CrmAuditService.SEQUENCE_CREATED, actor.getId(), null, null,
                Map.of("sequenceId", copy.getId(), "copiedFrom", id));
        return detail(copy.getId());
    }

    // ------------------------------------------------------------------ đăng ký

    @Transactional
    public EnrollResult enroll(Integer sequenceId, EnrollContacts request, User actor) {
        requireEnabled();
        // Khoá chuỗi trước khi kiểm archived/đọc bước: archive và enroll không thể chen vào giữa nhau.
        CrmSequence sequence = sequenceLockedOr404(sequenceId);
        if (sequence.isArchived()) {
            throw new BusinessException("CRM_SEQUENCE_ARCHIVED", "Chuỗi đã lưu trữ, không đăng ký thêm khách");
        }
        if (sequence.getKind() == CrmSequenceKind.AUTO_EMAIL && !config.autoEmail()) {
            throw new BusinessException("CRM_SEQUENCE_AUTO_EMAIL_DISABLED",
                    "Bước tự động gửi thư chưa được bật trên máy chủ này");
        }
        if (!CrmAccess.canEnrollSequence(actor)) {
            throw new ForbiddenException("Chỉ sales hoặc admin được đăng ký khách vào chuỗi");
        }
        Set<Integer> wanted = new LinkedHashSet<>();
        for (Integer contactId : request.contactIds()) {
            if (contactId != null) wanted.add(contactId);
        }
        if (wanted.size() > MAX_ENROLL) {
            throw new BusinessException("CRM_SEQUENCE_ENROLL_LIMIT", "Mỗi lần chỉ đăng ký tối đa " + MAX_ENROLL + " khách");
        }
        if (wanted.isEmpty()) return new EnrollResult(sequenceId, 0, List.of());
        CrmSequenceStep first = stepRepository.findBySequenceIdAndStepNo(sequenceId, 1)
                .orElseThrow(() -> new BusinessException("CRM_SEQUENCE_STEPS_REQUIRED", "Chuỗi chưa có bước nào"));
        CrmScope scope = guard.scopeOf(actor);
        List<EnrollSkip> skipped = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        // Một query tải cả lô khách theo phạm vi, một query tải các lượt đang mở của lô.
        List<CrmContact> contacts = contactRepository.findAll(CrmContactSpecs.visibleTo(scope)
                .and((root, query, cb) -> root.get("id").in(wanted)));
        Map<Integer, CrmContact> byId = contacts.stream().collect(Collectors.toMap(CrmContact::getId, c -> c));
        Set<Integer> openContactIds = enrollmentRepository.findByContactIdInAndStatusIn(wanted, OPEN_STATUSES)
                .stream().map(CrmSequenceEnrollment::getContactId).collect(Collectors.toSet());

        List<CrmContact> eligible = new ArrayList<>();
        for (Integer contactId : wanted) {
            CrmContact contact = byId.get(contactId);
            if (contact == null) {
                skipped.add(new EnrollSkip(contactId, "NOT_FOUND"));
                continue;
            }
            if (contact.getErasedAt() != null) {
                skipped.add(new EnrollSkip(contactId, "CONTACT_ERASED"));
                continue;
            }
            if (contact.getStage() != null && contact.getStage().isClosed()) {
                skipped.add(new EnrollSkip(contactId, "CONTACT_CLOSED"));
                continue;
            }
            boolean manager = scope.admin() || scope.canReassignIn(contact.getCountry());
            if (!manager && !actor.getId().equals(contact.getOwnerUserId())) {
                skipped.add(new EnrollSkip(contactId, "NOT_OWNER"));
                continue;
            }
            if (openContactIds.contains(contactId)) {
                skipped.add(new EnrollSkip(contactId, "ALREADY_ENROLLED"));
                continue;
            }
            eligible.add(contact);
        }

        int enrolled = 0;
        if (!eligible.isEmpty()) {
            MapSqlParameterSource[] batch = new MapSqlParameterSource[eligible.size()];
            for (int i = 0; i < eligible.size(); i++) {
                CrmContact contact = eligible.get(i);
                batch[i] = new MapSqlParameterSource()
                        .addValue("sequenceId", sequenceId)
                        .addValue("contactId", contact.getId())
                        .addValue("nextRunAt", Timestamp.valueOf(
                                dueFor(contact.getCountry(), now, first.getDelayWorkingDays())))
                        .addValue("actorId", actor.getId());
            }
            // ON CONFLICT thay cho check-rồi-insert: hai request cùng enroll một khách thì một bên thắng,
            // bên kia nhận 0 dòng và bị bỏ qua — không rollback cả lô 100.
            int[] inserted = jdbc.batchUpdate("""
                    INSERT INTO crm_sequence_enrollments
                        (sequence_id, contact_id, status, current_step_no, next_run_at, enrolled_by_user_id, created_at, updated_at)
                    VALUES (:sequenceId, :contactId, 'ACTIVE', 0, :nextRunAt, :actorId, now(), now())
                    ON CONFLICT DO NOTHING
                    """, batch);
            for (int i = 0; i < inserted.length; i++) {
                if (inserted[i] > 0) {
                    enrolled++;
                } else {
                    skipped.add(new EnrollSkip(eligible.get(i).getId(), "ALREADY_ENROLLED"));
                }
            }
        }
        if (enrolled > 0) {
            auditService.record(CrmAuditService.SEQUENCE_ENROLLED, actor.getId(), null, null,
                    Map.of("sequenceId", sequenceId, "enrolled", enrolled, "skipped", skipped.size()));
        }
        return new EnrollResult(sequenceId, enrolled, skipped);
    }

    @Transactional(readOnly = true)
    public PageResult<EnrollmentRow> enrollments(Integer sequenceId, CrmSequenceEnrollmentStatus status, String q,
                                                 boolean mine, User viewer, int page, int size) {
        requireEnabled();
        sequenceOr404(sequenceId);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        MapSqlParameterSource p = new MapSqlParameterSource("sequenceId", sequenceId).addValue("viewer", viewer.getId());
        StringBuilder where = new StringBuilder(" WHERE e.sequence_id = :sequenceId");
        where.append(CrmScopeSql.contacts(guard.scopeOf(viewer), p, "c"));
        if (status != null) {
            where.append(" AND e.status = :status");
            p.addValue("status", status.name());
        }
        if (q != null && !q.isBlank()) {
            where.append(" AND (lower(c.center_name) LIKE :q OR lower(c.contact_name) LIKE :q)");
            p.addValue("q", "%" + q.trim().toLowerCase() + "%");
        }
        if (mine) {
            where.append(" AND (e.enrolled_by_user_id = :viewer OR c.owner_user_id = :viewer)");
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM crm_sequence_enrollments e "
                + "JOIN crm_contacts c ON c.id = e.contact_id" + where, p, Long.class);
        p.addValue("limit", safeSize).addValue("offset", (long) safePage * safeSize);
        List<EnrollmentRow> rows = jdbc.query(ENROLLMENT_SELECT + where
                        + " ORDER BY e.created_at DESC, e.id DESC LIMIT :limit OFFSET :offset",
                p, CrmSequenceService::mapEnrollment);
        return new PageResult<>(rows, safePage, safeSize, total == null ? 0 : total);
    }

    @Transactional(readOnly = true)
    public SequenceStats stats(Integer sequenceId, int days) {
        requireEnabled();
        sequenceOr404(sequenceId);
        int window = Math.min(Math.max(days, 1), 365);
        MapSqlParameterSource p = new MapSqlParameterSource("id", sequenceId);
        Map<String, Long> byStatus = new LinkedHashMap<>();
        jdbc.query("SELECT status, count(*) AS n FROM crm_sequence_enrollments WHERE sequence_id = :id GROUP BY status",
                p, rs -> {
                    byStatus.put(rs.getString("status"), rs.getLong("n"));
                });
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long finished = byStatus.getOrDefault("FINISHED", 0L);
        long stopped = byStatus.getOrDefault("STOPPED", 0L);
        long active = byStatus.getOrDefault("ACTIVE", 0L);
        long paused = byStatus.getOrDefault("PAUSED", 0L);
        LocalDateTime from = LocalDateTime.now().minusDays(window);
        p.addValue("from", Timestamp.valueOf(from));
        Long enrolledLastDays = jdbc.queryForObject("SELECT count(*) FROM crm_sequence_enrollments "
                + "WHERE sequence_id = :id AND created_at >= :from", p, Long.class);
        Long tasksCreated = jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs r "
                + "JOIN crm_sequence_enrollments e ON e.id = r.enrollment_id "
                + "WHERE e.sequence_id = :id AND r.task_id IS NOT NULL", p, Long.class);
        Long tasksDone = jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs r "
                + "JOIN crm_sequence_enrollments e ON e.id = r.enrollment_id "
                + "JOIN crm_tasks t ON t.id = r.task_id "
                + "WHERE e.sequence_id = :id AND t.done_at IS NOT NULL", p, Long.class);
        Long tasksCreatedLastDays = jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs r "
                + "JOIN crm_sequence_enrollments e ON e.id = r.enrollment_id "
                + "WHERE e.sequence_id = :id AND r.task_id IS NOT NULL AND r.created_at >= :from", p, Long.class);
        Long tasksDoneLastDays = jdbc.queryForObject("SELECT count(*) FROM crm_sequence_step_runs r "
                + "JOIN crm_sequence_enrollments e ON e.id = r.enrollment_id "
                + "JOIN crm_tasks t ON t.id = r.task_id "
                + "WHERE e.sequence_id = :id AND t.done_at IS NOT NULL AND t.done_at >= :from", p, Long.class);
        Long replied = jdbc.queryForObject("SELECT count(*) FROM crm_sequence_enrollments "
                + "WHERE sequence_id = :id AND close_reason = 'REPLIED'", p, Long.class);
        Map<String, Integer> closeReasons = new LinkedHashMap<>();
        jdbc.query("SELECT close_reason, count(*) AS n FROM crm_sequence_enrollments "
                + "WHERE sequence_id = :id AND close_reason IS NOT NULL GROUP BY close_reason ORDER BY close_reason",
                p, rs -> {
                    closeReasons.put(rs.getString("close_reason"), rs.getInt("n"));
                });
        long closed = finished + stopped;
        Double finishRate = closed == 0 ? null : Math.round(finished * 10000.0 / closed) / 10000.0;

        // Số liệu thư tự động: một câu cho toàn chuỗi, một câu cho từng bước (kể cả bước MANUAL với toàn 0). Mọi mốc đếm
        // trên thư thật (opened_at, clicked_at, replied_at, bounced_at...) nên webhook lặp không làm số liệu nhảy.
        EmailStats totals = emailStats(sequenceId);
        List<SequenceStepStats> stepStats = jdbc.query("""
                        SELECT s.id, s.step_no, s.kind, s.title,
                               count(m.id) FILTER (WHERE m.status IN ('SENT', 'DELIVERED', 'BOUNCED', 'COMPLAINED')) AS sent,
                               count(m.id) FILTER (WHERE m.delivered_at IS NOT NULL) AS delivered,
                               count(m.id) FILTER (WHERE m.opened_at IS NOT NULL) AS opened,
                               count(m.id) FILTER (WHERE m.clicked_at IS NOT NULL) AS clicked,
                               count(m.id) FILTER (WHERE m.replied_at IS NOT NULL) AS replied,
                               count(m.id) FILTER (WHERE m.bounced_at IS NOT NULL) AS bounced,
                               count(m.id) FILTER (WHERE m.complained_at IS NOT NULL) AS complained,
                               count(m.id) FILTER (WHERE m.unsubscribed_at IS NOT NULL) AS unsubscribed
                        FROM crm_sequence_steps s
                        LEFT JOIN crm_sequence_step_runs r ON r.step_id = s.id
                        LEFT JOIN crm_messages m ON m.id = r.message_id
                        WHERE s.sequence_id = :id
                        GROUP BY s.id, s.step_no, s.kind, s.title
                        ORDER BY s.step_no
                        """, p, (rs, n) -> new SequenceStepStats(rs.getInt("id"), rs.getInt("step_no"),
                        CrmSequenceKind.valueOf(rs.getString("kind")), rs.getString("title"),
                        rs.getLong("sent"), rs.getLong("delivered"), rs.getLong("opened"), rs.getLong("clicked"),
                        rs.getLong("replied"), rs.getLong("bounced"), rs.getLong("complained"),
                        rs.getLong("unsubscribed"), rate(rs.getLong("replied"), rs.getLong("sent"))));
        return new SequenceStats(total, active, paused, finished, stopped, window,
                enrolledLastDays == null ? 0 : enrolledLastDays,
                tasksCreated == null ? 0 : tasksCreated, tasksDone == null ? 0 : tasksDone,
                tasksCreatedLastDays == null ? 0 : tasksCreatedLastDays,
                tasksDoneLastDays == null ? 0 : tasksDoneLastDays,
                replied == null ? 0 : replied, finishRate, closeReasons,
                totals.sent(), totals.delivered(), totals.opened(), totals.clicked(), totals.replied(),
                totals.bounced(), totals.complained(), totals.unsubscribed(),
                rate(totals.replied(), totals.sent()), stepStats);
    }

    private record EmailStats(long sent, long delivered, long opened, long clicked, long replied,
                              long bounced, long complained, long unsubscribed) {
    }

    private EmailStats emailStats(Integer sequenceId) {
        MapSqlParameterSource p = new MapSqlParameterSource("id", sequenceId);
        return jdbc.queryForObject("""
                SELECT count(m.id) FILTER (WHERE m.status IN ('SENT', 'DELIVERED', 'BOUNCED', 'COMPLAINED')) AS sent,
                       count(m.id) FILTER (WHERE m.delivered_at IS NOT NULL) AS delivered,
                       count(m.id) FILTER (WHERE m.opened_at IS NOT NULL) AS opened,
                       count(m.id) FILTER (WHERE m.clicked_at IS NOT NULL) AS clicked,
                       count(m.id) FILTER (WHERE m.replied_at IS NOT NULL) AS replied,
                       count(m.id) FILTER (WHERE m.bounced_at IS NOT NULL) AS bounced,
                       count(m.id) FILTER (WHERE m.complained_at IS NOT NULL) AS complained,
                       count(m.id) FILTER (WHERE m.unsubscribed_at IS NOT NULL) AS unsubscribed
                FROM crm_messages m
                JOIN crm_sequence_enrollments e ON e.id = m.sequence_enrollment_id
                WHERE e.sequence_id = :id
                """, p, (rs, n) -> new EmailStats(rs.getLong("sent"), rs.getLong("delivered"),
                rs.getLong("opened"), rs.getLong("clicked"), rs.getLong("replied"), rs.getLong("bounced"),
                rs.getLong("complained"), rs.getLong("unsubscribed")));
    }

    private static Double rate(long numerator, long denominator) {
        return denominator == 0 ? null : Math.round(numerator * 10000.0 / denominator) / 10000.0;
    }

    // ------------------------------------------------------------------ thao tác một lượt

    @Transactional
    public EnrollmentRow pause(Long enrollmentId, User actor) {
        requireEnabled();
        EnrollmentContext ctx = enrollmentContext(enrollmentId, actor);
        requireEnrollmentManager(ctx, actor);
        if (ctx.enrollment().getStatus() == CrmSequenceEnrollmentStatus.PAUSED) {
            if (ctx.enrollment().getPauseReason() == CrmSequencePauseReason.AUTO_REPLY) {
                // Sales chủ động pause trong lúc máy đang tạm dừng vì thư tự động: chuyển thành pause tay để job
                // KHÔNG tự mở lại sau 5 ngày làm việc.
                ctx.enrollment().setPauseReason(CrmSequencePauseReason.MANUAL);
                ctx.enrollment().setPausedAt(LocalDateTime.now());
                ctx.enrollment().setPausedUntil(null);
                enrollmentRepository.saveAndFlush(ctx.enrollment());
                auditService.record(CrmAuditService.SEQUENCE_PAUSED, actor.getId(), ctx.contact().getId(), null,
                        Map.of("sequenceId", ctx.enrollment().getSequenceId(), "enrollmentId", enrollmentId,
                                "convertedFrom", "AUTO_REPLY"));
            }
            return enrollmentRow(enrollmentId);
        }
        if (ctx.enrollment().getStatus() != CrmSequenceEnrollmentStatus.ACTIVE) {
            throw new BusinessException("CRM_SEQUENCE_ENROLLMENT_NOT_ACTIVE", "Chỉ lượt đang chạy mới tạm dừng được");
        }
        ctx.enrollment().setStatus(CrmSequenceEnrollmentStatus.PAUSED);
        ctx.enrollment().setPauseReason(CrmSequencePauseReason.MANUAL);
        ctx.enrollment().setPausedAt(LocalDateTime.now());
        ctx.enrollment().setPausedUntil(null);
        enrollmentRepository.saveAndFlush(ctx.enrollment());
        auditService.record(CrmAuditService.SEQUENCE_PAUSED, actor.getId(), ctx.contact().getId(), null,
                Map.of("sequenceId", ctx.enrollment().getSequenceId(), "enrollmentId", enrollmentId));
        return enrollmentRow(enrollmentId);
    }

    @Transactional
    public EnrollmentRow resume(Long enrollmentId, User actor) {
        requireEnabled();
        EnrollmentContext ctx = enrollmentContext(enrollmentId, actor);
        requireEnrollmentManager(ctx, actor);
        if (ctx.enrollment().getStatus() == CrmSequenceEnrollmentStatus.ACTIVE) {
            return enrollmentRow(enrollmentId);
        }
        if (ctx.enrollment().getStatus() != CrmSequenceEnrollmentStatus.PAUSED) {
            throw new BusinessException("CRM_SEQUENCE_ENROLLMENT_CLOSED", "Lượt này đã kết thúc, không mở lại được");
        }
        ctx.enrollment().setStatus(CrmSequenceEnrollmentStatus.ACTIVE);
        ctx.enrollment().setPauseReason(null);
        ctx.enrollment().setPausedAt(null);
        ctx.enrollment().setPausedUntil(null);
        enrollmentRepository.saveAndFlush(ctx.enrollment());
        auditService.record(CrmAuditService.SEQUENCE_RESUMED, actor.getId(), ctx.contact().getId(), null,
                Map.of("sequenceId", ctx.enrollment().getSequenceId(), "enrollmentId", enrollmentId));
        return enrollmentRow(enrollmentId);
    }

    @Transactional
    public EnrollmentRow stop(Long enrollmentId, User actor) {
        requireEnabled();
        EnrollmentContext ctx = enrollmentContext(enrollmentId, actor);
        requireEnrollmentManager(ctx, actor);
        if (ctx.enrollment().getStatus() == CrmSequenceEnrollmentStatus.STOPPED) {
            return enrollmentRow(enrollmentId);
        }
        if (ctx.enrollment().getStatus() == CrmSequenceEnrollmentStatus.FINISHED) {
            throw new BusinessException("CRM_SEQUENCE_ENROLLMENT_CLOSED", "Lượt này đã chạy xong");
        }
        LocalDateTime now = LocalDateTime.now();
        ctx.enrollment().setStatus(CrmSequenceEnrollmentStatus.STOPPED);
        ctx.enrollment().setCloseReason(CrmSequenceCloseReason.MANUAL);
        ctx.enrollment().setClosedAt(now);
        ctx.enrollment().setPauseReason(null);
        ctx.enrollment().setPausedAt(null);
        ctx.enrollment().setPausedUntil(null);
        enrollmentRepository.saveAndFlush(ctx.enrollment());
        auditService.record(CrmAuditService.SEQUENCE_STOPPED, actor.getId(), ctx.contact().getId(), null,
                Map.of("sequenceId", ctx.enrollment().getSequenceId(), "enrollmentId", enrollmentId,
                        "reason", "MANUAL"));
        return enrollmentRow(enrollmentId);
    }

    // ------------------------------------------------------------------ hook thư đến / runner

    /**
     * Khách trả lời: thư thật dừng mọi chuỗi đang mở (ưu tiên cả trung tâm nếu resolve được account); thư tự động
     * (vắng mặt) chỉ tạm dừng 5 ngày làm việc. Gọi trong transaction của service nhận thư.
     */
    @Transactional
    public void onCustomerReply(Integer contactId, boolean autoReply, LocalDateTime at) {
        CrmContact contact = contactRepository.findById(contactId).orElse(null);
        if (contact == null) return;
        if (autoReply) {
            LocalDateTime until = dueFor(contact.getCountry(), at, 5);
            int paused = enrollmentRepository.pauseOpenForAutoReply(contactId, at, until);
            if (paused > 0) {
                auditService.record(CrmAuditService.SEQUENCE_PAUSED, null, contactId, null,
                        Map.of("reason", "AUTO_REPLY", "pausedEnrollments", paused,
                                "pausedUntil", until.toString()));
            }
            return;
        }
        if (contact.getAccountId() != null) {
            stopOpenForAccount(contact.getAccountId(), CrmSequenceCloseReason.REPLIED, at);
        } else {
            stopOpenForContact(contactId, CrmSequenceCloseReason.REPLIED, at);
        }
    }

    /**
     * Dừng mọi lượt đang mở của một khách (GDPR, huỷ đăng ký, bounce, complaint). Không kiểm cờ bật: phải dọn được
     * lượt cũ kể cả khi tính năng đã bị tắt trên máy chủ.
     */
    @Transactional
    public int stopOpenForContact(Integer contactId, CrmSequenceCloseReason reason, LocalDateTime at) {
        int stopped = enrollmentRepository.stopOpenForContact(contactId, reason, at);
        if (stopped > 0) {
            auditService.record(CrmAuditService.SEQUENCE_STOPPED, null, contactId, null,
                    Map.of("reason", reason.name(), "stoppedEnrollments", stopped));
        }
        return stopped;
    }

    /**
     * Hook khi khách chuyển sang giai đoạn đóng (WON/LOST). Gọi ngay trong transaction đổi giai đoạn, không chờ runner tick:
     * một lượt ACTIVE hẹn 10 ngày sau vẫn đang giữ partial unique index và chặn khách vào chuỗi mới.
     */
    @Transactional
    public int onContactStageClosed(Integer contactId, CrmSequenceCloseReason reason) {
        return stopOpenForContact(contactId, reason, LocalDateTime.now());
    }

    /** Như trên cho cả trung tâm/account (một người cùng trung tâm trả lời hoặc bị chặn). */
    @Transactional
    public int stopOpenForAccount(Integer accountId, CrmSequenceCloseReason reason, LocalDateTime at) {
        int stopped = enrollmentRepository.stopOpenForAccount(accountId, reason, at);
        if (stopped > 0) {
            auditService.record(CrmAuditService.SEQUENCE_STOPPED, null, null, null,
                    Map.of("reason", reason.name(), "accountId", accountId, "stoppedEnrollments", stopped));
        }
        return stopped;
    }

    /** Runner gọi đầu mỗi tick: lượt tạm dừng do thư tự động đã tới hạn thì mở lại. */
    @Transactional
    public int resumeAutoPaused(LocalDateTime now) {
        int resumed = enrollmentRepository.resumeAutoPaused(now);
        if (resumed > 0) {
            auditService.record(CrmAuditService.SEQUENCE_RESUMED, null, null, null,
                    Map.of("reason", "AUTO_REPLY_EXPIRED", "resumedEnrollments", resumed));
        }
        return resumed;
    }

    /** Hạn của một bước theo lịch làm việc của nước khách, đổi về giờ máy chủ để lưu DB. */
    public LocalDateTime dueFor(String country, LocalDateTime from, int delayWorkingDays) {
        var calendar = markets.calendarFor(country);
        var instant = calendar.plusWorkingDays(from.atZone(ZoneId.systemDefault()).toInstant(), delayWorkingDays);
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    // ------------------------------------------------------------------ nội bộ

    private static final Set<CrmSequenceEnrollmentStatus> OPEN_STATUSES =
            Set.of(CrmSequenceEnrollmentStatus.ACTIVE, CrmSequenceEnrollmentStatus.PAUSED);

    private record EnrollmentContext(CrmSequenceEnrollment enrollment, CrmContact contact) {
    }

    private EnrollmentContext enrollmentContext(Long enrollmentId, User actor) {
        CrmSequenceEnrollment enrollment = enrollmentRepository.lockById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lượt chuỗi " + enrollmentId));
        // requireContact trả 404 cho khách ngoài phạm vi, không để lộ id của vùng khác.
        CrmContact contact = guard.requireContact(enrollment.getContactId(), actor);
        return new EnrollmentContext(enrollment, contact);
    }

    private void requireEnrollmentManager(EnrollmentContext ctx, User actor) {
        boolean creator = actor.getId().equals(ctx.enrollment().getEnrolledByUserId());
        boolean owner = actor.getId().equals(ctx.contact().getOwnerUserId());
        if (!creator && !owner && !guard.scopeOf(actor).admin()) {
            throw new ForbiddenException("Chỉ người phụ trách, người đăng ký hoặc admin được đổi lượt chuỗi này");
        }
    }

    private CrmSequence sequenceOr404(Integer id) {
        return sequenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuỗi " + id));
    }

    private CrmSequence sequenceLockedOr404(Integer id) {
        return sequenceRepository.lockById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chuỗi " + id));
    }

    private void requireEditable(CrmSequence sequence, User actor) {
        if (!guard.scopeOf(actor).admin() && !actor.getId().equals(sequence.getCreatedByUserId())) {
            throw new ForbiddenException("Chỉ người tạo chuỗi hoặc admin được sửa chuỗi này");
        }
    }

    private void validateSteps(List<StepInput> steps) {
        if (steps == null || steps.isEmpty()) {
            throw new BusinessException("CRM_SEQUENCE_STEPS_REQUIRED", "Chuỗi cần ít nhất một bước");
        }
        if (steps.size() > MAX_STEPS) {
            throw new BusinessException("CRM_SEQUENCE_STEPS_LIMIT", "Mỗi chuỗi tối đa " + MAX_STEPS + " bước");
        }
        for (StepInput step : steps) {
            if (step == null) {
                throw new BusinessException("CRM_SEQUENCE_STEP_INVALID", "Bước chuỗi trống");
            }
            if (step.title() != null && step.title().trim().length() > 255) {
                throw new BusinessException("CRM_SEQUENCE_STEP_INVALID", "Tiêu đề bước tối đa 255 ký tự");
            }
            if (step.delayWorkingDays() == null || step.delayWorkingDays() < 0 || step.delayWorkingDays() > 30) {
                throw new BusinessException("CRM_SEQUENCE_DELAY_INVALID", "Độ trễ mỗi bước từ 0 đến 30 ngày làm việc");
            }
            CrmSequenceKind kind = step.kind() == null ? CrmSequenceKind.MANUAL : step.kind();
            if (kind == CrmSequenceKind.MANUAL) {
                if (step.channel() == null) {
                    throw new BusinessException("CRM_SEQUENCE_STEP_INVALID", "Bước thủ công thiếu kênh liên hệ");
                }
                if (step.title() == null || step.title().isBlank()) {
                    throw new BusinessException("CRM_SEQUENCE_STEP_INVALID", "Bước thủ công cần tiêu đề việc");
                }
                if (step.templateId() != null || step.threadMode() != null) {
                    throw new BusinessException("CRM_SEQUENCE_STEP_INVALID",
                            "Bước thủ công không dùng mẫu thư hay cách gửi tự động");
                }
            } else {
                // Chấp nhận cả client cũ gửi kênh EMAIL cho bước tự động; lưu chuẩn hoá thành null theo schema 7b.
                if (step.channel() != null && step.channel() != CrmSequenceChannel.EMAIL) {
                    throw new BusinessException("CRM_SEQUENCE_STEP_INVALID",
                            "Bước tự động chỉ dùng kênh EMAIL (hoặc để trống)");
                }
                if (step.templateId() == null || step.threadMode() == null) {
                    throw new BusinessException("CRM_SEQUENCE_STEP_INVALID",
                            "Bước tự động cần mẫu 1-1 và cách gửi Mở luồng/Trả lời");
                }
                if (!config.autoEmail()) {
                    throw new BusinessException("CRM_SEQUENCE_AUTO_EMAIL_DISABLED",
                            "Bước tự động gửi thư chưa được bật trên máy chủ này");
                }
                var template = templateService.requireUsable(step.templateId());
                if (template.getKind() != CrmTemplateKind.ONE_TO_ONE) {
                    throw new BusinessException("CRM_TEMPLATE_NOT_ONE_TO_ONE",
                            "Bước tự động chỉ dùng mẫu 1-1, không dùng mẫu chiến dịch");
                }
            }
        }
    }

    private void saveSteps(Integer sequenceId, List<StepInput> steps) {
        for (int i = 0; i < steps.size(); i++) {
            StepInput input = steps.get(i);
            CrmSequenceKind kind = input.kind() == null ? CrmSequenceKind.MANUAL : input.kind();
            String title = input.title() == null || input.title().isBlank()
                    ? "Bước tự động " + (i + 1) : input.title().trim();
            stepRepository.save(CrmSequenceStep.builder()
                    .sequenceId(sequenceId).stepNo(i + 1).kind(kind)
                    .channel(kind == CrmSequenceKind.MANUAL ? input.channel() : null)
                    .title(title)
                    .templateId(kind == CrmSequenceKind.AUTO_EMAIL ? input.templateId() : null)
                    .threadMode(kind == CrmSequenceKind.AUTO_EMAIL ? input.threadMode() : null)
                    .delayWorkingDays(input.delayWorkingDays()).build());
        }
    }

    private static CrmSequenceKind kindOf(List<StepInput> steps) {
        return steps.stream().anyMatch(s -> s != null && s.kind() == CrmSequenceKind.AUTO_EMAIL)
                ? CrmSequenceKind.AUTO_EMAIL : CrmSequenceKind.MANUAL;
    }

    private static String cleanName(String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty() || clean.length() > 160) {
            throw new BusinessException("CRM_SEQUENCE_NAME_INVALID", "Tên chuỗi phải từ 1 đến 160 ký tự");
        }
        return clean;
    }

    private static String cleanDescription(String description) {
        if (description == null) return null;
        String clean = description.trim();
        return clean.isEmpty() ? null : clean;
    }

    private SequenceRow sequenceRow(Integer id) {
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        List<SequenceRow> rows = jdbc.query(SEQUENCE_SELECT + " WHERE s.id = :id", p, CrmSequenceService::mapSequence);
        if (rows.isEmpty()) throw new ResourceNotFoundException("Không tìm thấy chuỗi " + id);
        return rows.get(0);
    }

    private EnrollmentRow enrollmentRow(Long id) {
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        List<EnrollmentRow> rows = jdbc.query(ENROLLMENT_SELECT + " WHERE e.id = :id", p,
                CrmSequenceService::mapEnrollment);
        if (rows.isEmpty()) throw new ResourceNotFoundException("Không tìm thấy lượt chuỗi " + id);
        return rows.get(0);
    }

    private static SequenceRow mapSequence(ResultSet rs, int rowNum) throws SQLException {
        return new SequenceRow(rs.getInt("id"), rs.getString("name"), rs.getString("description"),
                CrmSequenceKind.valueOf(rs.getString("kind")), CrmSequenceStatus.valueOf(rs.getString("status")),
                rs.getInt("version"), (Integer) rs.getObject("created_by_user_id"), rs.getString("created_by_name"),
                time(rs, "created_at"), time(rs, "updated_at"), time(rs, "archived_at"),
                rs.getLong("step_count"), rs.getLong("active_enrollments"), rs.getLong("open_enrollments"));
    }

    private static EnrollmentRow mapEnrollment(ResultSet rs, int rowNum) throws SQLException {
        String close = rs.getString("close_reason");
        String pause = rs.getString("pause_reason");
        return new EnrollmentRow(rs.getLong("id"), rs.getInt("sequence_id"), rs.getInt("contact_id"),
                rs.getString("center_name"), rs.getString("contact_name"), rs.getString("country"),
                CrmSequenceEnrollmentStatus.valueOf(rs.getString("status")),
                close == null ? null : CrmSequenceCloseReason.valueOf(close),
                pause == null ? null : CrmSequencePauseReason.valueOf(pause),
                time(rs, "paused_at"), time(rs, "paused_until"), rs.getInt("current_step_no"),
                rs.getLong("step_count"), time(rs, "next_run_at"), (Integer) rs.getObject("enrolled_by_user_id"),
                rs.getString("enrolled_by_name"), (Integer) rs.getObject("owner_user_id"),
                time(rs, "created_at"), time(rs, "closed_at"));
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
