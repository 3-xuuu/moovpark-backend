package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Releases tuition-credit holds whose payment intent has expired.
 *
 * <p>WHY a sweep when expiry is already enforced lazily? {@code activeHeldByCreditEntry} already ignores
 * expired rows and {@code consume} releases them on a late webhook, so no money is at risk without this job.
 * The sweep exists so the table does not accumulate ACTIVE rows that are no longer reserving anything, and so
 * accounting can tell "released because the checkout expired" from "never used".</p>
 *
 * <p>It does NOT cancel the intent: an expired link may still be paid at the gateway, and the webhook must
 * reach the applier to record an unapplied payment instead of silently dropping the money.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TuitionCreditHoldExpiryJob {

    private final TuitionCreditHoldService tuitionCreditHolds;

    @Value("${app.tuition-credit-hold.expiry-batch:500}")
    private int batchSize;

    @Scheduled(cron = "${app.tuition-credit-hold.expiry-cron:0 */5 * * * *}")
    public void releaseExpiredHolds() {
        int released = tuitionCreditHolds.releaseExpired(Math.max(1, batchSize));
        if (released > 0) {
            log.info("Tuition credit holds: released {} expired hold(s)", released);
        }
    }
}
