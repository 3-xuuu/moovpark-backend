package com.moovpark.moovparkbackend.services.payment;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** TC-F-04: daily dunning run (reminders at 1/3/7 days overdue, downgrade after the grace window). */
@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionDunningJob {

    private final SubscriptionDunningService dunning;

    @Value("${app.billing.dunning.enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${app.billing.dunning.cron:0 0 9 * * *}")
    public void run() {
        if (!enabled) return;
        var r = dunning.run(LocalDateTime.now());
        if (r.reminders() > 0 || r.demotions() > 0) {
            log.info("SubscriptionDunningJob: {} reminder(s), {} downgrade(s)", r.reminders(), r.demotions());
        }
    }
}
