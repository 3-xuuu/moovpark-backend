package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

/** Freezes retention outcome once a churn snapshot reaches 60 days. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChurnRiskOutcomeJob {

    private final ChurnRiskWorkflowService workflowService;

    @Scheduled(cron = "${app.ai.churn-outcome-cron:0 30 0 * * *}", zone = "${app.ai.churn-risk-zone:UTC}")
    public void run() {
        int evaluated = workflowService.evaluateMaturedOutcomes(LocalDate.now(ZoneOffset.UTC));
        if (evaluated > 0) log.info("Churn 60-day outcome job evaluated {} snapshot(s)", evaluated);
    }
}
