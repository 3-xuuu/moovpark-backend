package com.moovpark.moovparkbackend.services;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Chặn spam intake public bằng cửa sổ cố định, nhiều bucket độc lập: theo IP (mọi form), theo (IP, tenant
 * hoặc endpoint) và theo tenant (mọi IP).
 *
 * <p>WHY không Redis/bucket4j: lưu lượng hợp lệ rất thấp, thêm hạ tầng cho lớp chặn thô là đắt hơn giá trị.
 * Nơi lưu counter là {@link RateLimitStore}: mặc định in-memory (đúng với 1 instance), khi chạy nhiều
 * instance đặt {@code app.rate-limit.store=database} để các instance dùng chung counter, nếu không hạn mức
 * thực tế = limit × số instance.</p>
 */
@Slf4j
@Component
public class LeadIntakeRateLimiter {

    /** Form công khai: một con người, một tay. Số request tối đa mỗi (IP, tenant). */
    private static final int MAX_FORM_PER_WINDOW = 5;
    /** Mọi form public cộng lại, theo IP. Chặn bot xoay vòng giữa các form để né hạn mức từng form. */
    private static final int MAX_PER_IP_ACROSS_FORMS = 10;
    /** Mọi IP cộng lại, theo tenant, mỗi giờ. Trần cho một chiến dịch spam phân tán. Cần chỉnh theo dữ liệu thật. */
    private static final int MAX_PER_TENANT_PER_HOUR = 100;
    /** UUID verification links are unguessable and may be opened repeatedly by a school NAT. */
    private static final int MAX_VERIFICATION_PER_WINDOW = 60;

    /**
     * Webhook: bên gọi là server đã tự xác thực bằng chữ ký HMAC, và nó đẩy theo cụm.
     * Hạn mức ở đây không còn để chống bot — chữ ký làm việc đó — mà chỉ để một tích
     * hợp hỏng vòng lặp không kéo sập cả hệ thống. Vì thế nới rộng hẳn.
     */
    private static final int MAX_WEBHOOK_PER_WINDOW = 300;

    /**
     * Đăng nhập OTP của talent, theo IP, tách riêng bước gửi mã và nhập mã. Rộng hơn form (một trường học/quán cà phê có nhiều
     * người cùng IP) nhưng đủ chặn bot rải hàng loạt email để gửi thư OTP.
     */
    private static final int MAX_OTP_PER_WINDOW = 20;

    /**
     * Duyệt danh sách / hồ sơ gia sư công khai, theo IP. Rộng (người thật lật nhiều trang) nhưng đủ chặn script quét toàn bộ
     * danh sách gia sư.
     */
    private static final int MAX_TUTOR_BROWSE_PER_WINDOW = 120;

    /** Affiliate link clicks per IP per window: wide (a school NAT shares one IP) but stops click-count inflation. */
    private static final int MAX_AFFILIATE_CLICKS_PER_WINDOW = 60;

    /** Form CRM công khai: mỗi IP trong 10 phút (rộng hơn form liên hệ vì hội trường dùng chung IP) và tổng mỗi giờ. */
    private static final int MAX_CRM_FORM_PER_IP_PER_WINDOW = 30;
    private static final int MAX_CRM_FORM_PER_HOUR = 300;

    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final Duration TENANT_WINDOW = Duration.ofHours(1);

    private final RateLimitStore store;
    private final MeterRegistry meters;

    public LeadIntakeRateLimiter(RateLimitStore store, MeterRegistry meters) {
        this.store = store;
        this.meters = meters;
    }

    /** Form công khai trên trang tenant. @return true nếu request được phép đi tiếp. */
    public boolean tryAcquireForm(String clientIp, String tenantSlug) {
        return tryAcquireIpWide(clientIp, "tenant_form") && tryAcquireKeyed(clientIp, tenantSlug);
    }

    /**
     * Một (IP, khoá) — không cộng vào hạn mức theo IP của mọi form. Dành cho trang công khai không phải form
     * intake (xác thực chứng chỉ...), để chúng không ăn hạn mức của form liên hệ cùng IP.
     */
    public boolean tryAcquireKeyed(String clientIp, String key) {
        return tryAcquire("tenant_form", "form|" + clientIp + "|" + key, MAX_FORM_PER_WINDOW, WINDOW,
                () -> log.warn("Lead form rate limit hit: key={}", key));
    }

    /**
     * Trần theo tenant cho MỌI IP. Chỉ gọi SAU khi request đã qua xác minh người thật: nếu tính trước, vài IP
     * gửi request rác (token sai, webhook sai chữ ký) là đủ làm tenant bị khoá form cả giờ.
     */
    public boolean tryAcquireTenantTotal(String tenantSlug) {
        return tryAcquire("tenant_total", "tenant|" + tenantSlug, MAX_PER_TENANT_PER_HOUR, TENANT_WINDOW,
                () -> log.warn("Tenant-wide intake limit hit: tenant={}", tenantSlug));
    }

    /**
     * Form liên hệ chung trên website (không thuộc trường nào). Khoá theo IP: form này gửi email cho đội sales và tạo
     * khách trong CRM nên là đích của bot gửi spam hàng loạt.
     */
    public boolean tryAcquireContactForm(String clientIp) {
        return tryAcquireIpWide(clientIp, "contact")
                && tryAcquire("contact", "contact|" + clientIp, MAX_FORM_PER_WINDOW, WINDOW,
                        () -> log.warn("Contact form rate limit hit"));
    }

    /** Form public không thuộc tenant, phân bucket theo endpoint và IP. */
    public boolean tryAcquirePublicIntake(String clientIp, String endpoint) {
        return tryAcquireIpWide(clientIp, endpoint)
                && tryAcquire(endpoint, "public|" + endpoint + "|" + clientIp, MAX_FORM_PER_WINDOW, WINDOW,
                        () -> log.warn("Public intake rate limit hit: endpoint={}", endpoint));
    }

    /**
     * Form CRM công khai (Phase F), theo (IP, form). KHÔNG cộng vào hạn mức theo IP của mọi form: cả hội trường dùng chung
     * một wifi nên nhiều người thật cùng IP điền một form sự kiện. Kiểm TRƯỚC bước xác minh Turnstile.
     */
    public boolean tryAcquireCrmFormIp(String clientIp, String slug) {
        return tryAcquire("crm_form", "crmform|" + slug + "|" + clientIp, MAX_CRM_FORM_PER_IP_PER_WINDOW, WINDOW,
                () -> log.warn("CRM form rate limit hit"));
    }

    /** Trần tổng của một form cho mọi IP. Chỉ gọi SAU khi qua Turnstile, như {@link #tryAcquireTenantTotal}. */
    public boolean tryAcquireCrmFormTotal(String slug) {
        return tryAcquire("crm_form", "crmform-total|" + slug, MAX_CRM_FORM_PER_HOUR, TENANT_WINDOW,
                () -> log.warn("CRM form total limit hit"));
    }

    /** Public affiliate click tracking, per IP only (vanity metric, not an intake form). */
    public boolean tryAcquireAffiliateClick(String clientIp) {
        return tryAcquire("affiliate_click", "affclick|" + clientIp, MAX_AFFILIATE_CLICKS_PER_WINDOW, WINDOW,
                () -> log.warn("Affiliate click rate limit hit"));
    }

    /** @param step "request" (gửi mã) hoặc "verify" (nhập mã) */
    public boolean tryAcquireTalentOtp(String clientIp, String step) {
        return tryAcquire("talent_otp", "otp|" + step + "|" + clientIp, MAX_OTP_PER_WINDOW, WINDOW,
                () -> log.warn("Talent OTP rate limit hit: step={}", step));
    }

    public boolean tryAcquireTutorBrowse(String clientIp) {
        return tryAcquire("tutor_browse", "tutors|" + clientIp, MAX_TUTOR_BROWSE_PER_WINDOW, WINDOW,
                () -> log.warn("Public tutor browse rate limit hit"));
    }

    public boolean tryAcquireVerification(String clientIp, String documentType) {
        return tryAcquire("verification", "verify|" + clientIp + "|" + documentType, MAX_VERIFICATION_PER_WINDOW, WINDOW,
                () -> log.warn("Document verification rate limit hit: type={}", documentType));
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
        return tryAcquire("webhook", "hook|" + tenantSlug, MAX_WEBHOOK_PER_WINDOW, WINDOW,
                () -> log.warn("Lead webhook rate limit hit: tenant={}", tenantSlug));
    }

    private boolean tryAcquireIpWide(String clientIp, String bucketLabel) {
        return tryAcquire(bucketLabel, "ip|" + clientIp, MAX_PER_IP_ACROSS_FORMS, WINDOW,
                () -> log.warn("Per-IP intake limit hit: bucket={}", bucketLabel));
    }

    /**
     * @param bucketLabel low-cardinality metric label (never an IP, slug or other identifier)
     */
    private boolean tryAcquire(String bucketLabel, String key, int maxPerWindow, Duration window, Runnable onReject) {
        if (store.increment(key, window) > maxPerWindow) {
            onReject.run();
            meters.counter("public_intake_rate_limited_total", "endpoint", safeLabel(bucketLabel)).increment();
            return false;
        }
        return true;
    }

    private static String safeLabel(String label) {
        return label != null && label.matches("[a-z0-9_]{1,40}") ? label : "invalid";
    }
}
