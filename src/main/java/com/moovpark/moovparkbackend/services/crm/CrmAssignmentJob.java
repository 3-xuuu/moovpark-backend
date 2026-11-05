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
import java.util.function.Supplier;

/**
 * Định kỳ xử lý lead quá hạn nhận (2 phút/lần) và báo lead ngâm (mỗi giờ). Không làm gì khi Phase L tắt.
 *
 * <p>Cùng mẫu với {@code CrmOutboxJob}: luồng {@code @Scheduled} chỉ đẩy việc sang {@code crmLeadExecutor} (không chiếm
 * {@code messageBrokerTaskScheduler} dùng chung), cờ {@code running} chống chồng lần chạy, khoá advisory ở mức session để
 * nhiều node chỉ một node làm. Khoá chỉ giảm tranh chấp; chạy hai lần liền vẫn chỉ xử lý một lần nhờ
 * {@code CrmLeadAssignmentRepository#decideIfPending} và khoá chống trùng của thông báo.</p>
 */
@Slf4j
@Component
public class CrmAssignmentJob {

    private static final long EXPIRY_LOCK_KEY = 0x43524D4C45414431L; // "CRMLEAD1"
    private static final long STALE_LOCK_KEY = 0x43524D4C45414432L;  // "CRMLEAD2"
    /** Trần số lead ngâm duyệt mỗi lần, để một lần chạy không giữ luồng quá lâu. */
    private static final int STALE_MAX_LEADS = 20_000;

    private final CrmAssignmentService assignmentService;
    private final CrmLeadConfig config;
    private final JdbcTemplate jdbcTemplate;
    private final TaskExecutor executor;
    private final AtomicBoolean expiryRunning = new AtomicBoolean(false);
    private final AtomicBoolean staleRunning = new AtomicBoolean(false);

    public CrmAssignmentJob(CrmAssignmentService assignmentService, CrmLeadConfig config, JdbcTemplate jdbcTemplate,
                            @Qualifier("crmLeadExecutor") TaskExecutor executor) {
        this.assignmentService = assignmentService;
        this.config = config;
        this.jdbcTemplate = jdbcTemplate;
        this.executor = executor;
    }

    @Scheduled(fixedDelayString = "${app.crm.leads.job-delay-ms:120000}")
    public void expire() {
        dispatch(expiryRunning, EXPIRY_LOCK_KEY, "expiry", this::processExpired);
    }

    // zone: cùng múi giờ CRM với các job cron khác; thiếu thì cron chạy theo giờ máy chủ.
    @Scheduled(cron = "${app.crm.leads.stale-cron:0 5 * * * *}", zone = "${app.crm.zone:Asia/Ho_Chi_Minh}")
    public void stale() {
        dispatch(staleRunning, STALE_LOCK_KEY, "stale", this::processStale);
    }

    /**
     * Xử lý các lần gán đã quá hạn, từng lần một transaction. Public để test gọi trực tiếp, không qua lịch.
     *
     * @return số lần gán thực sự chuyển sang EXPIRED
     */
    public int processExpired() {
        if (!config.enabled()) return 0;
        int done = 0;
        // Lặp theo lô: một lô 100, hết lô thì lấy tiếp; lần gán mới (đã chia lại) có hạn trong tương lai nên không bị lấy lại.
        for (int round = 0; round < 50; round++) {
            var ids = assignmentService.dueIds(LocalDateTime.now());
            if (ids.isEmpty()) break;
            int doneInRound = 0;
            for (Long id : ids) {
                try {
                    if (assignmentService.expireOne(id)) doneInRound++;
                } catch (RuntimeException ex) {
                    // Một lead lỗi không chặn các lead còn lại; lần chạy sau thử lại.
                    log.error("CRM lead expiry failed for assignment {}: {}", id, ex.getClass().getSimpleName());
                    log.debug("CRM lead expiry failure detail", ex);
                    // Dời hạn dòng lỗi 15 phút: nếu không, các dòng lỗi (cũ nhất) chiếm mãi lô đầu và chặn các lead khoẻ phía sau.
                    jdbcTemplate.update("UPDATE crm_lead_assignments SET expires_at = ? WHERE id = ? AND status = 'PENDING'",
                            java.sql.Timestamp.valueOf(LocalDateTime.now().plusMinutes(15)), id);
                }
            }
            done += doneInRound;
            // Cả lô không xử lý được dòng nào (đều lỗi hoặc bị node khác lấy): dừng, tránh quay vòng vô tận.
            if (doneInRound == 0) break;
        }
        return done;
    }

    public int processStale() {
        if (!config.enabled()) return 0;
        return assignmentService.notifyStale(LocalDateTime.now(), STALE_MAX_LEADS);
    }

    private void dispatch(AtomicBoolean running, long lockKey, String name, Supplier<Integer> work) {
        if (!config.enabled()) return;
        if (!running.compareAndSet(false, true)) {
            log.debug("CRM lead {} skipped: previous run is still going", name);
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    runLocked(lockKey, name, work);
                } catch (RuntimeException ex) {
                    log.error("CRM lead {} run failed: {}", name, ex.getClass().getSimpleName());
                    log.debug("CRM lead run failure detail", ex);
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException rejected) {
            running.set(false);
        }
    }

    private void runLocked(long lockKey, String name, Supplier<Integer> work) {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            boolean locked;
            try (var statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                statement.setLong(1, lockKey);
                try (var result = statement.executeQuery()) {
                    result.next();
                    locked = result.getBoolean(1);
                }
            }
            if (!locked) {
                log.debug("CRM lead {} skipped: another node holds the lock", name);
                return null;
            }
            try {
                int n = work.get();
                if (n > 0) log.info("CRM lead {}: {} item(s)", name, n);
            } finally {
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    statement.setLong(1, lockKey);
                    statement.execute();
                }
            }
            return null;
        });
    }
}
