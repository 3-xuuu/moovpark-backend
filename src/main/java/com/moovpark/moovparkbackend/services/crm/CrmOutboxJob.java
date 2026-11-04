package com.moovpark.moovparkbackend.services.crm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Định kỳ đánh thức outbox gửi thư CRM.
 *
 * <p>Luồng {@code @Scheduled} chỉ đẩy việc sang {@code crmMailExecutor} rồi trả về ngay, xem {@code CrmMailConfig}.
 * {@code running} làm một lần chạy kéo dài hơn chu kỳ (hàng đợi dài, Resend chậm) không bị chồng thêm một lần nữa.</p>
 *
 * <p>WHY khoá advisory ở mức session: nhiều node chạy cùng lúc thì chỉ một node xử lý đợt này. Khoá chỉ là lớp
 * giảm tranh chấp; chống gửi trùng thật sự nằm ở {@code CrmMessageRepository#claimForSending} (UPDATE có điều kiện).
 * Cùng mẫu với {@code PointBonusExpiryWarningJob}.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.mail.outbox-enabled", havingValue = "true", matchIfMissing = true)
public class CrmOutboxJob {

    private static final long JOB_LOCK_KEY = 0x43524D4F55544258L; // "CRMOUTBX"

    private final CrmOutboxService outboxService;
    private final CrmCampaignDraftService campaignDraftService;
    private final JdbcTemplate jdbcTemplate;
    private final TaskExecutor executor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Autowired
    public CrmOutboxJob(CrmOutboxService outboxService, CrmCampaignDraftService campaignDraftService,
                        JdbcTemplate jdbcTemplate, @Qualifier("crmMailExecutor") TaskExecutor executor) {
        this.outboxService = outboxService;
        this.campaignDraftService = campaignDraftService;
        this.jdbcTemplate = jdbcTemplate;
        this.executor = executor;
    }

    /** Giữ constructor cũ cho test chỉ kiểm khoá/lịch chạy; không có dịch vụ hẹn giờ thì bỏ qua bước xếp hàng. */
    public CrmOutboxJob(CrmOutboxService outboxService, JdbcTemplate jdbcTemplate,
                        @Qualifier("crmMailExecutor") TaskExecutor executor) {
        this(outboxService, null, jdbcTemplate, executor);
    }

    @Scheduled(fixedDelayString = "${app.crm.mail.outbox-delay-ms:15000}")
    public void run() {
        if (!running.compareAndSet(false, true)) {
            log.debug("CRM outbox skipped: previous run is still going");
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    runLocked();
                } catch (RuntimeException ex) {
                    // Không để lỗi thoát ra luồng của executor: tick sau vẫn chạy bình thường.
                    log.error("CRM outbox run failed: {}", ex.getClass().getSimpleName());
                    log.debug("CRM outbox run failure detail", ex);
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException rejected) {
            // Executor từ chối (đang tắt app): nhả cờ để không kẹt "đang chạy" mãi.
            running.set(false);
        }
    }

    private void runLocked() {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            boolean locked;
            try (var statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
                statement.setLong(1, JOB_LOCK_KEY);
                try (var result = statement.executeQuery()) {
                    result.next();
                    locked = result.getBoolean(1);
                }
            }
            if (!locked) {
                log.debug("CRM outbox skipped: another node holds the scheduler lock");
                return null;
            }
            try {
                if (campaignDraftService != null) {
                    int queued = campaignDraftService.queueDueScheduled(LocalDateTime.now(java.time.ZoneOffset.UTC));
                    if (queued > 0) log.info("CRM campaigns: {} scheduled campaign(s) queued", queued);
                }
                int sent = outboxService.processOutbox();
                if (sent > 0) log.info("CRM outbox: {} mail(s) sent", sent);
            } finally {
                try (var statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
                    statement.setLong(1, JOB_LOCK_KEY);
                    statement.execute();
                }
            }
            return null;
        });
    }
}
