package com.moovpark.moovparkbackend.services.crm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Quét báo giá đã gửi quá hạn và chuyển EXPIRED. Cùng mẫu với {@link CrmSlaJob}: chạy trên {@code crmLeadExecutor}, cờ
 * chống chồng lần chạy, advisory lock để nhiều node chỉ một node làm.
 *
 * <p>Tắt bằng {@code app.crm.quotes.expiry-enabled=false}; lịch bằng
 * {@code app.crm.quotes.expiry-cron} (mặc định 01:15 mỗi ngày theo {@code app.crm.zone}). Test gọi {@link #runLocked()}
 * trực tiếp để không phụ thuộc đồng hồ.</p>
 */
@Slf4j
@Component
public class CrmQuoteExpiryJob {

    private static final long LOCK_KEY = 0x43524D51554F5445L; // "CRMQUOTE"

    private final CrmQuoteService quoteService;
    private final JdbcTemplate jdbcTemplate;
    private final TaskExecutor executor;
    private final boolean enabled;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public CrmQuoteExpiryJob(CrmQuoteService quoteService, JdbcTemplate jdbcTemplate,
                             @Qualifier("crmLeadExecutor") TaskExecutor executor,
                             @Value("${app.crm.quotes.expiry-enabled:true}") boolean enabled,
                             Clock clock) {
        this.quoteService = quoteService;
        this.jdbcTemplate = jdbcTemplate;
        this.executor = executor;
        this.enabled = enabled;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.crm.quotes.expiry-cron:0 15 1 * * *}", zone = "${app.crm.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        if (!enabled || !running.compareAndSet(false, true)) return;
        try {
            executor.execute(() -> {
                try {
                    runLocked();
                } catch (RuntimeException ex) {
                    log.error("CRM quote expiry run failed: {}", ex.getClass().getSimpleName());
                    log.debug("CRM quote expiry failure detail", ex);
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException rejected) {
            running.set(false);
        }
    }

    /**
     * Chạy một lần dưới advisory lock. Package-private để test gọi thẳng, không cần chờ lịch.
     *
     * @return số báo giá vừa chuyển EXPIRED
     */
    int runLocked() {
        Integer changed = jdbcTemplate.execute((ConnectionCallback<Integer>) connection -> {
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
                LocalDate today = LocalDate.now(clock);
                int total = 0;
                int scanned;
                // Mỗi lần service là một transaction riêng; lặp theo số dòng QUÉT, không theo số dòng đã đổi.
                do {
                    CrmQuoteService.ExpiryBatch batch = quoteService.expireSentBefore(today);
                    total += batch.changed();
                    scanned = batch.scanned();
                } while (scanned >= 500);
                if (total > 0) log.info("CRM quotes: {} expired", total);
                return total;
            } finally {
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    statement.setLong(1, LOCK_KEY);
                    statement.execute();
                }
            }
        });
        return changed == null ? 0 : changed;
    }
}
