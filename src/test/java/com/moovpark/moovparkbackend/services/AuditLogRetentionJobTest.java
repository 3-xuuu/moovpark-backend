package com.moovpark.moovparkbackend.services;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditLogRetentionJobTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final AuditLogRetentionJob job = new AuditLogRetentionJob(jdbc);

    @Test
    void purgeUsesScopedRetentionOptInAndConfiguredWindow() {
        ReflectionTestUtils.setField(job, "retentionDays", 730);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(4);

        assertThat(job.purgeExpired()).isEqualTo(4);
        verify(jdbc).execute("SET LOCAL app.audit_retention = 'on'");
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("DELETE FROM audit_logs"), any(Object[].class));
    }

    @Test
    void zeroDaysKeepsEverything() {
        ReflectionTestUtils.setField(job, "retentionDays", 0);
        assertThat(job.purgeExpired()).isZero();
    }
}
