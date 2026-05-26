package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

/**
 * TokenController — OAuth2-style token endpoint.
 *
 * Chuẩn hóa theo OAuth2 RFC 6749:
 *   POST /api/auth/token         — issue access + refresh token (password grant)
 *   POST /api/auth/token/refresh — rotate refresh token → new access token
 *   POST /api/auth/token/revoke  — invalidate (client-side logout hint)
 *
 * WHY "password grant" flow thay vì authorization_code:
 *   - Mobile app (Teacher/Parent) cần đăng nhập trực tiếp bằng username/password
 *   - Web admin cũng dùng username/password
 *   - Không có 3rd-party OAuth provider trong system design hiện tại
 *   - Có thể thêm Google OAuth2 sau bằng `spring-boot-starter-oauth2-client`
 *
 * RESPONSE FORMAT (tương đương OAuth2 token response):
 *   {
 *     "access_token":  "eyJ...",
 *     "refresh_token": "eyJ...",
 *     "token_type":    "Bearer",
 *     "expires_in":    86400,
 *     "scope":         "read write",
 *     "role":          "Teacher",
 *     "profile_id":    123
 *   }
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class TokenController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final TokenClaimsBuilder claimsBuilder;
    private final AuthService authService;

    /**
     * POST /api/auth/token
     *
     * Grant type: password (username + password → access_token + refresh_token)
     * Tương đương OAuth2 password grant — secure vì HTTPS only.
     *
     * @param request  login credentials + clientType hint
     */
    @PostMapping("/token")
    public ResponseEntity<?> issueToken(@Valid @RequestBody TokenRequest request) {

        // 1. Validate clientType
        if (request.clientType() != null) {
            // Pre-check business rules trước khi authenticate
            AuthService.LoginResult bizCheck = authService.loginForApp(
                    request.username(), request.password(), request.clientType());
            if (!bizCheck.success()) {
                return ResponseEntity.status(401).body(Map.of(
                        "error", "access_denied",
                        "error_description", bizCheck.message()
                ));
            }
        }

        // 2. Spring Security authenticate — throws if wrong credentials
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password())
            );

            // 3. Load User entity để build claims
            User user = (User) auth.getPrincipal();

            // 4. Build role-aware claims
            Map<String, Object> claims = claimsBuilder.buildClaims(user);

            // 5. Generate tokens
            String accessToken  = jwtService.generateAccessToken(user, claims);
            String refreshToken = jwtService.generateRefreshToken(user);

            log.info("Token issued for user: {} role: {}", user.getUsername(), claims.get("role"));

            return ResponseEntity.ok(buildTokenResponse(accessToken, refreshToken, claims));

        } catch (BadCredentialsException ex) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "invalid_client",
                    "error_description", "Incorrect username or password."
            ));
        } catch (DisabledException ex) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "access_denied",
                    "error_description", "Account is disabled."
            ));
        }
    }

    /**
     * POST /api/auth/token/refresh
     *
     * Nhận refresh_token → trả về access_token mới.
     * WHY: Access token ngắn hạn (~24h), refresh token dài hạn (7 ngày).
     *      Client gọi endpoint này khi access token hết hạn.
     */
    @PostMapping("/token/refresh")
    public ResponseEntity<?> refreshToken(@Valid @RequestBody RefreshRequest request) {
        try {
            // 1. Validate đây là refresh token
            if (!jwtService.isRefreshToken(request.refreshToken())) {
                return ResponseEntity.status(400).body(Map.of(
                        "error", "invalid_grant",
                        "error_description", "Not a valid refresh token."
                ));
            }

            // 2. Extract username từ refresh token
            String username = jwtService.extractUsername(request.refreshToken());

            // 3. Load user
            User user = userRepository.findByUsername(username)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // 4. Validate refresh token còn hiệu lực
            if (!jwtService.isTokenValid(request.refreshToken(), user)) {
                return ResponseEntity.status(401).body(Map.of(
                        "error", "invalid_grant",
                        "error_description", "Refresh token has expired. Please login again."
                ));
            }

            // 5. Build new claims + new tokens (Refresh Token Rotation)
            Map<String, Object> claims = claimsBuilder.buildClaims(user);
            String newAccessToken  = jwtService.generateAccessToken(user, claims);
            String newRefreshToken = jwtService.generateRefreshToken(user); // Rotate!

            log.info("Tokens refreshed for user: {}", username);
            return ResponseEntity.ok(buildTokenResponse(newAccessToken, newRefreshToken, claims));

        } catch (io.jsonwebtoken.ExpiredJwtException ex) {
            return ResponseEntity.status(401).body(Map.of(
                    "error", "invalid_grant",
                    "error_description", "Refresh token has expired. Please login again."
            ));
        } catch (Exception ex) {
            log.error("Refresh token error: {}", ex.getMessage());
            return ResponseEntity.status(401).body(Map.of(
                    "error", "invalid_grant",
                    "error_description", "Invalid refresh token."
            ));
        }
    }

    /**
     * POST /api/auth/token/revoke
     *
     * Client-side logout — Spring Security stateless không có server-side blacklist.
     * Đây là "best effort" revoke: trả 200 để client biết xóa token.
     *
     * WHY không có server blacklist:
     *   Sẽ thêm Redis-based token blacklist nếu cần true revocation.
     *   Hiện tại access token ngắn hạn nên risk là thấp.
     */
    @PostMapping("/token/revoke")
    public ResponseEntity<?> revokeToken(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        // Stateless logout — client phải tự xóa token
        // TODO: implement Redis-based blacklist for true revocation
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Token revoked. Please delete the token on client side."
        ));
    }

    /**
     * GET /api/auth/token/info
     * Introspect access token (OAuth2 token introspection — RFC 7662)
     * Trả về thông tin token đang dùng
     */
    @GetMapping("/token/info")
    public ResponseEntity<?> tokenInfo(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(400).body(Map.of("error", "missing_token"));
        }
        String token = authHeader.substring(7);
        try {
            String username  = jwtService.extractUsername(token);
            String role      = jwtService.extractRole(token);
            String staffRole = jwtService.extractStaffRole(token);
            Object profileId = jwtService.extractProfileId(token);
            Object partnerId = jwtService.extractPartnerId(token);
            String planName  = jwtService.extractPlanName(token);
            java.util.Date expiry = jwtService.extractExpiration(token);

            return ResponseEntity.ok(Map.of(
                    "active",     true,
                    "username",   username,
                    "role",       role != null ? role : "User",
                    "staffRole",  staffRole != null ? staffRole : "",
                    "profileId",  profileId != null ? profileId : 0,
                    "partnerId",  partnerId != null ? partnerId : 0,
                    "planName",   planName != null ? planName : "",
                    "exp",        expiry.toInstant().getEpochSecond(),
                    "token_type", "Bearer"
            ));
        } catch (io.jsonwebtoken.ExpiredJwtException ex) {
            return ResponseEntity.ok(Map.of("active", false, "error", "token_expired"));
        } catch (Exception ex) {
            return ResponseEntity.status(400).body(Map.of("active", false, "error", "invalid_token"));
        }
    }

    // ──────────────────── Helper ────────────────────

    private Map<String, Object> buildTokenResponse(String accessToken, String refreshToken,
                                                    Map<String, Object> claims) {
        return Map.of(
                "access_token",  accessToken,
                "refresh_token", refreshToken,
                "token_type",    "Bearer",
                "expires_in",    jwtService.getAccessTokenExpirationMs() / 1000,  // seconds
                "issued_at",     Instant.now().getEpochSecond(),
                "role",          claims.getOrDefault("role", "User"),
                "profile_id",    claims.getOrDefault("profileId", 0),
                "partner_id",    claims.getOrDefault("partnerId", 0)
        );
    }

    // ──────────────────── Request Records ────────────────────

    public record TokenRequest(
            @NotBlank(message = "username is required") String username,
            @NotBlank(message = "password is required") String password,
            String clientType   // optional — "Teacher"|"Parent"|"Staff" for business pre-check
    ) {}

    public record RefreshRequest(
            @NotBlank(message = "refresh_token is required") String refreshToken
    ) {}
}
