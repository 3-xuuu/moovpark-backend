package com.moovpark.moovparkbackend.services.talent;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Token huỷ thư báo tin mới, ổn định theo từng tìm kiếm: {@code <searchId>.<base64url(HMAC-SHA256(khoá, "talent-alert-unsub:" + searchId))>}.
 * Ổn định nên link trong thư cũ vẫn dùng được sau các thư sau. Dùng chung khoá HMAC của blind index
 * ({@code app.crypto.pii-index-key}, rồi {@code app.crypto.pii-key}); thiếu cả hai thì KHÔNG ký (không rơi về băm không khoá, vì
 * token đoán được là token giả được).
 */
@Component
public class TalentAlertTokens {

    private static final String PURPOSE = "talent-alert-unsub:";

    @Value("${app.crypto.pii-index-key:}")
    private String indexKeyBase64;

    @Value("${app.crypto.pii-key:}")
    private String piiKeyBase64;

    private SecretKeySpec key;

    @PostConstruct
    void init() {
        String chosen = hasText(indexKeyBase64) ? indexKeyBase64 : hasText(piiKeyBase64) ? piiKeyBase64 : null;
        if (chosen != null) key = new SecretKeySpec(Base64.getDecoder().decode(chosen.trim()), "HmacSHA256");
    }

    /** @throws IllegalStateException khi chưa cấu hình khoá: thư không được gửi kèm link huỷ không ký được. */
    public String sign(int searchId) {
        return searchId + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(mac(searchId));
    }

    /** @return id tìm kiếm nếu token đúng chữ ký; null với mọi trường hợp khác (sai hình dạng, sai chữ ký, thiếu khoá). */
    public Integer verify(String token) {
        if (token == null || key == null || token.length() > 100) return null;
        int dot = token.indexOf('.');
        if (dot < 1 || dot > 10) return null;
        try {
            int id = Integer.parseInt(token.substring(0, dot));
            byte[] given = Base64.getUrlDecoder().decode(token.substring(dot + 1));
            return MessageDigest.isEqual(mac(id), given) ? id : null;
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    /**
     * Dấu vân tay một chiều của một giá trị (IP người báo cáo) để chống báo cáo lặp mà không lưu IP. Có khoá thì HMAC, chưa
     * cấu hình khoá (máy dev) thì SHA-256 thường: đây chỉ là khoá chống trùng, không phải chữ ký nên không từ chối khi thiếu khoá.
     */
    public String fingerprint(String value) {
        try {
            byte[] raw = value.getBytes(StandardCharsets.UTF_8);
            byte[] out;
            if (key == null) {
                out = MessageDigest.getInstance("SHA-256").digest(raw);
            } else {
                Mac mac = Mac.getInstance("HmacSHA256");
                mac.init(key);
                out = mac.doFinal(raw);
            }
            return java.util.HexFormat.of().formatHex(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Chữ ký HMAC cho một mục đích riêng (base64url), dùng chung khoá với token huỷ thư. Khác {@link #fingerprint}: đây là chữ ký
     * thật nên thiếu khoá thì KHÔNG ký.
     *
     * @throws IllegalStateException khi chưa cấu hình khoá
     */
    public String signature(String purpose, String payload) {
        if (key == null) throw new IllegalStateException("app.crypto.pii-index-key is not configured.");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    mac.doFinal((purpose + ":" + payload).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** So sánh hằng thời gian; thiếu khoá hoặc chữ ký sai hình dạng đều trả false. */
    public boolean signatureMatches(String purpose, String payload, String given) {
        if (key == null || given == null || given.length() > 100) return false;
        return MessageDigest.isEqual(signature(purpose, payload).getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] mac(int searchId) {
        if (key == null) throw new IllegalStateException("app.crypto.pii-index-key is not configured.");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal((PURPOSE + searchId).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
