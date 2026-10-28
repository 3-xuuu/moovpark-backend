package com.moovpark.moovparkbackend.services.crm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Định kỳ gửi các thư CRM đang chờ trong hàng đợi.
 *
 * <p>WHY khoá advisory ở mức session: nhiều node chạy cùng lúc thì chỉ một node xử lý đợt này. Khoá chỉ là lớp
 * giảm tranh chấp; chống gửi trùng thật sự nằm ở {@code CrmMessageRepository#claimForSending} (UPDATE có điều kiện).
 * Cùng mẫu với {@code PointBonusExpiryWarningJob}.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.crm.mail.outbox-enabled", havingValue = "true", matchIfMissing = true)
public class CrmOutboxJob {

    private static final long JOB_LOCK_KEY = 0x43524D4F55544258L; // "CRMOUTBX"

    private final CrmMessageService messageService;
    private final JdbcTemplate jdbcTemplate;

    @Scheduled(fixedDelayString = "${app.crm.mail.outbox-delay-ms:15000}")
    public void run() {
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
                int sent = messageService.processOutbox();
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
