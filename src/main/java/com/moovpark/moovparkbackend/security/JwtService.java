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
    public String generatePasswordResetToken(String userId, String newPassword) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "reset_password");
        claims.put("newPassword", newPassword);
        return buildToken(claims, userId, 300000); // 5 mins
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

    /** Expose expiration milliseconds cho response */
    public long getAccessTokenExpirationMs() {
        return accessTokenExpiration;
    }
}
