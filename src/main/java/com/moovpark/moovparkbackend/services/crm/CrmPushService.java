package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.integration.webpush.CrmPushSender;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Đăng ký nhận thông báo trình duyệt (Web Push) và gửi tới các thiết bị của một người.
 *
 * <p>Mỗi endpoint là một trình duyệt; đăng ký lại cùng endpoint sẽ chuyển chủ sở hữu sang người vừa đăng nhập. Endpoint chết
 * (404/410) bị xoá ngay. Payload chỉ có tiêu đề, câu mô tả ngắn và đường dẫn CRM; không chứa dữ liệu khách.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CrmPushService {

    public record Status(boolean enabled, boolean configured, String publicKey, long subscriptions) {}

    private final JdbcTemplate jdbc;
    private final CrmPushSender sender;
    private final ObjectMapper objectMapper;

    @Value("${app.crm.push.enabled:false}")
    private boolean enabled;
    @Value("${app.crm.push.public-key:}")
    private String webPushPublicKey;
    @Value("${app.crm.push.allowed-hosts:fcm.googleapis.com,android.googleapis.com,updates.push.services.mozilla.com,web.push.apple.com,notify.windows.com}")
    private String allowedHosts;

    public Status status(Integer userId) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM crm_push_subscriptions WHERE user_id = ?", Long.class, userId);
        boolean ready = sender.configured();
        return new Status(enabled, ready, ready ? clean(webPushPublicKey) : null, count == null ? 0 : count);
    }

    @Transactional
    public void subscribe(Integer userId, String endpoint, String p256dh, String auth, String userAgent) {
        if (!enabled || !sender.configured()) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CRM_PUSH_DISABLED",
                    "Thông báo trình duyệt chưa được bật trên máy chủ này");
        }
        String url = clean(endpoint);
        if (url == null || !url.startsWith("https://") || url.length() > 4000) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CRM_PUSH_ENDPOINT_INVALID",
                    "Endpoint Web Push không hợp lệ");
        }
        // Endpoint do trình duyệt gửi lên; chỉ nhận host của nhà cung cấp push, tránh biến server thành proxy SSRF.
        String host;
        try {
            host = java.net.URI.create(url).getHost();
        } catch (IllegalArgumentException ex) {
            host = null;
        }
        if (host == null || !hostAllowed(host)) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CRM_PUSH_ENDPOINT_INVALID",
                    "Endpoint Web Push không thuộc nhà cung cấp được hỗ trợ");
        }
        String key = clean(p256dh);
        String secret = clean(auth);
        if (key == null || key.length() > 200 || secret == null || secret.length() > 100) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("CRM_PUSH_KEYS_INVALID",
                    "Khoá Web Push không hợp lệ");
        }
        jdbc.update("""
                INSERT INTO crm_push_subscriptions (user_id, endpoint, p256dh, auth, user_agent, last_seen_at)
                VALUES (?, ?, ?, ?, ?, now())
                ON CONFLICT (endpoint) DO UPDATE SET user_id = EXCLUDED.user_id, p256dh = EXCLUDED.p256dh,
                    auth = EXCLUDED.auth, user_agent = EXCLUDED.user_agent, last_seen_at = now()
                """, userId, url, key, secret, truncate(userAgent, 300));
    }

    @Transactional
    public void unsubscribe(Integer userId, String endpoint) {
        String url = clean(endpoint);
        if (url != null) jdbc.update("DELETE FROM crm_push_subscriptions WHERE endpoint = ? AND user_id = ?", url, userId);
    }

    /** Gửi tới mọi trình duyệt của người nhận. Trả số endpoint đã gửi thành công. */
    public int sendToUser(Integer userId, String title, String body, String url, String tag) {
        if (!enabled || !sender.configured()) return 0;
        List<Sub> subs = jdbc.query("SELECT endpoint, p256dh, auth FROM crm_push_subscriptions WHERE user_id = ?",
                (rs, i) -> new Sub(rs.getString(1), rs.getString(2), rs.getString(3)), userId);
        if (subs.isEmpty()) return 0;
        String json;
        try {
            json = objectMapper.writeValueAsString(Map.of(
                    "title", title == null ? "MoovPark CRM" : title,
                    "body", body == null ? "" : body,
                    "url", url == null ? "/admin/crm/today" : url,
                    "tag", tag == null ? "" : tag));
        } catch (Exception ex) {
            log.warn("[CRM-PUSH] không dựng được payload: {}", ex.getClass().getSimpleName());
            return 0;
        }
        int sent = 0;
        for (Sub sub : subs) {
            if (sender.send(sub.endpoint(), sub.p256dh(), sub.auth(), json)) sent++;
            else {
                jdbc.update("DELETE FROM crm_push_subscriptions WHERE endpoint = ?", sub.endpoint());
            }
        }
        return sent;
    }

    private record Sub(String endpoint, String p256dh, String auth) {}

    private static String clean(String value) {
        if (value == null) return null;
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }

    private static String truncate(String value, int max) {
        String v = clean(value);
        return v == null || v.length() <= max ? v : v.substring(0, max);
    }

    private boolean hostAllowed(String rawHost) {
        String host = rawHost.toLowerCase(java.util.Locale.ROOT);
        for (String allowed : allowedHosts.split(",")) {
            String h = allowed.trim().toLowerCase(java.util.Locale.ROOT);
            if (!h.isEmpty() && (host.equals(h) || host.endsWith("." + h))) return true;
        }
        return false;
    }
}
