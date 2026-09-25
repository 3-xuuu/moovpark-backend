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
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Blind index cho email / username — cho phép MÃ HOÁ 2 cột định danh này
 * (AES-GCM random IV, xem {@link PiiCipher}) mà login, dedupe import và các
 * {@code findByEmail} vẫn tra cứu exact-match được.
 *
 * <p>WHY phải làm cả {@code users.username} chứ không chỉ email? Vì username
 * = email ở hầu hết tài khoản (GV/PH/staff/partner/investor/affiliate/talent
 * đều {@code .username(email)}). Mã hoá email mà để username trần thì email
 * vẫn nằm plaintext trong DB — vô nghĩa.</p>
 *
 * <p>Chuẩn hoá = trim + lowercase: email vốn không phân biệt hoa/thường, và
 * "Admin"/"admin" login được như nhau là nới lỏng chấp nhận được (trước đây
 * so sánh exact). Hệ quả: 2 tài khoản cũ chỉ khác hoa/thường sẽ cùng hash —
 * vì vậy migration CHƯA đặt UNIQUE trên cột hash (kẻo backfill vỡ boot prod),
 * dedupe vẫn dựa vào {@code existsBy*} ở tầng service như trước.</p>
 *
 * <p>Cùng khoá HMAC với {@link PhoneBlindIndex} ({@code app.crypto.pii-index-key},
 * fallback pii-key, fallback SHA-256 không khoá cho dev). Static holder để
 * entity callback và default method trong repository gọi được.</p>
 */
@Slf4j
@Component
public class IdentityBlindIndex {

    private static volatile IdentityBlindIndex INSTANCE;

    @Value("${app.crypto.pii-index-key:}")
    private String indexKeyBase64;

    @Value("${app.crypto.pii-key:}")
    private String piiKeyBase64;

    private SecretKeySpec hmacKey;

    @PostConstruct
    void init() {
        String chosen = (indexKeyBase64 != null && !indexKeyBase64.isBlank()) ? indexKeyBase64
                : (piiKeyBase64 != null && !piiKeyBase64.isBlank()) ? piiKeyBase64 : null;
        if (chosen == null) {
            log.warn("app.crypto.pii-index-key chưa cấu hình — email/username hash dùng SHA-256 không khoá (chỉ nên ở dev/local).");
        } else {
            this.hmacKey = new SecretKeySpec(Base64.getDecoder().decode(chosen.trim()), "HmacSHA256");
        }
        INSTANCE = this;
    }

    /** null nếu Spring context chưa khởi động xong. */
    public static IdentityBlindIndex instance() {
        return INSTANCE;
    }

    /**
     * Tiện ích cho default method trong repository: hash qua INSTANCE, hoặc
     * SHA-256 không khoá nếu context chưa lên (chỉ xảy ra trong unit test không
     * boot Spring — kết quả khi đó vẫn deterministic để test so sánh được).
     */
    public static String hashOf(String value) {
        IdentityBlindIndex i = INSTANCE;
        return i != null ? i.hash(value) : digestUnkeyed(normalize(value));
    }

    public static List<String> hashAll(Collection<String> values) {
        if (values == null) return List.of();
        return values.stream().map(IdentityBlindIndex::hashOf).filter(Objects::nonNull).toList();
    }

    /**
     * Tham số {@code :emailHash} cho query search tên/email: chuỗi có '@' → coi
     * là email, trả hash để khớp CHÍNH XÁC; không thì "" (JPQL so {@code <> ''}).
     * Search một phần email không còn hỗ trợ được sau khi mã hoá.
     */
    public static String searchHash(String search) {
        if (search == null || search.indexOf('@') < 0) return "";
        String h = hashOf(search);
        return h == null ? "" : h;
    }

    /** Như {@link #hashOf} nhưng trả "" thay vì null — cho tham số JPQL so {@code <> ''}. */
    public static String searchHashOrEmpty(String value) {
        String h = hashOf(value);
        return h == null ? "" : h;
    }

    /**
     * trim + lowercase; null/rỗng → null.
     *
     * <p>WHY {@code Locale.ROOT} (không phải {@code toLowerCase()} trần, tức locale mặc
     * định JVM): với locale tr/az/lt, {@code toLowerCase()} biến 'I' thành 'ı' (không
     * dấu chấm) thay vì 'i' — hai email chỉ khác đúng 1 chữ 'I' sẽ ra hash KHÁC NHAU tuỳ
     * locale JVM đang chạy, và cùng một email có thể hash khác nhau giữa hai lần chạy
     * nếu locale mặc định đổi (vd đổi base image, đổi biến môi trường LANG). Locale.ROOT
     * cho kết quả CỐ ĐỊNH, không phụ thuộc máy chạy. Xác nhận trước khi đổi (21/09/2026,
     * xem docs/ROLE-FIX-LOG.md): JVM prod đang chạy locale en_US (không phải tr/az/lt) —
     * `Locale.ROOT` và locale hiện tại cho cùng kết quả với mọi ký tự thực tế xuất hiện
     * trong email/username, nên đổi KHÔNG làm lệch hash đã lưu.</p>
     */
    public static String normalize(String value) {
        if (value == null) return null;
        String v = value.trim().toLowerCase(Locale.ROOT);
        return v.isEmpty() ? null : v;
    }

    /** Base64(HMAC-SHA256(normalize(value))) — null nếu value rỗng. */
    public String hash(String value) {
        String n = normalize(value);
        if (n == null) return null;
        try {
            if (hmacKey == null) return digestUnkeyed(n);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            return Base64.getEncoder().encodeToString(mac.doFinal(n.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Could not compute the identity blind index: " + e.getMessage(), e);
        }
    }

    private static String digestUnkeyed(String normalized) {
        if (normalized == null) return null;
        try {
            return Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
