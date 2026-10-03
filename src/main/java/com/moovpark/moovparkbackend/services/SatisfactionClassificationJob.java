package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Hourly catch-up keeps low-rating and sensitive-topic alerts within the same day. */
@Component
@RequiredArgsConstructor
@Slf4j
public class SatisfactionClassificationJob {

    private final SatisfactionClassificationWorkflowService workflowService;

    @Scheduled(cron = "${app.ai.satisfaction-cron:0 15 * * * *}", zone = "${app.ai.satisfaction-zone:UTC}")
    public void run() {
        var result = workflowService.runAll(LocalDateTime.now().minusDays(90));
        log.info("Satisfaction batch: candidates={}, classified={}, skipped={}, alerts={}, failed={}",
                result.candidates(), result.classified(), result.skipped(), result.alerts(), result.failed());
    }
}
