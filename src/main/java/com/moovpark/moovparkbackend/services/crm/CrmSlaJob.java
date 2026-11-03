package com.moovpark.moovparkbackend.services.crm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Quét SLA phản hồi 5 phút/lần. Cùng mẫu với {@code CrmReminderJob}: chạy trên {@code crmLeadExecutor}, cờ chống chồng
 * lần chạy, khoá advisory để nhiều node chỉ một node làm. Tắt bằng {@code app.crm.sla.enabled=false}.
 */
@Slf4j
@Component
public class CrmSlaJob {

    private static final long LOCK_KEY = 0x43524D534C414A42L; // "CRMSLAJB"

    private final CrmSlaService slaService;
    private final JdbcTemplate jdbcTemplate;
    private final TaskExecutor executor;
    private final boolean enabled;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public CrmSlaJob(CrmSlaService slaService, JdbcTemplate jdbcTemplate,
                     @Qualifier("crmLeadExecutor") TaskExecutor executor,
                     @Value("${app.crm.sla.enabled:true}") boolean enabled) {
        this.slaService = slaService;
        this.jdbcTemplate = jdbcTemplate;
        this.executor = executor;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${app.crm.sla.delay-ms:300000}", initialDelayString = "${app.crm.sla.initial-delay-ms:60000}")
    public void run() {
        if (!enabled || !running.compareAndSet(false, true)) return;
        try {
            executor.execute(() -> {
                try {
                    runLocked();
                } catch (RuntimeException ex) {
                    log.error("CRM SLA run failed: {}", ex.getClass().getSimpleName());
                    log.debug("CRM SLA failure detail", ex);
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
                int created = slaService.sweep(LocalDateTime.now());
                if (created > 0) log.info("CRM SLA: {} notification(s)", created);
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
