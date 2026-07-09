package com.moovpark.moovparkbackend.services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Chặn spam intake public bằng cửa sổ trượt theo IP + tenant.
 *
 * <p>WHY in-memory, không Redis/bucket4j: endpoint intake là điểm public DUY NHẤT
 * ghi vào {@code leads}, lưu lượng hợp lệ rất thấp (vài lead/ngày/trường). Thêm
 * hạ tầng cho một endpoint là đắt hơn giá trị. Đánh đổi đã biết: đếm theo từng
 * instance, nên khi scale ngang thì hạn mức thực tế = limit × số instance. Chấp
 * nhận được vì đây là lớp chặn bot thô, không phải cơ chế tính phí.</p>
 *
 * <p>Không dùng {@code @Scheduled} để dọn: mỗi lần ghi có xác suất quét bảng, nên
 * bảng không phình vô hạn mà cũng không cần thêm scheduler.</p>
 */
@Slf4j
@Component
public class LeadIntakeRateLimiter {

    /** Số request tối đa trong một cửa sổ, cho mỗi (IP, tenant). */
    private static final int MAX_PER_WINDOW = 5;
    private static final Duration WINDOW = Duration.ofMinutes(10);
    /** Quét dọn khi bảng vượt ngưỡng này. */
    private static final int SWEEP_THRESHOLD = 1_000;

    private record Counter(Instant windowStart, AtomicInteger hits) {}

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    /** @return true nếu request được phép đi tiếp. */
    public boolean tryAcquire(String clientIp, String tenantSlug) {
        String key = clientIp + "|" + tenantSlug;
        Instant now = Instant.now();

        if (counters.size() > SWEEP_THRESHOLD) {
            counters.entrySet().removeIf(e -> expired(e.getValue(), now));
        }

        Counter counter = counters.compute(key, (k, existing) ->
                (existing == null || expired(existing, now))
                        ? new Counter(now, new AtomicInteger(0))
                        : existing);

        int hits = counter.hits().incrementAndGet();
        if (hits > MAX_PER_WINDOW) {
            log.warn("Lead intake rate limit hit: ip={} tenant={}", clientIp, tenantSlug);
            return false;
        }
        return true;
    }

    private static boolean expired(Counter c, Instant now) {
        return c.windowStart().plus(WINDOW).isBefore(now);
    }
}
