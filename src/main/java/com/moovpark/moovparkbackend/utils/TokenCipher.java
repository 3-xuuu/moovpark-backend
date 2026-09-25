package com.moovpark.moovparkbackend.utils;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Mã hoá đối xứng token nhạy cảm để lưu at rest (AES-256-GCM).
 *
 * <p>Dùng cho Page Access Token của Meta: nó là credential gọi Graph API thay mặt
 * fanpage của trung tâm. DB bị lộ mà token nằm plaintext = kẻ tấn công đăng bài,
 * đọc tin nhắn, rút lead của mọi trường. GCM cho cả bí mật lẫn toàn vẹn (tag chống
 * sửa ciphertext), IV ngẫu nhiên 12 byte ghép trước ciphertext.</p>
 *
 * <p>Khoá lấy từ {@code app.crypto.token-key} (Base64 của 32 byte). KHÔNG hardcode,
 * KHÔNG commit — inject qua biến môi trường lúc deploy. Thiếu khoá thì bean vẫn khởi
 * động (để phần còn lại của app chạy), nhưng gọi encrypt/decrypt sẽ ném lỗi rõ ràng.</p>
 */
@Slf4j
@Component
public class TokenCipher {

    private static final String ALGO = "AES/GCM/NoPadding";
    private static final int IV_LEN = 12;      // GCM khuyến nghị 96-bit IV
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Value("${app.crypto.token-key:}")
    private String keyBase64;

    private SecretKeySpec key;

    @PostConstruct
    void init() {
        if (keyBase64 == null || keyBase64.isBlank()) {
            log.warn("app.crypto.token-key chưa cấu hình — mã hoá token sẽ ném lỗi khi được gọi.");
            return;
        }
        byte[] raw = Base64.getDecoder().decode(keyBase64.trim());
        if (raw.length != 32) {
            throw new IllegalStateException(
                    "app.crypto.token-key must be Base64 of exactly 32 bytes (AES-256), received " + raw.length);
        }
        this.key = new SecretKeySpec(raw, "AES");
    }

    public boolean isConfigured() {
        return key != null;
    }

    /** Plaintext → Base64(IV ‖ ciphertext ‖ tag). */
    public String encrypt(String plaintext) {
        ensureReady();
        try {
            byte[] iv = new byte[IV_LEN];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGO);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("Could not encrypt the token: " + e.getMessage(), e);
        }
    }

    /** Nghịch đảo {@link #encrypt}. Ciphertext bị sửa → GCM ném (tag không khớp). */
    public String decrypt(String stored) {
        ensureReady();
        try {
            byte[] all = Base64.getDecoder().decode(stored);
            byte[] iv = new byte[IV_LEN];
            System.arraycopy(all, 0, iv, 0, IV_LEN);
            Cipher cipher = Cipher.getInstance(ALGO);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] pt = cipher.doFinal(all, IV_LEN, all.length - IV_LEN);
            return new String(pt, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Could not decrypt the token: " + e.getMessage(), e);
        }
    }

    private void ensureReady() {
        if (key == null) {
            throw new IllegalStateException(
                    "app.crypto.token-key is not configured — cannot encrypt/decrypt the token.");
        }
    }
}
