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
 * Token trong link báo giá gửi khách: {@code <quoteId>.<HMAC>}, mỗi phần base64url, HMAC-SHA256.
 *
 * <p>Theo đúng mẫu {@link UnsubscribeTokenService}: id báo giá tăng dần nên không được dùng id trơn; HMAC khoá riêng
 * (tiền tố {@code quote:}) để chữ ký của link huỷ đăng ký không dùng lại được cho báo giá, và ngược lại. Mã báo giá
 * nằm trong phần được ký nên không đổi được sang báo giá khác.</p>
 *
 * <p>Khác link huỷ đăng ký, link báo giá KHÔNG cần sống mãi: nó chỉ mở được khi báo giá còn hạn. Việc kiểm hạn nằm ở
 * {@link CrmQuoteService} (theo {@code valid_until}), token chỉ chứng minh "đúng báo giá này".</p>
 *
 * <p>WHY không có khoá mặc định: khoá mặc định trong mã nguồn là ai đọc mã cũng ký được link. Thiếu khoá thì từ chối
 * tạo link, kéo theo từ chối bước gửi — thà không gửi được còn hơn gửi link ai cũng sửa được. Khoá lấy
 * {@code app.crm.quotes.link-secret}; chưa cấu hình riêng thì dùng chung khoá huỷ đăng ký để bản cũ khỏi gãy.</p>
 */
@Service
public class CrmQuoteTokenService {

    private static final String HMAC = "HmacSHA256";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private final String secret;
    private final String publicBaseUrl;

    public CrmQuoteTokenService(
            @Value("${app.crm.quotes.link-secret:}") String quoteSecret,
            @Value("${app.crm.mail.unsubscribe-secret:}") String fallbackSecret,
            @Value("${app.crm.quotes.public-base-url:${app.crm.mail.public-base-url:http://localhost:8080}}") String publicBaseUrl) {
        // Khoá riêng cho báo giá; chưa cấu hình thì dùng khoá huỷ đăng ký. Không dùng placeholder lồng nhau vì
        // application.yml đã khai khoá rỗng nên nhánh fallback lồng không bao giờ chạy khi mail dùng application-test.yml.
        this.secret = quoteSecret == null || quoteSecret.isBlank() ? fallbackSecret : quoteSecret;
        this.publicBaseUrl = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
    }

    /** Link công khai để khách xem báo giá và chấp nhận/từ chối. */
    public String url(int quoteId) {
        return url(token(quoteId));
    }

    /** Dùng khi đã có token (send không phải ký hai lần). */
    public String url(String token) {
        return publicBaseUrl + "/api/crm/quotes/public/" + token;
    }

    public String token(int quoteId) {
        requireSecret();
        return B64.encodeToString(Integer.toString(quoteId).getBytes(StandardCharsets.UTF_8))
                + "." + B64.encodeToString(mac("quote:" + quoteId));
    }

    /** @return id báo giá nếu token đúng chữ ký; rỗng nếu sai hình dạng, sai chữ ký hoặc thiếu khoá (không phân biệt). */
    public OptionalInt verify(String token) {
        if (token == null || secret == null || secret.isBlank()) return OptionalInt.empty();
        String[] parts = token.split("\\.", -1);
        if (parts.length != 2) return OptionalInt.empty();
        try {
            int quoteId = Integer.parseInt(new String(B64D.decode(parts[0]), StandardCharsets.UTF_8));
            boolean ok = MessageDigest.isEqual(mac("quote:" + quoteId), B64D.decode(parts[1]));
            return ok ? OptionalInt.of(quoteId) : OptionalInt.empty();
        } catch (IllegalArgumentException malformed) {
            return OptionalInt.empty();
        }
    }

    private byte[] mac(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC không khả dụng", e);
        }
    }

    private void requireSecret() {
        if (secret == null || secret.isBlank()) {
            throw new BusinessException("CRM_QUOTE_LINK_NOT_CONFIGURED",
                    "Chưa cấu hình khoá link báo giá (APP_CRM_QUOTES_LINK_SECRET), không thể tạo link cho khách");
        }
    }
}
