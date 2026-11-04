package com.moovpark.moovparkbackend.services.crm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Quét chuỗi mỗi 60 giây. Cùng mẫu {@code CrmSlaJob}: chạy trên executor riêng ({@code crmSequenceExecutor}), cờ
 * {@link AtomicBoolean} chống chồng lần chạy, advisory lock để nhiều node chỉ một node làm. Tắt bằng
 * {@code app.crm.sequence.enabled=false}.
 */
@Slf4j
@Component
public class CrmSequenceJob {

    private static final long LOCK_KEY = 0x43524D53514A4F42L; // "CRMSQJOB"

    private final CrmSequenceRunner runner;
    private final JdbcTemplate jdbcTemplate;
    private final TaskExecutor executor;
    private final CrmSequenceConfig config;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public CrmSequenceJob(CrmSequenceRunner runner, JdbcTemplate jdbcTemplate,
                          @Qualifier("crmSequenceExecutor") TaskExecutor executor, CrmSequenceConfig config) {
        this.runner = runner;
        this.jdbcTemplate = jdbcTemplate;
        this.executor = executor;
        this.config = config;
    }

    @Scheduled(fixedDelayString = "${app.crm.sequence.delay-ms:60000}",
            initialDelayString = "${app.crm.sequence.initial-delay-ms:60000}")
    public void run() {
        if (!config.enabled() || !running.compareAndSet(false, true)) return;
        try {
            executor.execute(() -> {
                try {
                    runLocked();
                } catch (RuntimeException ex) {
                    log.error("CRM sequence run failed: {}", ex.getClass().getSimpleName());
                    log.debug("CRM sequence failure detail", ex);
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException rejected) {
            running.set(false);
        }
    }

    /** Một lần chạy dưới advisory lock; package-private để test gọi thẳng. */
    int runLocked() {
        Integer processed = jdbcTemplate.execute((ConnectionCallback<Integer>) connection -> {
            boolean locked;
            try (var statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                statement.setLong(1, LOCK_KEY);
                try (var result = statement.executeQuery()) {
                    result.next();
                    locked = result.getBoolean(1);
                }
            }
            if (!locked) return 0;
            try {
                int count = runner.runDue(LocalDateTime.now());
                if (count > 0) log.info("CRM sequences: {} enrollment(s) processed", count);
                else log.debug("CRM sequences: no enrollment due");
                return count;
            } finally {
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    statement.setLong(1, LOCK_KEY);
                    statement.execute();
                }
            }
        });
        return processed == null ? 0 : processed;
    }
}
