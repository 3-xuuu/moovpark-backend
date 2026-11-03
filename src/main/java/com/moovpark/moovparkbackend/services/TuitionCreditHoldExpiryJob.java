package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Releases tuition-credit holds whose payment intent has expired.
 *
 * <p>The 30-minute intent TTL is a dedupe window, not the vendor link's real deadline. A hold therefore keeps
 * reserving credit while its intent is PENDING; the sweep releases a PENDING hold only after a 24-hour grace,
 * or immediately when the intent is CANCELLED/PAID. Releasing at the TTL used to lose the reservation on a
 * late webhook: the parent paid, but the credit was already free for another checkout.</p>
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
