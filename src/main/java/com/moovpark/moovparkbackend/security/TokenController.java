package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.utils.AuditChangeContext;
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
    private final com.moovpark.moovparkbackend.repositories.StaffRepository staffRepository;
    private final com.moovpark.moovparkbackend.services.LoginAttemptLimiter loginAttemptLimiter;
    private final com.moovpark.moovparkbackend.services.security.ClientIpResolver ipResolver;
    private final AuthCookieService authCookieService;

    /**
     * POST /api/auth/token
     *
     * Grant type: password (username + password → access_token + refresh_token)
     * Tương đương OAuth2 password grant — secure vì HTTPS only.
     *
     * @param request  login credentials + clientType hint
     */
    @PostMapping("/token")
    public ResponseEntity<?> issueToken(@Valid @RequestBody TokenRequest request, jakarta.servlet.http.HttpServletRequest http,
                                        jakarta.servlet.http.HttpServletResponse httpResponse) {
        String clientIp = ipResolver.resolve(http);
        if (loginAttemptLimiter.isBlocked(request.username(), clientIp)) {
            AuditChangeContext.signInFailed(http, request.username(), "TOO_MANY_ATTEMPTS");
            return ResponseEntity.status(429)
                    .header("Retry-After", String.valueOf(com.moovpark.moovparkbackend.services.LoginAttemptLimiter.RETRY_AFTER_SECONDS))
                    .body(Map.of("error", "too_many_attempts",
                            "error_description", "Too many sign-in attempts. Please wait a few minutes and try again."));
        }

        // 1. Validate clientType
        if (request.clientType() != null) {
            // Pre-check business rules trước khi authenticate
            AuthService.LoginResult bizCheck = authService.loginForApp(
                    request.username(), request.password(), request.clientType());
            if (!bizCheck.success()) {
                AuditChangeContext.signInFailed(http, request.username(), bizCheck.errorCode());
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
            loginAttemptLimiter.reset(request.username());

            // 4. Build role-aware claims
            Map<String, Object> claims = claimsBuilder.buildClaims(user);

            // 5. Generate tokens
            String accessToken  = jwtService.generateAccessToken(user, claims);
            String refreshToken = jwtService.generateRefreshToken(user);

            log.info("Token issued for user: {} role: {}", user.getUsername(), claims.get("role"));
            authCookieService.issueIfRequested(http, httpResponse, accessToken, refreshToken,
                    jwtService.getAccessTokenExpirationMs(), jwtService.getRefreshTokenExpirationMs());

            return ResponseEntity.ok(buildTokenResponse(accessToken, refreshToken, claims));

        } catch (BadCredentialsException ex) {
            loginAttemptLimiter.recordFailure(request.username(), clientIp);
            AuditChangeContext.signInFailed(http, request.username(), "INVALID_CREDENTIALS");
            return ResponseEntity.status(401).body(Map.of(
                    "error", "invalid_client",
                    "error_description", "Incorrect username or password."
            ));
        } catch (DisabledException ex) {
            AuditChangeContext.signInFailed(http, request.username(), "INACTIVE_USER");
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
    public ResponseEntity<?> refreshToken(@RequestBody(required = false) RefreshRequest body,
                                          jakarta.servlet.http.HttpServletRequest http,
                                          jakarta.servlet.http.HttpServletResponse httpResponse) {
        // Body token wins (unchanged contract); the mp_rt cookie is only a fallback for browsers that cannot
        // read the token. Cookie-sourced refresh also needs the CSRF marker: the cookie rides along on
        // cross-site requests automatically, and a refresh mints fresh tokens.
        String presented = body == null ? null : body.refreshToken();
        boolean fromCookie = false;
        if (presented == null || presented.isBlank()) {
            presented = authCookieService.readRefreshCookie(http);
            fromCookie = presented != null;
        }
        if (presented == null) {
            return ResponseEntity.status(400).body(Map.of(
                    "error", "invalid_request",
                    "error_description", "refresh_token is required"));
        }
        if (fromCookie && !authCookieService.hasCsrfMarker(http)) {
            return ResponseEntity.status(403).body(Map.of(
                    "error", "invalid_request",
                    "error_description", "Missing X-Requested-With header for cookie-authenticated request."));
        }
        final RefreshRequest request = new RefreshRequest(presented);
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

            // 3b. Tài khoản bị khoá/vô hiệu sau khi refresh token được cấp thì không được đổi lấy access token mới.
            //     Cùng quy tắc với JwtAuthenticationFilter (users.is_active + staffs.is_active).
            boolean staffDisabled = staffRepository.findByUserId(user.getId())
                    .map(staff -> !staff.isActive()).orElse(false);
            if (!user.isEnabled() || staffDisabled) {
                return ResponseEntity.status(401).body(Map.of(
                        "error", "invalid_grant",
                        "error_description", "Account has been deactivated."
                ));
            }

            // 3c. Refresh token phát hành trước lúc đổi/reset mật khẩu hoặc đăng xuất đã bị thu hồi.
            if (jwtService.isRevoked(request.refreshToken(), user)) {
                return ResponseEntity.status(401).body(Map.of(
                        "error", "invalid_grant",
                        "error_description", "Refresh token has been revoked. Please login again."
                ));
            }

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
            // Re-issue when the refresh came from the cookie (browser session) or the client opted in by header.
            if (fromCookie) {
                authCookieService.issue(httpResponse, newAccessToken, newRefreshToken,
                        jwtService.getAccessTokenExpirationMs(), jwtService.getRefreshTokenExpirationMs());
            } else {
                authCookieService.issueIfRequested(http, httpResponse, newAccessToken, newRefreshToken,
                        jwtService.getAccessTokenExpirationMs(), jwtService.getRefreshTokenExpirationMs());
            }
            Map<String, Object> out = buildTokenResponse(newAccessToken, newRefreshToken, claims);
            if (fromCookie) {
                // WHY bỏ token khỏi body: cookie đã là HttpOnly; nếu body vẫn trả JWT thì XSS gọi refresh là đọc
                // được cả hai token, vô hiệu hoá HttpOnly. Trả claim (không phải token) để web cập nhật menu/guard.
                out = new java.util.LinkedHashMap<>(out);
                out.remove("access_token");
                out.remove("refresh_token");
                out.put("claims", jwtService.claimsOf(newAccessToken));
            }
            return ResponseEntity.ok(out);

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
    public ResponseEntity<?> revokeToken(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                         jakarta.servlet.http.HttpServletRequest http,
                                         jakarta.servlet.http.HttpServletResponse httpResponse) {
        // Browser logout without JS access to the tokens: take the token from the cookies. The refresh cookie
        // (Path=/api/auth/token/) always reaches this endpoint; the access cookie (Path=/) does too.
        String token = null;
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        } else {
            // Prefer mp_rt: mp_at may be expired/stale. Cookie-sourced revoke needs the CSRF marker so a
            // cross-site page cannot sign the user out.
            token = authCookieService.readRefreshCookie(http);
            if (token == null) token = authCookieService.readAccessCookie(http);
            if (token != null && !authCookieService.hasCsrfMarker(http)) {
                return ResponseEntity.status(403).body(Map.of(
                        "error", "invalid_request",
                        "error_description", "Missing X-Requested-With header for cookie-authenticated request."));
            }
        }
        // Đăng xuất thật: đặt mốc users.tokens_valid_after → mọi access/refresh token đã phát hành của tài khoản này
        // (mọi thiết bị) bị từ chối từ giờ. Luôn trả 200 như cũ, kể cả token sai/hết hạn: endpoint không được
        // thành oracle cho biết token hay tài khoản có hợp lệ hay không.
        if (token != null) {
            try {
                String username = jwtService.extractUsername(token);
                userRepository.findByUsername(username).ifPresent(user -> {
                    user.revokeIssuedTokens();
                    userRepository.save(user);
                });
            } catch (Exception ex) {
                log.debug("Revoke ignored (token not usable): {}", ex.getMessage());
            }
        }
        authCookieService.clearIfPresent(http, httpResponse);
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

            Map<String, Object> info = new java.util.LinkedHashMap<>(Map.<String, Object>of(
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
            // Claim đầy đủ cho web cookie-mode (không thể giải mã JWT HttpOnly): xem claimsOf.
            info.put("claims", jwtService.claimsOf(token));
            return ResponseEntity.ok(info);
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
            @jakarta.validation.constraints.Pattern(regexp = "(?i)^(Teacher|Parent|Staff)$",
                    message = "clientType must be Teacher, Parent, or Staff")
            String clientType   // optional — "Teacher"|"Parent"|"Staff" for business pre-check
    ) {}

    public record RefreshRequest(
            @NotBlank(message = "refresh_token is required") String refreshToken
    ) {}
}
