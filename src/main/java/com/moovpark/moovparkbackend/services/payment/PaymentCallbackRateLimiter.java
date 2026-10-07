package com.moovpark.moovparkbackend.services.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Giới hạn số lần gọi callback thanh toán CÔNG KHAI (không JWT) theo IP.
 *
 * <p><b>WHY cần?</b> /callback/paypal và /callback/stripe gọi ra API của cổng bằng
 * credential của MoovPark. Không giới hạn thì ai cũng spam được để đốt quota API của ta
 * (PayPal có rate limit theo app — bị chặn thì khách thật cũng không thanh toán được).
 * Token rác đã bị chặn bằng tra DB trước khi gọi PayPal; giới hạn này chặn nốt việc spam
 * token thật.</p>
 *
 * <p><b>WHY 30 lần / 10 phút?</b> Một khách thật gọi 1–2 lần mỗi đơn (redirect về +
 * F5). 30 rộng cho nhiều người chung 1 IP văn phòng/NAT, vẫn chặn được vòng lặp spam.</p>
 *
 * <p>Bộ đếm trong RAM, theo instance — backend chạy 1 instance (docker-compose), đủ dùng
 * và không thêm phụ thuộc Redis. Cùng mô hình với LeadIntakeRateLimiter.</p>
 */
@Slf4j
@Component
public class PaymentCallbackRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int SWEEP_THRESHOLD = 5_000;

    private record Counter(Instant windowStart, AtomicInteger hits) {}

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();
    private final int maxPerWindow;
    private final Clock clock;

    /** @Autowired tường minh: có 2 constructor (cái dưới cho test nhận Clock). */
    @Autowired
    public PaymentCallbackRateLimiter(@Value("${app.payment.callback-rate-limit:30}") int maxPerWindow) {
        this(maxPerWindow, Clock.systemUTC());
    }

    PaymentCallbackRateLimiter(int maxPerWindow, Clock clock) {
        this.maxPerWindow = maxPerWindow;
        this.clock = clock;
    }

    /** @return true nếu request được đi tiếp. */
    public boolean tryAcquire(String provider, String clientIp) {
        Instant now = clock.instant();
        if (counters.size() > SWEEP_THRESHOLD) {
            counters.entrySet().removeIf(e -> e.getValue().windowStart().plus(WINDOW).isBefore(now));
        }
        String key = provider + "|" + (clientIp == null ? "unknown" : clientIp);
        Counter counter = counters.compute(key, (k, existing) ->
                existing == null || existing.windowStart().plus(WINDOW).isBefore(now)
                        ? new Counter(now, new AtomicInteger())
                        : existing);
        boolean allowed = counter.hits().incrementAndGet() <= maxPerWindow;
        if (!allowed) {
            log.warn("Payment callback rate limit hit: provider={} ip={}", provider, clientIp);
        }
        return allowed;
    }
}
