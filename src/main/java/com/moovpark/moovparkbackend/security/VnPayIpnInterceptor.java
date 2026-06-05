package com.moovpark.moovparkbackend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * VnPayIpnInterceptor — whitelist IP server VNPAY cho endpoint IPN.
 *
 * WHY cần lớp này dù IPN đã verify HMAC-SHA512?
 * -> Defense-in-depth theo yêu cầu go-live VNPAY: chặn ngay tại biên các request
 *    IPN từ IP lạ (spam/probe/replay) TRƯỚC khi vào controller. HMAC là lớp 2,
 *    IP whitelist là lớp 1 — kẻ tấn công không có IP VNPAY thì không chạm tới
 *    logic xử lý.
 *
 * WHY HandlerInterceptor thay vì Servlet Filter?
 * -> Chỉ cần áp cho 1 path (/api/payments/ipn/**), đăng ký qua WebConfig gọn gàng,
 *    không cần can thiệp filter chain của Spring Security (IPN đã permitAll ở đó).
 *
 * WHY resolve qua X-Forwarded-For?
 * -> Deploy sau reverse proxy (nginx/Cloudflare) → request.getRemoteAddr() trả IP
 *    proxy, KHÔNG phải IP VNPAY → whitelist luôn fail. Phải lấy IP gốc ở đầu chuỗi
 *    X-Forwarded-For ("client, proxy1, proxy2").
 */
@Component
@Slf4j
public class VnPayIpnInterceptor implements HandlerInterceptor {

    /** Request attribute keys để controller đọc lại kết quả resolve, tránh tính 2 lần. */
    public static final String ATTR_SOURCE_IP = "vnpay.ipn.sourceIp";
    public static final String ATTR_IP_ALLOWED = "vnpay.ipn.ipAllowed";

    @Value("${app.vnpay.ipn-allowed-ips:}")
    private String allowedIpsCsv;

    /** true = chặn 403 IP lạ; false = chỉ log (monitor mode khi rollout/debug). */
    @Value("${app.vnpay.ipn-ip-enforce:true}")
    private boolean enforce;

    private Set<String> allowedIps;

    private Set<String> allowedIps() {
        // Lazy-parse CSV 1 lần, cache lại. Không parse mỗi request.
        if (allowedIps == null) {
            allowedIps = new HashSet<>();
            if (allowedIpsCsv != null && !allowedIpsCsv.isBlank()) {
                Arrays.stream(allowedIpsCsv.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .forEach(allowedIps::add);
            }
        }
        return allowedIps;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String sourceIp = resolveClientIp(request);
        boolean allowed = allowedIps().contains(sourceIp);

        // Lưu lại cho controller ghi audit log (ip_allowed + source_ip).
        request.setAttribute(ATTR_SOURCE_IP, sourceIp);
        request.setAttribute(ATTR_IP_ALLOWED, allowed);

        if (allowed) {
            return true;
        }

        // IP lạ: monitor mode vẫn cho qua (để controller log), enforce thì chặn 403.
        if (!enforce) {
            log.warn("VNPAY IPN from NON-whitelisted IP (monitor mode, allowed): {}", sourceIp);
            return true;
        }

        log.warn("VNPAY IPN BLOCKED — IP not in whitelist: {}", sourceIp);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        // Trả format {RspCode,Message} để VNPAY parse được (dù bị chặn).
        response.getWriter().write("{\"RspCode\":\"99\",\"Message\":\"IP not allowed\"}");
        return false;
    }

    /**
     * Lấy IP gốc — ưu tiên phần tử ĐẦU của X-Forwarded-For (client thật = VNPAY),
     * fallback getRemoteAddr() khi không có proxy.
     */
    public static String resolveClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank() && !"unknown".equalsIgnoreCase(xff)) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
