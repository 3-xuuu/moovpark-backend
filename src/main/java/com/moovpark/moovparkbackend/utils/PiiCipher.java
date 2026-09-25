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
 * Mã hoá đối xứng PII (SDT/địa chỉ/CCCD) at rest — AES-256-GCM, cùng thuật
 * toán {@link TokenCipher} nhưng KHOÁ RIÊNG (defense in depth — lộ khoá token
 * thanh toán/social không kéo theo lộ PII người dùng, và ngược lại).
 *
 * <p>WHY random IV (không dùng chế độ deterministic)?
 * -> An toàn hơn (cùng plaintext ra ciphertext khác nhau mỗi lần), nhưng ĐÁNH
 *    ĐỔI: KHÔNG dùng được cho cột cần WHERE/JOIN exact-match hay UNIQUE
 *    constraint (ciphertext đổi mỗi lần ghi → so sánh trực tiếp trong SQL vô
 *    nghĩa). Vì vậy converter dùng cipher này CHỈ áp cho field thuần hiển thị
 *    (SDT liên hệ, địa chỉ, CCCD) — KHÔNG áp cho email/username vốn cần tra
 *    cứu exact-match + UNIQUE ở nhiều bảng (User/Parent/Teacher/Partner/Staff...).
 *    Mã hoá email đúng cách cần thêm cột "blind index" (HMAC) riêng để tra cứu
 *    — việc lớn hơn, chưa làm ở đây.</p>
 *
 * <p>WHY static holder thay vì Spring @Autowired thẳng vào AttributeConverter?
 * -> JPA/Hibernate tự khởi tạo AttributeConverter (không qua Spring container
 *    theo mặc định) nên @Autowired field sẽ luôn null. Bean này tự đăng ký vào
 *    {@link #INSTANCE} lúc Spring khởi động xong, converter đọc qua
 *    {@link #instance()} — pattern chuẩn cho DI vào JPA converter.</p>
 */
@Slf4j
@Component
public class PiiCipher {

    private static final String ALGO = "AES/GCM/NoPadding";
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static volatile PiiCipher INSTANCE;

    @Value("${app.crypto.pii-key:}")
    private String keyBase64;

    private SecretKeySpec key;

    @PostConstruct
    void init() {
        if (keyBase64 == null || keyBase64.isBlank()) {
            log.warn("app.crypto.pii-key chưa cấu hình — mã hoá PII sẽ ném lỗi khi được gọi.");
        } else {
            byte[] raw = Base64.getDecoder().decode(keyBase64.trim());
            if (raw.length != 32) {
                throw new IllegalStateException(
                        "app.crypto.pii-key must be Base64 of exactly 32 bytes (AES-256), received " + raw.length);
            }
            this.key = new SecretKeySpec(raw, "AES");
        }
        INSTANCE = this;
    }

    /** Đọc bởi {@link EncryptedStringConverter} — null nếu Spring context chưa khởi động xong. */
    static PiiCipher instance() {
        return INSTANCE;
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
            throw new IllegalStateException("Could not encrypt PII: " + e.getMessage(), e);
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
            throw new IllegalStateException("Could not decrypt PII: " + e.getMessage(), e);
        }
    }

    private void ensureReady() {
        if (key == null) {
            throw new IllegalStateException("app.crypto.pii-key is not configured — cannot encrypt/decrypt PII.");
        }
    }
}
