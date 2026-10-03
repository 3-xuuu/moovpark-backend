package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

/** Sinh churn snapshot mỗi tuần; unique key trong DB chống hai instance chạy trùng. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChurnRiskWeeklyJob {

    private final ChurnRiskWorkflowService workflowService;

    @Scheduled(cron = "${app.ai.churn-risk-cron:0 0 6 * * MON}", zone = "${app.ai.churn-risk-zone:UTC}")
    public void run() {
        var result = workflowService.runAll(LocalDate.now(ZoneOffset.UTC));
        log.info("Weekly churn batch: assessed={}, flagged={}, created={}, skipped={}, failed={}",
                result.assessedStudents(), result.flaggedStudents(), result.createdSnapshots(),
                result.skippedDuplicates(), result.failedStudents());
    }
}
