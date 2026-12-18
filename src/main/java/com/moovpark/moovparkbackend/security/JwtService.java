package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * JwtService — toàn bộ logic tạo/đọc/validate JWT token.
 *
 * DESIGN:
 *   - Access Token  : ngắn hạn (15 phút đến 24h) — dùng cho API calls
 *   - Refresh Token : dài hạn (7-30 ngày) — dùng để gia hạn access token
 *
 * WHY dùng JJWT 0.12.x thay vì Spring Security OAuth2 RS256:
 *   - Hệ thống tự cấp token (không có Authorization Server riêng)
 *   - HMAC-SHA512 đủ mạnh cho self-signed scenario
 *   - Dễ migrate lên RS256 sau nếu cần federated auth
 *
 * WHY nhúng custom claims trong token:
 *   Mỗi user có role khác nhau (Teacher, Parent, Staff, Partner, Center).
 *   Custom claims cho phép filter chain đọc role mà không cần query DB mỗi request.
 */
@Service
@Slf4j
public class JwtService {

    @Value("${application.security.jwt.secret-key}")
    private String secretKey;

    @Value("${application.security.jwt.expiration:86400000}")   // 24h default
    private long accessTokenExpiration;

    @Value("${application.security.jwt.refresh-token.expiration:604800000}") // 7d default
    private long refreshTokenExpiration;

    // ──────────────────── Token Generation ────────────────────

    /**
     * Tạo Access Token với custom claims (role, userId, profileId).
     *
     * Claims nhúng vào token để client và filter đọc được mà không cần DB round-trip.
     */
    public String generateAccessToken(User user, Map<String, Object> extraClaims) {
        Map<String, Object> claims = new HashMap<>(extraClaims);
        claims.put("type", "access");
        return buildToken(claims, user.getUsername(), accessTokenExpiration);
    }

    /** Overload không cần extraClaims */
    public String generateAccessToken(User user) {
        return generateAccessToken(user, new HashMap<>());
    }

    /** Tạo token bằng subject (cho các entity không phải User, như Investor) */
    public String generateTokenForSubject(String subject, Map<String, Object> extraClaims) {
        Map<String, Object> claims = new HashMap<>(extraClaims);
        claims.put("type", "access");
        return buildToken(claims, subject, accessTokenExpiration);
    }

    /**
     * Tạo Refresh Token — chỉ chứa subject và type, KHÔNG chứa role.
     * Khi client gửi refresh token → server verify → tạo access token mới.
     */
    public String generateRefreshToken(User user) {
        return buildToken(Map.of("type", "refresh"), user.getUsername(), refreshTokenExpiration);
    }

    /**
     * Tạo Password Reset Token (5 phút) chứa newPassword trong claims.
     */
    public String generatePasswordResetToken(String userId, String newPassword, String passwordFingerprint) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "reset_password");
        claims.put("newPassword", newPassword);
        claims.put("pwv", passwordFingerprint); // vân tay mật khẩu lúc cấp → token dùng một lần
        return buildToken(claims, userId, 300000); // 5 mins
    }

    /**
     * Token link đặt lại mật khẩu cho app Parent/Teacher (30 phút). KHÔNG chứa mật khẩu: người dùng tự chọn mật khẩu mới
     * ở trang đặt lại. {@code pwv} là vân tay mật khẩu lúc cấp nên token chỉ dùng được một lần.
     */
    public String generatePasswordResetLinkToken(String userId, String passwordFingerprint) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "reset_password_link");
        claims.put("pwv", passwordFingerprint);
        return buildToken(claims, userId, 1_800_000);
    }

    /**
     * Token link kích hoạt tài khoản mới (72 giờ). Cùng {@code type} và cơ chế dùng-một-lần với
     * {@link #generatePasswordResetLinkToken}, nên {@code resetPasswordWithToken} xử lý được cả hai; chỉ khác hạn,
     * vì người được mời có thể mở thư sau nhiều giờ (UAT 2.1.3).
     */
    public String generateAccountSetupToken(String userId, String passwordFingerprint) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "reset_password_link");
        claims.put("pwv", passwordFingerprint);
        return buildToken(claims, userId, 259_200_000L);
    }

    /** A download grant is scoped to one franchise product and catalogue language. */
    public String generateFranchiseCatalogToken(String registrationId, String productLine, String language) {
        return buildToken(Map.of("type", "franchise_catalog", "productLine", productLine, "language", language),
                registrationId, 3_600_000L);
    }

    // ──────────────────── Token Validation ────────────────────

    /**
     * Validate token: subject khớp UserDetails + không expired + không bị tamper.
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        try {
            final String username = extractUsername(token);
            boolean talent = userDetails.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_TALENT"));
            if (talent && !String.valueOf(extractProfileId(token)).equals(userDetails.getPassword())) return false;
            return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
        } catch (ExpiredJwtException ex) {
            log.debug("Token expired: {}", ex.getMessage());
            return false;
        } catch (SignatureException | MalformedJwtException ex) {
            log.warn("Invalid JWT signature/format: {}", ex.getMessage());
            return false;
        }
    }

    /**
     * Token đã bị thu hồi? {@code iat} trong JWT chỉ có độ chính xác giây nên so sánh theo giây, nghiêm ngặt "<":
     * token phát hành cùng giây với lúc thu hồi (ví dụ đăng nhập lại ngay sau khi đổi mật khẩu) vẫn dùng được.
     */
    public boolean isRevoked(String token, User user) {
        java.time.Instant validAfter = user.getTokensValidAfter();
        if (validAfter == null) return false;
        java.util.Date issuedAt = extractClaim(token, Claims::getIssuedAt);
        return issuedAt == null || issuedAt.toInstant().getEpochSecond() < validAfter.getEpochSecond();
    }

    public boolean isAccessToken(String token) {
        try {
            return "access".equals(extractClaim(token, c -> c.get("type", String.class)));
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isRefreshToken(String token) {
        try {
            return "refresh".equals(extractClaim(token, c -> c.get("type", String.class)));
        } catch (Exception e) {
            return false;
        }
    }

    // ──────────────────── Claims Extraction ────────────────────

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String extractRole(String token) {
        return extractClaim(token, c -> c.get("role", String.class));
    }

    public Object extractProfileId(String token) {
        return extractClaim(token, c -> c.get("profileId", Object.class));
    }

    public Object extractPartnerId(String token) {
        return extractClaim(token, c -> c.get("partnerId", Object.class));
    }

    public String extractStaffRole(String token) {
        return extractClaim(token, c -> c.get("staffRole", String.class));
    }

    public String extractPlanName(String token) {
        return extractClaim(token, c -> c.get("planName", String.class));
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    // ──────────────────── Private Helpers ────────────────────

    private String buildToken(Map<String, Object> claims, String subject, long expiration) {
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSignInKey(), Jwts.SIG.HS512)  // HS512 thay vì default HS256
                .compact();
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    /**
     * Claim của token dạng Map (KHÔNG phải token) — cho trình duyệt dùng cookie HttpOnly: JS không đọc được token
     * nên backend trả claim trực tiếp (token/info, refresh) thay vì để JS giải mã JWT từ body (TC-I-01).
     */
    public java.util.Map<String, Object> claimsOf(String token) {
        return new java.util.LinkedHashMap<>(extractAllClaims(token));
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignInKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** HMAC-SHA512 key — bytes từ UTF-8 encoded secret */
    private SecretKey getSignInKey() {
        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public long getRefreshTokenExpirationMs() {
        return refreshTokenExpiration;
    }

    /** Expose expiration milliseconds cho response */
    public long getAccessTokenExpirationMs() {
        return accessTokenExpiration;
    }
}
