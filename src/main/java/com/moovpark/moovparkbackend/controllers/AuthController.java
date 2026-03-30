package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AuthRequests.*;
import com.moovpark.moovparkbackend.services.AuthService;
import com.moovpark.moovparkbackend.services.MoovPassService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AuthController — xác thực cho toàn bộ client types.
 *
 * Mapping từ C#:
 *   - KidsmoovController.Login()        → POST /api/auth/app/login
 *   - KidsmoovController.ChangePassword() → PUT  /api/auth/change-password
 *   - KidsmoovController.ResetPassword() → POST /api/auth/reset-password
 *   - AuthController.Login()            → POST /api/auth/web/login
 *   - AuthController.ResetPassword()   → POST /api/auth/web/reset-password
 *   - AuthController.CheckInMoovPass() → POST /api/auth/checkin
 *   - AuthController.GetTodayCheckInHistory() → GET /api/auth/checkin-history/today
 *
 * WHY chia 2 endpoints login (app + web):
 *   C# có 2 Controller riêng biệt — gộp lại nhưng phân route rõ ràng theo client type.
 *
 * WHY ResponseEntity<Map<String, Object>>:
 *   Giữ format response JSON linh hoạt như C# anonymous object,
 *   sẽ refactor thành typed records khi hoàn thiện DTO layer.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Authentication", description = "Login, logout, password management")
public class AuthController {

    private final AuthService authService;
    private final MoovPassService moovPassService;
    private final PasswordEncoder passwordEncoder;

    // ──────────────────── App Login (Teacher / Parent) ────────────────────

    /**
     * POST /api/auth/app/login
     * Tương đương KidsmoovController.Login() — clientType = "Teacher" | "Parent"
     */
    @Operation(summary = "Login for Teacher/Parent mobile app")
    @PostMapping("/app/login")
    public ResponseEntity<?> appLogin(@Valid @RequestBody AppLoginRequest request) {
        AuthService.LoginResult result = authService.loginForApp(
                request.username(), request.password(), request.clientType());

        if (!result.success()) {
            return ResponseEntity.ok(Map.of(
                    "success", false,
                    "message", result.message(),
                    "errorCode", result.errorCode() != null ? result.errorCode() : "AUTH_FAILED"
            ));
        }

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "role", result.role(),
                "data", result.profile()
        ));
    }

    // ──────────────────── Web Login (Staff / MoovPass) ────────────────────

    /**
     * POST /api/auth/web/login
     * Tương đương AuthController.Login() — Staff + Partner/Center
     */
    @Operation(summary = "Login for Staff/MoovPass web portal")
    @PostMapping("/web/login")
    public ResponseEntity<?> webLogin(@Valid @RequestBody WebLoginRequest request) {
        AuthService.LoginResult result = authService.loginForWeb(
                request.username(), request.password());

        if (!result.success()) {
            return ResponseEntity.ok(Map.of(
                    "success", false,
                    "message", result.message(),
                    "errorCode", result.errorCode() != null ? result.errorCode() : "AUTH_FAILED"
            ));
        }

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", result.message(),
                "role", result.role(),
                "data", result.profile()
        ));
    }

    // ──────────────────── Password Management ────────────────────

    /**
     * POST /api/auth/reset-password
     * Tương đương KidsmoovController.ResetPassword() — Teacher + Parent reset flow
     */
    @Operation(summary = "Reset password for Teacher or Parent")
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        try {
            if ("Teacher".equalsIgnoreCase(request.role())) {
                authService.resetTeacherPasswordByEmail(request.email());
            } else {
                authService.resetParentPasswordByEmail(request.email());
            }
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "A new password has been sent to your email address."
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.ok(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
            log.error("Password reset failed: {}", ex.getMessage());
            return ResponseEntity.ok(Map.of("success", false, "message", "An error occurred. Please try again."));
        }
    }

    /**
     * POST /api/auth/web/reset-password
     * Tương đương AuthController.ResetPassword() — Staff + MoovPass gửi link reset
     */
    @Operation(summary = "Send password reset link for Staff/MoovPass")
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
    @Operation(summary = "Change password for authenticated user")
    @PutMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        try {
            authService.changePassword(request.username(), request.currentPassword(), request.newPassword());
            return ResponseEntity.ok(Map.of("success", true, "message", "Password changed successfully."));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.ok(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── MoovPass Check-in ────────────────────

    /**
     * POST /api/auth/checkin
     * Tương đương AuthController.CheckInMoovPass() — quét thẻ MoovPass
     */
    @Operation(summary = "Scan MoovPass key for check-in")
    @PostMapping("/checkin")
    public ResponseEntity<?> checkIn(@Valid @RequestBody CheckInRequest request) {
        if (request.staffId() == null || request.staffId() <= 0) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Staff ID and KeyCode are required.",
                    "errorCode", "INVALID_INPUT"
            ));
        }

        try {
            MoovPassService.CheckInResult result = moovPassService.checkIn(
                    request.keyCode(), request.staffId(), request.classId());

            return ResponseEntity.ok(Map.of(
                    "success", result.success(),
                    "message", result.message(),
                    "errorCode", result.errorCode() != null ? result.errorCode() : "",
                    "data", result.data() != null ? result.data() : Map.of()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(401).body(Map.of(
                    "success", false,
                    "message", "Unauthorized or inactive staff.",
                    "errorCode", "UNAUTHORIZED"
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
    @Operation(summary = "Get today's check-in history by staff")
    @GetMapping("/checkin-history/today")
    public ResponseEntity<?> todayHistory(@RequestParam Integer staffId) {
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
     * GET /api/auth/getListClass?staffId=
     * Tương đương AuthController.GetListClass() — lấy classes mà staff có quyền quét
     */
    @Operation(summary = "Get class list accessible by staff for check-in")
    @GetMapping("/getListClass")
    public ResponseEntity<?> getListClass(@RequestParam Integer staffId) {
        return ResponseEntity.ok(moovPassService.getClassesForStaff(staffId));
    }

    /**
     * GET /api/auth/dashboard?partnerId=&fromDate=&toDate=&staffId=
     * Tương đương AuthController.GetDashboardData()
     */
    @Operation(summary = "Get scan dashboard data for Partner/Center")
    @GetMapping("/dashboard")
    public ResponseEntity<?> dashboard(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) java.time.LocalDateTime fromDate,
            @RequestParam(required = false) java.time.LocalDateTime toDate,
            @RequestParam(required = false) Integer staffId) {

        try {
            com.moovpark.moovparkbackend.services.DashboardService.DashboardData data =
                    new com.moovpark.moovparkbackend.services.DashboardService(
                            null, null, null, null) // placeholder — inject via constructor
                    .getDashboardData(partnerId, fromDate, toDate, staffId);

            return ResponseEntity.ok(Map.of("success", true, "data", data));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }
}
