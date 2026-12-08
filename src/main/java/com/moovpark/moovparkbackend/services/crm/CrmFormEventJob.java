package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.models.CrmFormSubmission;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormRepository;
import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gửi thư nhắc trước giờ sự kiện (Phase F2), 5 phút một lần.
 *
 * <p>Cùng khung với {@link CrmAssignmentJob}: luồng {@code @Scheduled} chỉ đẩy việc sang {@code crmLeadExecutor}, cờ
 * {@code running} chống chồng lần chạy, khoá advisory chọn một node.</p>
 *
 * <p><b>Gửi đúng một lần.</b> Mỗi (vé, mốc nhắc) là một dòng trong {@code crm_form_reminders_sent}; job CHIẾM dòng đó bằng
 * {@code INSERT ... ON CONFLICT DO NOTHING} rồi mới gửi. Hai node, hoặc một lần chạy lặp, chỉ một bên chiếm được. Đổi lại,
 * gửi lỗi sau khi đã chiếm thì không gửi bù: nhắc trùng làm phiền hơn nhắc thiếu, và staff vẫn có nút "Gửi lại vé".</p>
 *
 * <p><b>Ai không nhận.</b> Người đăng ký SAU mốc nhắc (đã trễ mốc đó), vé huỷ hoặc đang chờ, khách đã bị xoá GDPR hoặc không có
 * email thật. Nếu máy chủ nghỉ lâu làm nhiều mốc cùng quá hạn, chỉ gửi mốc sát giờ nhất: nhắc "còn 1 ngày" khi sự kiện bắt đầu
 * sau 30 phút là sai.</p>
 */
@Slf4j
@Component
public class CrmFormEventJob {

    private static final long LOCK_KEY = 0x43524D464F524D31L; // "CRMFORM1"
    /** Trần số thư mỗi lần chạy, để một lần chạy không giữ luồng SMTP quá lâu; phần còn lại làm ở lần sau (5 phút). */
    private static final int MAX_SENDS_PER_RUN = 300;
    private static final Duration LOOKAHEAD = Duration.ofDays(31);

    private final CrmFormRepository forms;
    private final CrmFormSubmissionRepository submissions;
    private final CrmContactRepository contacts;
    private final CrmFormEventService eventService;
    private final CrmFormMailer mailer;
    private final CrmFormConfig config;
    private final JdbcTemplate jdbc;
    private final TaskExecutor executor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public CrmFormEventJob(CrmFormRepository forms, CrmFormSubmissionRepository submissions, CrmContactRepository contacts,
                           CrmFormEventService eventService, CrmFormMailer mailer, CrmFormConfig config, JdbcTemplate jdbc,
                           @Qualifier("crmLeadExecutor") TaskExecutor executor) {
        this.forms = forms;
        this.submissions = submissions;
        this.contacts = contacts;
        this.eventService = eventService;
        this.mailer = mailer;
        this.config = config;
        this.jdbc = jdbc;
        this.executor = executor;
    }

    @Scheduled(fixedDelayString = "${app.crm.forms.job-delay-ms:300000}", initialDelayString = "${app.crm.forms.job-initial-delay-ms:60000}")
    public void remind() {
        if (!config.eventsEnabled()) return;
        if (!running.compareAndSet(false, true)) return;
        try {
            executor.execute(() -> {
                try {
                    runLocked();
                } catch (RuntimeException ex) {
                    log.error("CRM form reminder run failed: {}", ex.getClass().getSimpleName());
                    log.debug("CRM form reminder failure detail", ex);
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException rejected) {
            running.set(false);
        }
    }

    private void runLocked() {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            boolean locked;
            try (var st = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                st.setLong(1, LOCK_KEY);
                try (var rs = st.executeQuery()) {
                    rs.next();
                    locked = rs.getBoolean(1);
                }
            }
            if (!locked) return null;
            try {
                int n = processDue(OffsetDateTime.now());
                if (n > 0) log.info("CRM form reminders: {} sent", n);
            } finally {
                try (var st = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    st.setLong(1, LOCK_KEY);
                    st.execute();
                }
            }
            return null;
        });
    }

    /**
     * Gửi mọi thư nhắc đã tới hạn tại {@code now}. Public để test gọi trực tiếp với giờ giả.
     *
     * @return số thư đã gửi
     */
    public int processDue(OffsetDateTime now) {
        if (!config.eventsEnabled()) return 0;
        int sent = 0;
        for (CrmForm form : forms.upcomingEvents(now, now.plus(LOOKAHEAD))) {
            if (sent >= MAX_SENDS_PER_RUN) break;
            List<Integer> offsets = CrmFormEventService.parseOffsets(form.getReminderOffsetsMin());
            // Mốc sát giờ nhất đã tới hạn (offset nhỏ nhất mà now >= start - offset).
            Integer due = offsets.stream().filter(o -> !now.isBefore(form.getEventStartsAt().minusMinutes(o)))
                    .min(Integer::compare).orElse(null);
            if (due == null) continue;
            sent += remindForm(form, due, now, MAX_SENDS_PER_RUN - sent);
        }
        return sent;
    }

    private int remindForm(CrmForm form, int offsetMin, OffsetDateTime now, int budget) {
        OffsetDateTime reminderTime = form.getEventStartsAt().minusMinutes(offsetMin);
        // submitted_at là giờ máy chủ (LocalDateTime.now()): đổi mốc nhắc sang đúng hệ quy chiếu đó để so sánh.
        var cutoff = reminderTime.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        List<Long> ids = jdbc.queryForList("""
                SELECT s.id FROM crm_form_submissions s
                WHERE s.form_id = ? AND s.status = 'REGISTERED' AND s.submitted_at <= ?
                  AND NOT EXISTS (SELECT 1 FROM crm_form_reminders_sent r WHERE r.submission_id = s.id AND r.offset_min = ?)
                ORDER BY s.id LIMIT ?
                """, Long.class, form.getId(), cutoff, offsetMin, budget);
        int sent = 0;
        for (Long id : ids) {
            // Chiếm trước, gửi sau (xem ghi chú đầu lớp).
            int claimed = jdbc.update("INSERT INTO crm_form_reminders_sent (submission_id, offset_min) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    id, offsetMin);
            if (claimed == 0) continue;
            CrmFormSubmission sub = submissions.findById(id).orElse(null);
            if (sub == null) continue;
            CrmContact contact = contacts.findById(sub.getContactId()).orElse(null);
            if (contact == null || contact.getErasedAt() != null || !CrmMessageService.hasDeliverableEmail(contact)) continue;
            mailer.send(CrmFormMailer.Kind.REMINDER, eventService.snapshot(form, sub, contact));
            sent++;
        }
        return sent;
    }
}
