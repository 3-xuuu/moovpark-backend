package com.moovpark.moovparkbackend.integration.proguidepass;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * ProGuidePassTokenFactory — mint JWT theo ĐÚNG format mà API ProGuidePass
 * chấp nhận, để MoovPark gọi sang được.
 *
 * <p><b>WHY tách hẳn khỏi {@code JwtService}:</b> token nội bộ MoovPark ký
 * HS512 bằng key MoovPark + KHÔNG có iss/aud. Token gọi ProGuidePass phải ký
 * HS256 bằng SigningKey của NÓ + bắt buộc iss/aud/jti/nbf (xem payload mẫu nó
 * cung cấp). Trộn 2 logic vào 1 service = bug chực chờ. Mỗi "đích đến" có 1
 * factory riêng là sạch nhất.</p>
 *
 * <p><b>LƯU Ý BẢO MẬT:</b> cách này nghĩa là MoovPark GIỮ SigningKey của
 * ProGuidePass để tự ký → coupling + nếu MoovPark bị lộ thì token ProGuidePass
 * cũng bị giả được. Chấp nhận cho giai đoạn 2 backend tin nhau / gọi nội bộ.
 * Sạch hơn về lâu dài: ProGuidePass cấp cho MoovPark 1 client-credentials để
 * ĐỔI lấy token (mỗi bên giữ secret của mình) — xem ghi chú ở dưới.</p>
 */
@Component
@Slf4j
public class ProGuidePassTokenFactory {

    @Value("${integration.proguidepass.signing-key}")
    private String signingKey;

    @Value("${integration.proguidepass.issuer}")
    private String issuer;

    @Value("${integration.proguidepass.audience}")
    private String audience;

    @Value("${integration.proguidepass.access-token-minutes}")
    private long accessTokenMinutes;

    /**
     * Mint access token để gọi API ProGuidePass.
     *
     * @param subject  claim "sub" — định danh user phía ProGuidePass. MoovPark
     *                 truyền "moovpark:&lt;userId&gt;" (namespace tránh đụng user
     *                 thật của ProGuidePass). PHẢI mint nhất quán cùng 1 sub cho
     *                 cùng 1 teacher — HybeLive check host theo HostUserId == sub.
     * @param name     claim "name" — display name. HybeLive đọc claim này làm
     *                 tên hiển thị trong LiveKit (fallback về sub nếu thiếu).
     * @param username claim "username" (có trong payload mẫu của ProGuidePass).
     * @param email    claim "email".
     * @return chuỗi JWT đã ký HS256; ném IllegalStateException nếu chưa cấu hình key.
     */
    public String mintToken(String subject, String name, String username, String email) {
        if (signingKey == null || signingKey.isBlank()) {
            throw new IllegalStateException(
                    "PROGUIDEPASS_JWT_SIGNING_KEY is not configured — cannot mint a token to call ProGuidePass.");
        }
        // HS256 cần key >= 256-bit (32 bytes); SigningKey của nó ~56 ký tự → đủ.
        SecretKey key = Keys.hmacShaKeyFor(signingKey.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();

        return Jwts.builder()
                .issuer(issuer)               // iss
                .audience().add(audience).and()  // aud (1 phần tử → serialize ra string, khớp .NET)
                .subject(subject)             // sub
                .id(UUID.randomUUID().toString()) // jti
                .claim("name", name)          // HybeLive dùng làm display name
                .claim("username", username)
                .claim("email", email)
                .notBefore(new Date(now))     // nbf
                .issuedAt(new Date(now))      // iat
                .expiration(new Date(now + accessTokenMinutes * 60_000L)) // exp
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** TTL (phút) của token — FE dùng để biết khi nào cần xin token mới. */
    public long getAccessTokenMinutes() {
        return accessTokenMinutes;
    }
}
