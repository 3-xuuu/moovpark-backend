package com.moovpark.moovparkbackend.services.crm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Nhắc việc và tóm tắt buổi sáng, 5 phút/lần. Cùng mẫu với {@code CrmAssignmentJob}: đẩy sang {@code crmLeadExecutor}, cờ
 * chống chồng lần chạy, khoá advisory để nhiều node chỉ một node làm. Tắt bằng {@code app.crm.reminders.enabled=false}.
 */
@Slf4j
@Component
public class CrmReminderJob {

    private static final long LOCK_KEY = 0x43524D52454D4E44L; // "CRMREMND"

    private final CrmReminderService reminderService;
    private final JdbcTemplate jdbcTemplate;
    private final TaskExecutor executor;
    private final boolean enabled;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public CrmReminderJob(CrmReminderService reminderService, JdbcTemplate jdbcTemplate,
                          @Qualifier("crmLeadExecutor") TaskExecutor executor,
                          @Value("${app.crm.reminders.enabled:true}") boolean enabled) {
        this.reminderService = reminderService;
        this.jdbcTemplate = jdbcTemplate;
        this.executor = executor;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${app.crm.reminders.delay-ms:300000}", initialDelayString = "${app.crm.reminders.initial-delay-ms:60000}")
    public void run() {
        if (!enabled || !running.compareAndSet(false, true)) return;
        try {
            executor.execute(() -> {
                try {
                    runLocked();
                } catch (RuntimeException ex) {
                    log.error("CRM reminders run failed: {}", ex.getClass().getSimpleName());
                    log.debug("CRM reminders failure detail", ex);
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException rejected) {
            running.set(false);
        }
    }

    private void runLocked() {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            boolean locked;
            try (var statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                statement.setLong(1, LOCK_KEY);
                try (var result = statement.executeQuery()) {
                    result.next();
                    locked = result.getBoolean(1);
                }
            }
            if (!locked) return null;
            try {
                int reminders = reminderService.notifyDueAndOverdue(LocalDateTime.now());
                int digests = reminderService.sendDigests(Instant.now());
                if (reminders + digests > 0) log.info("CRM reminders: {} reminder(s), {} digest(s)", reminders, digests);
            } finally {
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    statement.setLong(1, LOCK_KEY);
                    statement.execute();
                }
            }
            return null;
        });
    }
}
