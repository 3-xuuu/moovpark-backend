package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * TC-I-14: audit_logs had no retention policy, so the table grew forever. Keep a
 * configurable window (two years by default) and delete older rows in a transaction
 * that explicitly opts into the append-only trigger's retention exception.
 *
 * <p>The trigger still rejects every normal UPDATE/DELETE. Setting
 * {@code app.audit.retention = 'on'} is scoped to this transaction only.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AuditLogRetentionJob {

    private final JdbcTemplate jdbc;

    @Value("${app.audit.retention-days:730}")
    private int retentionDays;

    @Scheduled(cron = "${app.audit.retention-cron:0 15 3 * * *}")
    @Transactional
    public int purgeExpired() {
        if (retentionDays <= 0) return 0;
        jdbc.execute("SET LOCAL app.audit_retention = 'on'");
        int deleted = jdbc.update(
                "DELETE FROM audit_logs WHERE occurred_at < CURRENT_TIMESTAMP - make_interval(days => ?)",
                retentionDays);
        if (deleted > 0) {
            log.info("AuditLogRetentionJob: deleted {} audit rows older than {} days", deleted, retentionDays);
        }
        return deleted;
    }
}
