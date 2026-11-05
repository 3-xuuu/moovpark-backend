package com.moovpark.moovparkbackend.integration.meta;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Client gọi Meta Graph API (Facebook + Instagram) — server-to-server.
 *
 * <p><b>Mô hình một App:</b> MoovPark sở hữu đúng một Meta App. App Secret + verify
 * token là bí mật GLOBAL nằm ở server, KHÔNG phải token của từng trung tâm. Mỗi trung
 * tâm chỉ cấp quyền một (hoặc vài) Page qua OAuth; đổi lại ta nhận Page Access Token
 * riêng cho Page đó — đó mới là thứ per-tenant.</p>
 *
 * <p>IG business account gắn vào một FB Page nên một lượt OAuth phủ cả hai bề mặt.</p>
 *
 * <p>Tham chiếu:
 *   <ul>
 *     <li>OAuth code → user token: {@code GET /oauth/access_token}</li>
 *     <li>User token → long-lived: {@code grant_type=fb_exchange_token}</li>
 *     <li>Danh sách Page: {@code GET /me/accounts}</li>
 *     <li>Subscribe webhook: {@code POST /{page-id}/subscribed_apps}</li>
 *     <li>Lấy dữ liệu Lead Ads: {@code GET /{leadgen-id}}</li>
 *   </ul>
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MetaGraphClient {

    private final RestTemplate restTemplate;

    @Value("${app.meta.app-id:}")
    private String appId;

    @Value("${app.meta.app-secret:}")
    private String appSecret;

    /** Chuỗi tự chọn, khớp với cấu hình ở Meta App webhook — dùng cho GET verify challenge. */
    @Value("${app.meta.verify-token:}")
    private String verifyToken;

    @Value("${app.meta.graph-version:v19.0}")
    private String graphVersion;

    /** Phải khớp URI đã whitelist trong Meta App (Facebook Login settings). */
    @Value("${app.meta.redirect-uri:}")
    private String redirectUri;

    /**
     * ID của một Login Configuration (Facebook Login FOR BUSINESS). Khi có giá trị,
     * quyền do configuration định nghĩa nên URL truyền {@code config_id} và KHÔNG truyền
     * {@code scope} (Meta bỏ qua scope khi có config_id). Rỗng = App kiểu consumer
     * Facebook Login, liệt kê scope trực tiếp.
     */
    @Value("${app.meta.login-config-id:}")
    private String loginConfigId;

    public boolean isConfigured() {
        return notBlank(appId) && notBlank(appSecret) && notBlank(redirectUri);
    }

    public String verifyToken() {
        return verifyToken;
    }

    private String graph() {
        return "https://graph.facebook.com/" + graphVersion;
    }

    // ─────────────────────────── OAuth ───────────────────────────

    /**
     * URL mở hộp thoại đăng nhập Facebook cho chủ trung tâm. {@code state} phải là
     * chuỗi đã ký/gắn phiên để chống CSRF khi Meta redirect trả về.
     */
    public String buildLoginUrl(String state) {
        ensureConfigured();
        UriComponentsBuilder url = UriComponentsBuilder
                .fromHttpUrl("https://www.facebook.com/" + graphVersion + "/dialog/oauth")
                .queryParam("client_id", appId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("state", state)
                .queryParam("response_type", "code");
        if (notBlank(loginConfigId)) {
            // Facebook Login for Business: quyền nằm trong Login Configuration.
            // KHÔNG kèm scope — Meta lấy quyền từ config_id.
            url.queryParam("config_id", loginConfigId);
        } else {
            // Consumer Facebook Login: liệt kê scope trực tiếp. leads_retrieval là quyền
            // BẮT BUỘC để subscribe field `leadgen` cho Page — ads_management KHÔNG thay
            // được (chỉ đủ cho phần đọc lead), nên đã gỡ khỏi cả scope lẫn App Review.
            // Danh sách này khớp ĐÚNG bộ quyền đã nộp App Review 2026-07-30; thêm quyền
            // chưa được duyệt vào đây sẽ làm hộp thoại OAuth báo lỗi với user ngoài.
            url.queryParam("scope",
                    "pages_show_list,pages_manage_metadata,"
                            + "pages_read_engagement,leads_retrieval");
        }
        return url.toUriString();
    }

    /** Đổi authorization code lấy user access token (ngắn hạn). */
    public String exchangeCodeForUserToken(String code) {
        ensureConfigured();
        String url = UriComponentsBuilder.fromHttpUrl(graph() + "/oauth/access_token")
                .queryParam("client_id", appId)
                .queryParam("client_secret", appSecret)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("code", code)
                .toUriString();
        JsonNode body = getJson(url);
        String token = body.path("access_token").asText(null);
        if (token == null) {
            throw new IllegalStateException("Meta did not return an access_token when exchanging the code.");
        }
        return token;
    }

    /**
     * Đổi user token ngắn hạn lấy token dài hạn (~60 ngày). Page token lấy TỪ user
     * token dài hạn sẽ không hết hạn cứng (long-lived) — đó là lý do phải đổi trước
     * khi liệt kê Page.
     */
    public String exchangeForLongLivedUserToken(String shortToken) {
        ensureConfigured();
        String url = UriComponentsBuilder.fromHttpUrl(graph() + "/oauth/access_token")
                .queryParam("grant_type", "fb_exchange_token")
                .queryParam("client_id", appId)
                .queryParam("client_secret", appSecret)
                .queryParam("fb_exchange_token", shortToken)
                .toUriString();
        return getJson(url).path("access_token").asText(shortToken);
    }

    /** Trang mà người dùng quản lý + Page Access Token + IG account gắn kèm (nếu có). */
    public List<Page> listManagedPages(String userToken) {
        ensureConfigured();
        // KHÔNG dùng field-expansion "instagram_business_account{id,username}": Graph cần
        // dấu { } nguyên bản nhưng UriComponentsBuilder mã hoá thành %7B/%7D → 400 syntax
        // error. Field trơn trả về id (đủ để nhận diện Page có nối IG); username bỏ qua
        // vì chỉ để hiển thị.
        String url = UriComponentsBuilder.fromHttpUrl(graph() + "/me/accounts")
                .queryParam("fields", "id,name,access_token,instagram_business_account")
                .queryParam("access_token", userToken)
                .toUriString();
        JsonNode data = getJson(url).path("data");
        List<Page> pages = new ArrayList<>();
        if (data.isArray()) {
            for (JsonNode p : data) {
                JsonNode ig = p.path("instagram_business_account");
                pages.add(new Page(
                        p.path("id").asText(),
                        p.path("name").asText(),
                        p.path("access_token").asText(),
                        ig.hasNonNull("id") ? ig.path("id").asText() : null,
                        ig.hasNonNull("username") ? ig.path("username").asText() : null));
            }
        }
        return pages;
    }

    // ─────────────────────────── Webhook subscription ───────────────────────────

    /** Đăng ký nhận webhook (field leadgen) cho Page. Idempotent phía Meta. */
    public void subscribePage(String pageId, String pageToken, String fields) {
        ensureConfigured();
        String url = UriComponentsBuilder.fromHttpUrl(graph() + "/" + pageId + "/subscribed_apps")
                .queryParam("subscribed_fields", fields)
                .queryParam("access_token", pageToken)
                .toUriString();
        try {
            restTemplate.exchange(url, HttpMethod.POST, null, JsonNode.class);
        } catch (RuntimeException e) {
            // RestTemplate thường nhét cả URL (kèm access_token + page id) vào message. Không ném cause để stack trace
            // không lộ token/page id.
            String safe = redactPageId(redactToken(e.getMessage(), pageToken), pageId);
            throw new IllegalStateException("Meta subscribe page failed: " + safe);
        }
        log.info("Meta: subscribed page {} fields={}", pageId, fields);
    }

    /** Gỡ subscription khi trung tâm ngắt kết nối. Best-effort. */
    public void unsubscribePage(String pageId, String pageToken) {
        if (!isConfigured()) return;
        try {
            String url = UriComponentsBuilder.fromHttpUrl(graph() + "/" + pageId + "/subscribed_apps")
                    .queryParam("access_token", pageToken)
                    .toUriString();
            restTemplate.exchange(url, HttpMethod.DELETE, null, JsonNode.class);
            log.info("Meta: unsubscribed page {}", pageId);
        } catch (Exception e) {
            log.warn("Meta: unsubscribe page {} thất bại: {}", pageId,
                    redactPageId(redactToken(e.getMessage(), pageToken), pageId));
        }
    }

    // ─────────────────────────── Lead Ads ───────────────────────────

    /**
     * Lấy dữ liệu một lead từ Lead Ads. Payload webhook chỉ mang {@code leadgen_id};
     * thông tin phụ huynh (tên/sđt/email) phải fetch bằng Page token.
     */
    public JsonNode fetchLead(String leadgenId, String pageToken) {
        ensureConfigured();
        String url = UriComponentsBuilder.fromHttpUrl(graph() + "/" + leadgenId)
                // platform ("fb"/"ig") là thứ DUY NHẤT phân biệt lead đến từ Facebook hay
                // Instagram — thiếu nó thì mọi lead IG bị đếm thành FANPAGE, báo cáo nguồn sai.
                .queryParam("fields", "field_data,created_time,form_id,ad_id,campaign_name,platform")
                .queryParam("access_token", pageToken)
                .toUriString();
        try {
            return getJson(url);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Meta lead fetch failed: " + redactToken(e.getMessage(), pageToken));
        }
    }

    // ─────────────────────────── Chữ ký webhook ───────────────────────────

    /**
     * Kiểm chữ ký {@code X-Hub-Signature-256} của Meta trên body THÔ.
     *
     * <p>Meta ký bằng App Secret (bí mật global), header dạng {@code sha256=<hex>}.
     * Phải ký đúng byte đã truyền — parse rồi serialize lại là chữ ký vỡ.</p>
     */
    public boolean verifySignature(String rawBody, String headerValue) {
        if (headerValue == null || !headerValue.startsWith("sha256=") || appSecret.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8)));
            String provided = headerValue.substring("sha256=".length());
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    provided.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.warn("Meta: verifySignature lỗi: {}", e.getMessage());
            return false;
        }
    }

    // ─────────────────────────── Helpers ───────────────────────────

    private JsonNode getJson(String url) {
        JsonNode body = restTemplate.getForObject(url, JsonNode.class);
        if (body == null) {
            throw new IllegalStateException("Meta returned an empty body.");
        }
        if (body.has("error")) {
            String msg = body.path("error").path("message").asText("Unknown Meta error");
            throw new IllegalStateException("Meta API error: " + msg);
        }
        return body;
    }

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "Meta is not configured — app.meta.app-id + app.meta.app-secret + app.meta.redirect-uri are required");
        }
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    /** Lược token dạng thô, URL-encoded và mọi query {@code access_token=...} khỏi message Graph. */
    static String redactToken(String message, String token) {
        String safe = message == null ? "" : message;
        if (token != null && !token.isBlank()) {
            safe = safe.replace(token, "***");
            safe = safe.replace(URLEncoder.encode(token, StandardCharsets.UTF_8), "***");
        }
        return safe.replaceAll("(?i)(access_token=)[^&\\s\"']+", "$1***");
    }

    /** Page ID không phải bí mật cấp App nhưng không cần lộ nguyên trong log/response lỗi. */
    static String redactPageId(String message, String pageId) {
        String safe = message == null ? "" : message;
        if (pageId == null || pageId.isBlank()) return safe;
        String masked = pageId.length() <= 8 ? "****"
                : pageId.substring(0, 4) + "****" + pageId.substring(pageId.length() - 4);
        return safe.replace(pageId, masked);
    }

    /**
     * @param igAccountId id IG business account gắn với Page (null nếu Page không nối IG)
     * @param igUsername  username IG để hiển thị cho người dùng chọn đúng trang
     */
    public record Page(String id, String name, String accessToken, String igAccountId, String igUsername) {}
}
