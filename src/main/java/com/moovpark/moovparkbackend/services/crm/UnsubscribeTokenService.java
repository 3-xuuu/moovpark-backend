package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Token trong link huỷ đăng ký.
 * <ul>
 *   <li>v1: {@code <contactId>.<HMAC>}: link trong các thư đã gửi trước đây, PHẢI hợp lệ mãi mãi;</li>
 *   <li>v2: {@code <contactId>.<campaignId>.<HMAC>}: thêm mã chiến dịch để biết lượt huỷ này thuộc chiến dịch nào
 *       (mỗi thành phần là base64url, HMAC-SHA256);</li>
 *   <li>v3: {@code 3.<contactId>.<enrollmentId>.<HMAC>}: link trong thư tự động của chuỗi, để lượt huỷ dừng đúng chuỗi và
 *       ghi số liệu vào đúng bước. Tiền tố {@code 3} giữ phân biệt với token v2 ba phần.</li>
 * </ul>
 *
 * <p>WHY HMAC chứ không phải id trơn: id khách tăng dần, ai cũng đoán được; không ký thì kẻ xấu huỷ đăng ký của
 * cả danh sách bằng vòng lặp. Token ký bằng khoá riêng nên không giả được, và KHÔNG hết hạn (link huỷ trong thư
 * cũ vẫn phải dùng được — luật yêu cầu luôn có cách từ chối). Mã chiến dịch nằm trong phần được ký, nên không đổi
 * được để đổ lượt huỷ sang chiến dịch khác.</p>
 *
 * <p>WHY không có giá trị mặc định cho khoá: khoá mặc định nằm trong mã nguồn nghĩa là ai đọc mã cũng ký được token.
 * Thiếu khoá thì từ chối tạo link, kéo theo từ chối tạo chiến dịch.</p>
 */
@Service
public class UnsubscribeTokenService {

    private static final String HMAC = "HmacSHA256";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private final String secret;
    private final String publicBaseUrl;

    public UnsubscribeTokenService(@Value("${app.crm.mail.unsubscribe-secret:}") String secret,
                                   @Value("${app.crm.mail.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.secret = secret;
        // Bỏ dấu "/" cuối để ghép đường dẫn không bị "//".
        this.publicBaseUrl = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
    }

    /** Token đã giải mã và kiểm chữ ký. {@code campaignId} null với v1/v3; {@code sequenceEnrollmentId} chỉ có ở v3. */
    public record Parsed(int contactId, Integer campaignId, Long sequenceEnrollmentId) {}

    /** Link huỷ đăng ký công khai (v1, không gắn chiến dịch). */
    public String url(int contactId) {
        return publicBaseUrl + "/api/public/crm/unsubscribe?t=" + sign(contactId);
    }

    /** Link huỷ đăng ký công khai của một khách trong một chiến dịch. Dùng cho chân thư và header {@code List-Unsubscribe}. */
    public String url(int contactId, int campaignId) {
        return publicBaseUrl + "/api/public/crm/unsubscribe?t=" + sign(contactId, campaignId);
    }

    /** Link huỷ đăng ký trong thư tự động của một lượt chuỗi (token v3). */
    public String urlSequence(int contactId, long enrollmentId) {
        return publicBaseUrl + "/api/public/crm/unsubscribe?t=" + signSequence(contactId, enrollmentId);
    }

    public String sign(int contactId) {
        requireSecret();
        return B64.encodeToString(Integer.toString(contactId).getBytes(StandardCharsets.UTF_8))
                + "." + B64.encodeToString(mac("unsub:" + contactId));
    }

    public String sign(int contactId, int campaignId) {
        requireSecret();
        return B64.encodeToString(Integer.toString(contactId).getBytes(StandardCharsets.UTF_8))
                + "." + B64.encodeToString(Integer.toString(campaignId).getBytes(StandardCharsets.UTF_8))
                + "." + B64.encodeToString(mac("unsub:" + contactId + ":" + campaignId));
    }

    public String signSequence(int contactId, long enrollmentId) {
        requireSecret();
        return "3."
                + B64.encodeToString(Integer.toString(contactId).getBytes(StandardCharsets.UTF_8))
                + "." + B64.encodeToString(Long.toString(enrollmentId).getBytes(StandardCharsets.UTF_8))
                + "." + B64.encodeToString(mac("unsub-seq:" + contactId + ":" + enrollmentId));
    }

    /** @return id khách nếu token đúng chữ ký (v1 hoặc v2); rỗng nếu sai hình dạng hoặc sai chữ ký (không phân biệt hai trường hợp). */
    public OptionalInt verify(String token) {
        return parse(token).map(p -> OptionalInt.of(p.contactId())).orElse(OptionalInt.empty());
    }

    public Optional<Parsed> parse(String token) {
        if (token == null || secret == null || secret.isBlank()) return Optional.empty();
        String[] parts = token.split("\\.", -1);
        try {
            if (parts.length == 2) {
                int contactId = decodeInt(parts[0]);
                return matches("unsub:" + contactId, parts[1])
                        ? Optional.of(new Parsed(contactId, null, null)) : Optional.empty();
            }
            if (parts.length == 3) {
                int contactId = decodeInt(parts[0]);
                int campaignId = decodeInt(parts[1]);
                return matches("unsub:" + contactId + ":" + campaignId, parts[2])
                        ? Optional.of(new Parsed(contactId, campaignId, null)) : Optional.empty();
            }
            if (parts.length == 4 && "3".equals(parts[0])) {
                int contactId = decodeInt(parts[1]);
                long enrollmentId = Long.parseLong(new String(B64D.decode(parts[2]), StandardCharsets.UTF_8));
                return matches("unsub-seq:" + contactId + ":" + enrollmentId, parts[3])
                        ? Optional.of(new Parsed(contactId, null, enrollmentId)) : Optional.empty();
            }
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static int decodeInt(String b64) {
        return Integer.parseInt(new String(B64D.decode(b64), StandardCharsets.UTF_8));
    }

    private boolean matches(String payload, String givenMac) {
        return MessageDigest.isEqual(mac(payload), B64D.decode(givenMac));
    }

    private byte[] mac(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC));
            // Tiền tố "unsub:" gắn token với đúng mục đích, không dùng nhầm chữ ký cho việc khác.
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC không khả dụng", e);
        }
    }

    private void requireSecret() {
        if (secret == null || secret.isBlank()) {
            throw new BusinessException("CRM_UNSUBSCRIBE_NOT_CONFIGURED",
                    "Chưa cấu hình khoá huỷ đăng ký (CRM_UNSUBSCRIBE_SECRET), không thể gửi chiến dịch");
        }
    }
}
