package com.moovpark.moovparkbackend.services.crm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Mỗi đêm tính lại mức sử dụng MoovOS của các account đã nối tenant (xem {@link CrmAccountUsageService}). */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.crm.usage.enabled", havingValue = "true", matchIfMissing = true)
public class CrmAccountUsageJob {

    private final CrmAccountUsageService usageService;

    // Có zone tường minh để "03:15" không thành giờ UTC của máy chủ (xem CrmScoreRecomputeJob).
    @Scheduled(cron = "${app.crm.usage.cron:0 15 3 * * *}", zone = "${app.crm.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        int n = usageService.recomputeAll();
        if (n > 0) log.info("CRM account usage: {} account(s) recomputed", n);
    }
}
