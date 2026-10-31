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

    /** Form công khai: một con người, một tay. Số request tối đa mỗi (IP, tenant). */
    private static final int MAX_FORM_PER_WINDOW = 5;
    /** UUID verification links are unguessable and may be opened repeatedly by a school NAT. */
    private static final int MAX_VERIFICATION_PER_WINDOW = 60;

    /**
     * Webhook: bên gọi là server đã tự xác thực bằng chữ ký HMAC, và nó đẩy theo cụm.
     * Hạn mức ở đây không còn để chống bot — chữ ký làm việc đó — mà chỉ để một tích
     * hợp hỏng vòng lặp không kéo sập cả hệ thống. Vì thế nới rộng hẳn.
     */
    private static final int MAX_WEBHOOK_PER_WINDOW = 300;

    private static final Duration WINDOW = Duration.ofMinutes(10);
    /** Quét dọn khi bảng vượt ngưỡng này. */
    private static final int SWEEP_THRESHOLD = 1_000;

    private record Counter(Instant windowStart, AtomicInteger hits) {}

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    /** Form công khai trên trang tenant. @return true nếu request được phép đi tiếp. */
    public boolean tryAcquireForm(String clientIp, String tenantSlug) {
        return tryAcquire("form|" + clientIp + "|" + tenantSlug, MAX_FORM_PER_WINDOW,
                () -> log.warn("Lead form rate limit hit: ip={} tenant={}", clientIp, tenantSlug));
    }

    /**
     * Form liên hệ chung trên website (không thuộc trường nào). Khoá theo IP: form này gửi email cho đội sales và tạo
     * khách trong CRM nên là đích của bot gửi spam hàng loạt.
     */
    public boolean tryAcquireContactForm(String clientIp) {
        return tryAcquire("contact|" + clientIp, MAX_FORM_PER_WINDOW,
                () -> log.warn("Contact form rate limit hit: ip={}", clientIp));
    }

    public boolean tryAcquireVerification(String clientIp, String documentType) {
        return tryAcquire("verify|" + clientIp + "|" + documentType, MAX_VERIFICATION_PER_WINDOW,
                () -> log.warn("Document verification rate limit hit: ip={} type={}", clientIp, documentType));
    }

    /**
     * Webhook fanpage/Zalo.
     *
     * <p>Khoá theo TENANT chứ không theo IP: Facebook và Zalo đẩy từ một dải IP dùng
     * chung và xoay vòng. Khoá theo IP nghĩa là hai trường cùng nhận webhook qua một
     * IP của Facebook sẽ ăn hạn mức của nhau, còn một tích hợp hỏng thì né được chỉ
     * bằng cách đổi IP nguồn.</p>
     */
    public boolean tryAcquireWebhook(String tenantSlug) {
        return tryAcquire("hook|" + tenantSlug, MAX_WEBHOOK_PER_WINDOW,
                () -> log.warn("Lead webhook rate limit hit: tenant={}", tenantSlug));
    }

    private boolean tryAcquire(String key, int maxPerWindow, Runnable onReject) {
        Instant now = Instant.now();

        if (counters.size() > SWEEP_THRESHOLD) {
            counters.entrySet().removeIf(e -> expired(e.getValue(), now));
        }

        Counter counter = counters.compute(key, (k, existing) ->
                (existing == null || expired(existing, now))
                        ? new Counter(now, new AtomicInteger(0))
                        : existing);

        if (counter.hits().incrementAndGet() > maxPerWindow) {
            onReject.run();
            return false;
        }
        return true;
    }

    private static boolean expired(Counter c, Instant now) {
        return c.windowStart().plus(WINDOW).isBefore(now);
    }
}
