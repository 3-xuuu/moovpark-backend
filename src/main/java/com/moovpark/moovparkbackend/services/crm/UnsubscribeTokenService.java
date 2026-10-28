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
import java.util.OptionalInt;

/**
 * Token trong link huỷ đăng ký: {@code <contactId base64url>.<HMAC-SHA256 base64url>}.
 *
 * <p>WHY HMAC chứ không phải id trơn: id khách tăng dần, ai cũng đoán được; không ký thì kẻ xấu huỷ đăng ký của
 * cả danh sách bằng vòng lặp. Token ký bằng khoá riêng nên không giả được, và KHÔNG hết hạn (link huỷ trong thư
 * cũ vẫn phải dùng được — luật yêu cầu luôn có cách từ chối).</p>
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

    /** Link huỷ đăng ký công khai của một khách. Dùng chung cho chân thư và header {@code List-Unsubscribe}. */
    public String url(int contactId) {
        return publicBaseUrl + "/api/public/crm/unsubscribe?t=" + sign(contactId);
    }

    public String sign(int contactId) {
        requireSecret();
        return B64.encodeToString(Integer.toString(contactId).getBytes(StandardCharsets.UTF_8))
                + "." + B64.encodeToString(mac(contactId));
    }

    /** @return id khách nếu token đúng chữ ký; rỗng nếu sai hình dạng hoặc sai chữ ký (không phân biệt hai trường hợp). */
    public OptionalInt verify(String token) {
        if (token == null || secret == null || secret.isBlank()) return OptionalInt.empty();
        int dot = token.indexOf('.');
        if (dot <= 0 || dot == token.length() - 1) return OptionalInt.empty();
        try {
            int contactId = Integer.parseInt(new String(B64D.decode(token.substring(0, dot)), StandardCharsets.UTF_8));
            byte[] given = B64D.decode(token.substring(dot + 1));
            return MessageDigest.isEqual(mac(contactId), given) ? OptionalInt.of(contactId) : OptionalInt.empty();
        } catch (IllegalArgumentException malformed) {
            return OptionalInt.empty();
        }
    }

    private byte[] mac(int contactId) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC));
            // Tiền tố "unsub:" gắn token với đúng mục đích, không dùng nhầm chữ ký cho việc khác.
            return mac.doFinal(("unsub:" + contactId).getBytes(StandardCharsets.UTF_8));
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
