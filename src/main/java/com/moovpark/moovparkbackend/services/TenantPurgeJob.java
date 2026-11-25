package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** TC-M-18: nightly hard-purge of tenants whose deletion request was approved {@code app.privacy.tenant-purge-days} ago. */
@Component
@RequiredArgsConstructor
@Slf4j
public class TenantPurgeJob {

    private final TenantPurgeService purgeService;

    @Value("${app.privacy.tenant-purge-enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${app.privacy.tenant-purge-cron:0 30 3 * * *}")
    public void run() {
        if (!enabled) return;
        int n = purgeService.purgeDue(LocalDateTime.now());
        if (n > 0) log.info("TenantPurgeJob: purged {} tenant(s)", n);
    }
}
