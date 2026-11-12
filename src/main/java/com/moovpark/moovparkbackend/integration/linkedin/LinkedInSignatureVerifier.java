package com.moovpark.moovparkbackend.integration.linkedin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Kiểm chữ ký webhook LinkedIn trên nguyên body thô.
 *
 * <p>LinkedIn có thể gửi hex hoặc base64 tuỳ cấu hình; chấp nhận cả hai, có hoặc không tiền tố {@code sha256=}. So sánh
 * constant-time. Không có secret thì từ chối hết.</p>
 */
@Component
public class LinkedInSignatureVerifier {

    private final String secret;

    public LinkedInSignatureVerifier(@Value("${app.crm.linkedin.webhook-secret:}") String secret) {
        this.secret = secret == null ? "" : secret.trim();
    }

    public boolean verify(String rawBody, String signatureHeader) {
        if (secret.isBlank() || rawBody == null || signatureHeader == null) return false;
        String value = signatureHeader.trim();
        if (value.startsWith("sha256=")) value = value.substring("sha256=".length());
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            byte[] actual;
            if (value.matches("[0-9a-fA-F]{64}")) actual = HexFormat.of().parseHex(value);
            else actual = Base64.getDecoder().decode(value);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception ex) {
            return false;
        }
    }
}
