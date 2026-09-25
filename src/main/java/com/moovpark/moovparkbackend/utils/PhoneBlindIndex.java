package com.moovpark.moovparkbackend.utils;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Blind index cho SĐT phụ huynh — cho phép MÃ HOÁ cột {@code parents.phone}
 * (AES-GCM random IV, xem {@link PiiCipher}) mà lễ tân vẫn tra cứu được học sinh
 * theo SĐT.
 *
 * <p>Ciphertext random-IV không so sánh được trong SQL, nên lưu thêm 2 cột phụ:
 * <ul>
 *   <li>{@code phone_hash} = HMAC-SHA256(số đã chuẩn hoá) — tra cứu CHÍNH XÁC.
 *       HMAC có khoá (không phải SHA thường) vì không gian SĐT chỉ ~10^10, hash
 *       không khoá bị brute-force trong vài phút nếu lộ DB.</li>
 *   <li>{@code phone_tail} = 4 số cuối plaintext — tra cứu MỘT PHẦN (lễ tân gõ
 *       đuôi số). 4 số cuối một mình không định danh được ai (10^4 khả năng),
 *       là mức lộ chấp nhận được, cùng cách ngân hàng/ví hiển thị "***6789".</li>
 * </ul>
 * Chuỗi tìm kiếm được phân loại ở {@link #searchTerms(String)}: ≥7 chữ số → khớp
 * hash; 3–6 chữ số → khớp đuôi; còn lại → không phải SĐT (query chỉ so tên/email).
 *
 * <p>Chuẩn hoá = giữ lại chữ số. "+84 912-345-678" và "0912345678" là 2 số KHÁC
 * nhau với index này — chấp nhận, vì dữ liệu nhập ở cùng 1 trung tâm thường
 * cùng 1 kiểu; ghép mã quốc gia đúng cho 8 nước là việc khác.</p>
 *
 * <p>Khoá HMAC riêng ({@code app.crypto.pii-index-key}); thiếu thì rơi về khoá
 * pii-key; thiếu cả 2 (dev/local) → SHA-256 không khoá + warn, để dev không vỡ
 * luồng tạo phụ huynh — cùng triết lý fail-open của {@link EncryptedStringConverter}.
 * Static holder để JPA lifecycle callback trên entity gọi được (JPA không inject
 * Spring bean vào entity), cùng pattern {@link PiiCipher#instance()}.</p>
 */
@Slf4j
@Component
public class PhoneBlindIndex {

    public static final int TAIL_LEN = 4;
    private static final int MIN_EXACT_DIGITS = 7;
    private static final int MIN_TAIL_DIGITS = 3;

    private static volatile PhoneBlindIndex INSTANCE;

    @Value("${app.crypto.pii-index-key:}")
    private String indexKeyBase64;

    @Value("${app.crypto.pii-key:}")
    private String piiKeyBase64;

    private SecretKeySpec hmacKey;

    @PostConstruct
    void init() {
        String chosen = firstNonBlank(indexKeyBase64, piiKeyBase64);
        if (chosen == null) {
            log.warn("app.crypto.pii-index-key chưa cấu hình — phone_hash dùng SHA-256 không khoá (chỉ nên ở dev/local).");
        } else {
            byte[] raw = Base64.getDecoder().decode(chosen.trim());
            this.hmacKey = new SecretKeySpec(raw, "HmacSHA256");
        }
        INSTANCE = this;
    }

    /** null nếu Spring context chưa khởi động xong (entity callback chạy sớm). */
    public static PhoneBlindIndex instance() {
        return INSTANCE;
    }

    /** Giữ lại chữ số; null/rỗng → null. */
    public static String normalize(String phone) {
        if (phone == null) return null;
        String digits = phone.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? null : digits;
    }

    /** Base64(HMAC-SHA256(digits)) — null nếu không có chữ số nào. */
    public String hash(String phone) {
        String digits = normalize(phone);
        if (digits == null) return null;
        return digest(digits);
    }

    /** Như {@link #hash} nhưng qua INSTANCE và trả "" thay vì null — cho default method trong repository. */
    public static String hashOrEmpty(String phone) {
        PhoneBlindIndex i = INSTANCE;
        if (i == null || phone == null) return "";
        String h = i.hash(phone);
        return h == null ? "" : h;
    }

    /** 4 số cuối (hoặc ít hơn nếu số ngắn) — null nếu không có chữ số nào. */
    public static String tail(String phone) {
        String digits = normalize(phone);
        if (digits == null) return null;
        return digits.length() <= TAIL_LEN ? digits : digits.substring(digits.length() - TAIL_LEN);
    }

    /**
     * Tham số truyền vào query tìm kiếm. Cả 2 field rỗng ("" chứ không null — JPQL
     * so {@code :x <> ''} ổn định hơn IS NULL trên PG, xem gotcha School Web) khi
     * chuỗi không phải SĐT.
     */
    public record SearchTerms(String phoneHash, String phoneTail) {
        public static final SearchTerms NONE = new SearchTerms("", "");
    }

    public SearchTerms searchTerms(String search) {
        String digits = normalize(search);
        if (digits == null) return SearchTerms.NONE;
        // Chuỗi có chữ cái lẫn số ("Nguyen 0912") → coi là tên, không phải SĐT.
        if (!search.replaceAll("[\\s()+.\\-]", "").equals(digits)) return SearchTerms.NONE;
        if (digits.length() >= MIN_EXACT_DIGITS) return new SearchTerms(digest(digits), "");
        if (digits.length() >= MIN_TAIL_DIGITS) return new SearchTerms("", digits);
        return SearchTerms.NONE;
    }

    private String digest(String digits) {
        try {
            byte[] out;
            if (hmacKey != null) {
                Mac mac = Mac.getInstance("HmacSHA256");
                mac.init(hmacKey);
                out = mac.doFinal(digits.getBytes(StandardCharsets.UTF_8));
            } else {
                out = MessageDigest.getInstance("SHA-256").digest(digits.getBytes(StandardCharsets.UTF_8));
            }
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("Could not compute the phone blind index: " + e.getMessage(), e);
        }
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a;
        if (b != null && !b.isBlank()) return b;
        return null;
    }
}
