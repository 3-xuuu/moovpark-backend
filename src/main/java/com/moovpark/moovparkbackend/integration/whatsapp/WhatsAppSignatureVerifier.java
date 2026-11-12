package com.moovpark.moovparkbackend.integration.whatsapp;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Kiểm chữ ký webhook Meta ({@code X-Hub-Signature-256: sha256=<hex>}) trên nguyên body thô.
 *
 * <p>Thiếu app secret hoặc chữ ký thì từ chối. So sánh bằng {@link MessageDigest#isEqual} để không lộ thời gian.</p>
 */
@Component
public class WhatsAppSignatureVerifier {

    private final String appSecret;

    public WhatsAppSignatureVerifier(@Value("${app.crm.whatsapp.app-secret:}") String appSecret) {
        this.appSecret = appSecret;
    }

    public boolean verify(String rawBody, String signatureHeader) {
        if (appSecret == null || appSecret.isBlank() || rawBody == null || signatureHeader == null) return false;
        String value = signatureHeader.trim();
        if (value.startsWith("sha256=")) value = value.substring("sha256=".length());
        if (!value.matches("[0-9a-fA-F]{64}")) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(expected, HexFormat.of().parseHex(value));
        } catch (Exception ex) {
            return false;
        }
    }
}
