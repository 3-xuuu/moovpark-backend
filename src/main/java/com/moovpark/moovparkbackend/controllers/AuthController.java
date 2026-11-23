package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AuthRequests.*;
import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AuthService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.MoovPassService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AuthController — Authentication endpoints shared across platforms.
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "Login, logout, password management — [APP] mobile, [WEB] web portal, [BOTH] shared")
public class AuthController {

    private final AuthService authService;
    private final MoovPassService moovPassService;
    private final PasswordEncoder passwordEncoder;
    private final CallerContextService callerContextService;
    private final com.moovpark.moovparkbackend.services.LoginAttemptLimiter loginAttemptLimiter;
    private final com.moovpark.moovparkbackend.services.security.ClientIpResolver ipResolver;
    private final com.moovpark.moovparkbackend.security.AuthCookieService authCookieService;
    private final com.moovpark.moovparkbackend.security.JwtService jwtService;

    // ──────────────────── App Login (Teacher / Parent) ────────────────────

    /**
     * POST /api/auth/app/login
     * Tương đương KidsmoovController.Login() — clientType = "Teacher" | "Parent"
     */
    /**
     * [APP] Login for Teacher/Parent mobile app (clientType = "Teacher" | "Parent").
     * Tương đương KidsmoovController.Login() phía .NET cũ.
     */
    @Operation(summary = "[APP] Login for Teacher/Parent mobile app")
    @PostMapping("/app/login")
    public ResponseEntity<?> appLogin(@Valid @RequestBody AppLoginRequest request, jakarta.servlet.http.HttpServletRequest http, jakarta.servlet.http.HttpServletResponse httpResponse) {
        String clientIp = ipResolver.resolve(http);
        if (loginAttemptLimiter.isBlocked(request.username(), clientIp)) return tooManyLoginAttempts();
        AuthService.LoginResult result = authService.loginForApp(
                request.username(), request.password(), request.clientType());

        if (!result.success()) {
            if ("INVALID_CREDENTIALS".equals(result.errorCode())) {
                loginAttemptLimiter.recordFailure(request.username(), clientIp);
            }
            return ResponseEntity.ok(Map.of(
                    "success", false,
                    "message", result.message(),
                    "errorCode", result.errorCode() != null ? result.errorCode() : "AUTH_FAILED"
            ));
        }

        loginAttemptLimiter.reset(request.username());
        authCookieService.issueIfRequested(http, httpResponse, result.token(), result.refreshToken(),
                jwtService.getAccessTokenExpirationMs(), jwtService.getRefreshTokenExpirationMs());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "role", result.role(),
                "data", result.profile(),
                "token", result.token(),
                "refreshToken", result.refreshToken()
        ));
    }

    // ──────────────────── Web Login (Staff / MoovPass) ────────────────────

    /**
     * POST /api/auth/web/login
     * Tương đương AuthController.Login() — Staff + Partner/Center
     */
    /**
     * [WEB] Login for Staff / Partner / Center admin web portal.
     * Tương đương AuthController.Login() phía .NET cũ.
     */
    @Operation(summary = "[WEB] Login for Staff/MoovPass web portal")
    @PostMapping("/web/login")
    public ResponseEntity<?> webLogin(@Valid @RequestBody WebLoginRequest request, jakarta.servlet.http.HttpServletRequest http, jakarta.servlet.http.HttpServletResponse httpResponse) {
        String clientIp = ipResolver.resolve(http);
        if (loginAttemptLimiter.isBlocked(request.username(), clientIp)) return tooManyLoginAttempts();
        AuthService.LoginResult result = authService.loginForWeb(
                request.username(), request.password());

        if (!result.success()) {
            if ("INVALID_CREDENTIALS".equals(result.errorCode())) {
                loginAttemptLimiter.recordFailure(request.username(), clientIp);
            }
            return ResponseEntity.ok(Map.of(
                    "success", false,
                    "message", result.message(),
                    "errorCode", result.errorCode() != null ? result.errorCode() : "AUTH_FAILED"
            ));
        }

        loginAttemptLimiter.reset(request.username());
        authCookieService.issueIfRequested(http, httpResponse, result.token(), result.refreshToken(),
                jwtService.getAccessTokenExpirationMs(), jwtService.getRefreshTokenExpirationMs());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "role", result.role(),
                "data", result.profile(),
                "token", result.token(),
                "refreshToken", result.refreshToken()
        ));
    }

    // ──────────────────── Academy Login (mọi vai trò) ────────────────────

    /**
     * POST /api/auth/academy/login
     *
     * [WEB] Login cho academy.moovpark.com — endpoint DUY NHẤT chấp nhận mọi
     * vai trò (SYSTEM_ADMIN, Staff kể cả Gate Scanner, Partner/Center/Complex,
     * Teacher, Parent). Tách khỏi /web/login vì cửa đó cố tình chặn Gate Scanner
     * + không có nhánh Teacher/Parent (hai role vốn chỉ đăng nhập app mobile).
     */
    @Operation(summary = "[WEB] Login for academy.moovpark.com — accepts every role")
    @PostMapping("/academy/login")
    public ResponseEntity<?> academyLogin(@Valid @RequestBody WebLoginRequest request, jakarta.servlet.http.HttpServletRequest http, jakarta.servlet.http.HttpServletResponse httpResponse) {
        String clientIp = ipResolver.resolve(http);
        if (loginAttemptLimiter.isBlocked(request.username(), clientIp)) return tooManyLoginAttempts();
        AuthService.LoginResult result = authService.loginForAcademy(
                request.username(), request.password());

        if (!result.success()) {
            if ("INVALID_CREDENTIALS".equals(result.errorCode())) {
                loginAttemptLimiter.recordFailure(request.username(), clientIp);
            }
            return ResponseEntity.ok(Map.of(
                    "success", false,
                    "message", result.message(),
                    "errorCode", result.errorCode() != null ? result.errorCode() : "AUTH_FAILED"
            ));
        }

        loginAttemptLimiter.reset(request.username());
        authCookieService.issueIfRequested(http, httpResponse, result.token(), result.refreshToken(),
                jwtService.getAccessTokenExpirationMs(), jwtService.getRefreshTokenExpirationMs());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "role", result.role(),
                "data", result.profile(),
                "token", result.token(),
                "refreshToken", result.refreshToken()
        ));
    }

    // ──────────────────── Password Management ────────────────────

    /**
     * POST /api/auth/reset-password
     * Tương đương KidsmoovController.ResetPassword() — Teacher + Parent reset flow
     */
    /**
     * [APP] Mobile reset password — gửi mật khẩu mới qua email (Teacher/Parent).
     */
    @Operation(summary = "[APP] Reset password for Teacher or Parent (mobile)")
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        try {
            if ("Teacher".equalsIgnoreCase(request.role())) {
                authService.requestTeacherPasswordReset(request.email());
            } else {
                authService.requestParentPasswordReset(request.email());
            }
        } catch (Exception ex) {
            // Cùng một câu trả lời dù lỗi hay không có tài khoản: không lộ email nào đã đăng ký.
            log.error("Password reset failed: {}", ex.getMessage());
        }
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "If this email is registered, a password reset link has been sent."
        ));
    }

    /**
     * POST /api/auth/reset-password/confirm — bước 2: token từ link email + mật khẩu mới do người dùng chọn.
     */
    @Operation(summary = "[APP] Set a new password with the one-time token from the reset email")
    @PostMapping("/reset-password/confirm")
    public ResponseEntity<?> confirmAppResetPassword(@Valid @RequestBody ConfirmResetPasswordRequest request) {
        if (authService.resetPasswordWithToken(request.token(), request.newPassword())) {
            return ResponseEntity.ok(Map.of("success", true, "message", "Your password has been reset. You can now log in."));
        }
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid or expired reset token."));
    }

    /**
     * POST /api/auth/web/reset-password
     * Tương đương AuthController.ResetPassword() — Staff + MoovPass gửi link reset
     */
    /**
     * [WEB] Web reset password — gửi link reset qua email (Staff/Partner).
     */
    @Operation(summary = "[WEB] Send password reset link for Staff/MoovPass")
    @PostMapping("/web/reset-password")
    public ResponseEntity<?> webResetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        try {
            authService.resetPasswordWithLink(request.email(), "https://admin.moovpark.com");
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "If this email is registered, a reset link has been sent."
            ));
        } catch (Exception ex) {
            log.error("Web password reset failed: {}", ex.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Server error. Please try again later."
            ));
        }
    }

    /**
     * PUT /api/auth/change-password
     * Tương đương KidsmoovController.ChangePassword()
     */
    /**
     * [BOTH] Change password for authenticated user.
     * App (Teacher/Parent) và Web (Staff) đều dùng chung endpoint.
     */
    @Operation(summary = "[BOTH] Change password for authenticated user")
    @PutMapping("/change-password")
    public ResponseEntity<?> changePassword(@AuthenticationPrincipal User user,
                                            @Valid @RequestBody ChangePasswordRequest request) {
        try {
            // Self-service only: bind the target account to the authenticated JWT.
            // Keep request.username for compatibility with existing clients, but
            // never trust it to select the account whose password is changed.
            authService.changePassword(user.getUsername(), request.currentPassword(), request.newPassword());
            return ResponseEntity.ok(Map.of("success", true, "message", "Password changed successfully."));
        } catch (IllegalArgumentException ex) {
            // User not found — input ref tới resource không tồn tại. RFC 7807: 404.
            return ResponseEntity.status(404).body(Map.of(
                    "success", false,
                    "message", ex.getMessage(),
                    "errorCode", "USER_NOT_FOUND"
            ));
        } catch (IllegalStateException ex) {
            // Current password mismatch — credential không đúng. Semantic 401.
            // Why không phải 403: 403 = "biết bạn là ai nhưng cấm"; 401 = "credential
            // bạn vừa cung cấp sai" — đúng với "old password sai".
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "Current password is incorrect.",
                    "errorCode", "INVALID_CURRENT_PASSWORD"
            ));
        }
    }

    // ──────────────────── MoovPass Check-in ────────────────────

    /**
     * POST /api/auth/checkin
     * Tương đương AuthController.CheckInMoovPass() — quét thẻ MoovPass
     */
    /**
     * [WEB] MoovPass check-in tại quầy lễ tân (Staff quét thẻ).
     */
    @Operation(summary = "[WEB] Scan MoovPass key for check-in")
    @PostMapping("/checkin")
    @PreAuthorize("hasAnyRole('RECEPTION','GATE_SCANNER')")
    public ResponseEntity<?> checkIn(@Valid @RequestBody CheckInRequest request,
                                     @AuthenticationPrincipal User user) {
        Integer staffId = requireSelfStaff(user, request.staffId());
        if (staffId <= 0) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Staff ID and KeyCode are required.",
                    "errorCode", "INVALID_INPUT"
            ));
        }

        try {
            MoovPassResponses.CheckInResult result = moovPassService.checkIn(
                    request.keyCode(), staffId, request.classId());

            if (!result.success()) {
                return ResponseEntity.ok(Map.of(
                        "success", false,
                        "message", result.message()
                ));
            }

            // WHY map đầy đủ "data": staff-web result modal cần passType (numeric,
            // để hiện đúng badge Entry/Day/Session thay vì fallback Entry mặc định)
            // + keyCode (mã vé) + scansUsed/maxScans (remaining) — trước đây bị
            // rớt hết vì response chỉ có success/message.
            Map<String, Object> data = new java.util.HashMap<>();
            data.put("moovPassKeyId", result.moovPassKeyId());
            data.put("keyCode", result.keyCode());
            data.put("passType", result.passType());
            data.put("staffId", staffId);
            data.put("partnerName", result.partnerName());
            data.put("scannedAt", result.scannedAt());
            data.put("scansUsed", result.scansUsed());
            data.put("maxScans", result.maxScans());
            data.put("firstScanAt", result.firstScanAt());
            data.put("expirationAt", result.expirationAt());

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", result.message(),
                    "data", data
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "Unauthorized or inactive staff.",
                    "errorCode", "UNAUTHORIZED"
            ));
        } catch (com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
            // Luật nghiệp vụ từ chối lượt quét (vd học viên hết buổi và quá hạn nợ) là lỗi của yêu cầu, không phải lỗi
            // máy chủ: 409 kèm đúng message để màn quét hiển thị (TC-I-07: 22.681 lượt bị gom thành 500).
            return ResponseEntity.status(409).body(Map.of(
                    "success", false,
                    "message", ex.getMessage(),
                    "errorCode", ex.getErrorCode() != null ? ex.getErrorCode() : "BUSINESS_RULE"
            ));
        } catch (Exception ex) {
            log.error("Check-in error: {}", ex.getMessage());
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "message", "Internal server error.",
                    "errorCode", "SERVER_ERROR"
            ));
        }
    }

    /**
     * GET /api/auth/checkin-history/today?staffId=
     * Tương đương AuthController.GetTodayCheckInHistory()
     */
    /**
     * [WEB] Lịch sử check-in trong ngày theo Staff.
     */
    @Operation(summary = "[WEB] Get today's check-in history by staff")
    @GetMapping("/checkin-history/today")
    @PreAuthorize("hasAnyRole('RECEPTION','GATE_SCANNER')")
    public ResponseEntity<?> todayHistory(@RequestParam Integer staffId,
                                          @AuthenticationPrincipal User user) {
        staffId = requireSelfStaff(user, staffId);
        if (staffId == null || staffId <= 0) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Staff ID is required.",
                    "errorCode", "INVALID_INPUT"
            ));
        }
        // Delegate to MoovPassService
        return ResponseEntity.ok(moovPassService.getTodayCheckInHistory(staffId));
    }

    /**
     * GET /api/auth/checkin-history?staffId=&days=
     *
     * WHY thêm endpoint này: /checkin-history/today chỉ trả log trong ngày hiện
     * tại → mobile staff app không xem được scan của hôm qua / tuần trước.
     * Endpoint mới trả về log trong N ngày gần nhất (default 7, clamp [1, 30])
     * để màn History bucket today / yesterday / earlier hoạt động đúng nghĩa.
     *
     * Why default 7 / max 30:
     *   Staff thường chỉ truy ngược 1 tuần để đối soát ca làm; 30 ngày là cap
     *   chống abuse — query xa hơn nên đi qua endpoint statistics có pagination.
     */
    @Operation(summary = "[WEB] Get recent check-in history by staff (last N days)")
    @GetMapping("/checkin-history")
    @PreAuthorize("hasAnyRole('RECEPTION','GATE_SCANNER')")
    public ResponseEntity<?> recentHistory(
            @RequestParam Integer staffId,
            @RequestParam(required = false, defaultValue = "7") Integer days,
            @AuthenticationPrincipal User user) {
        staffId = requireSelfStaff(user, staffId);
        if (staffId == null || staffId <= 0) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Staff ID is required.",
                    "errorCode", "INVALID_INPUT"
            ));
        }
        // Clamp days [1, 30] — defensive guard kể cả khi FE gửi giá trị xấu.
        int clampedDays = Math.max(1, Math.min(30, days != null ? days : 7));
        return ResponseEntity.ok(moovPassService.getRecentCheckInHistory(staffId, clampedDays));
    }

    /**
     * GET /api/auth/getListClass?staffId=
     * Tương đương AuthController.GetListClass() — lấy classes mà staff có quyền quét
     */
    /**
     * [WEB] Danh sách lớp mà Staff có quyền quét check-in.
     */
    @Operation(summary = "[WEB] Get class list accessible by staff for check-in")
    @GetMapping("/getListClass")
    @PreAuthorize("hasAnyRole('RECEPTION','GATE_SCANNER')")
    public ResponseEntity<?> getListClass(@RequestParam Integer staffId,
                                          @AuthenticationPrincipal User user) {
        staffId = requireSelfStaff(user, staffId);
        return ResponseEntity.ok(moovPassService.getClassesForStaff(staffId));
    }

    /** 429 cùng dạng body với đăng nhập thất bại ({@code success=false}) để các màn đăng nhập hiện đúng thông báo. */
    private ResponseEntity<?> tooManyLoginAttempts() {
        return ResponseEntity.status(429)
                .header("Retry-After", String.valueOf(com.moovpark.moovparkbackend.services.LoginAttemptLimiter.RETRY_AFTER_SECONDS))
                .body(Map.of(
                        "success", false,
                        "message", "Too many sign-in attempts. Please wait a few minutes and try again.",
                        "errorCode", "TOO_MANY_ATTEMPTS"));
    }

    private Integer requireSelfStaff(User user, Integer requestedStaffId) {
        // ROLE-AUDIT P1-3: phạm vi của caller chỉ suy qua CallerContextService.
        Integer selfId = callerContextService.resolve(user).staffId();
        if (selfId == null) {
            throw new ForbiddenException("Only staff accounts may scan passes.");
        }
        if (requestedStaffId != null && !selfId.equals(requestedStaffId)) {
            throw new ForbiddenException("Scanner identity must match the signed-in staff account.");
        }
        return selfId;
    }

    /**
     * [BOTH] User click link trong email để confirm reset — dùng chung cho cả app và web.
     */
    @Operation(summary = "[BOTH] Confirm password reset via email link")
    @GetMapping("/confirm-reset-password")
    public ResponseEntity<?> confirmResetPassword(@RequestParam String token) {
        boolean success = authService.confirmResetPassword(token);
        if (success) {
            return ResponseEntity.ok(Map.of("success", true, "message", "✅ Your password has been reset. You can now log in."));
        } else {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "❌ Invalid or expired reset token."));
        }
    }
}
