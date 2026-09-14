package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.AccountActivationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * [APP] Kích hoạt tài khoản tạo hộ (phụ huynh từ import Excel / convert lead).
 * Public (permitAll ở {@code Endpoints.PUBLIC_POST_ENDPOINTS}) — người dùng chưa
 * có mật khẩu nên chưa thể đăng nhập. Chống dò: rate-limit theo IP + mã 1 lần +
 * bắt buộc định danh khớp với mã in tay.
 */
@RestController
@RequestMapping("/api/auth/app/activate")
@RequiredArgsConstructor
@Tag(name = "Authentication")
public class AccountActivationController {

    private final AccountActivationService activationService;

    public record ActivateRequest(
            /** Email hoặc SĐT. Bắt buộc với mã in tay; tuỳ chọn với link email. */
            String identifier,
            @NotBlank String code,
            @NotBlank @Size(min = 8, max = 128) String password) {}

    public record ResendRequest(@NotBlank String identifier) {}

    @Operation(summary = "[APP] Activate a provisioned account: set password with activation code/link token")
    @PostMapping
    public ResponseEntity<Map<String, Object>> activate(@Valid @RequestBody ActivateRequest req,
                                                        HttpServletRequest http) {
        activationService.redeem(req.identifier(), req.code(), req.password(), clientIp(http));
        return ResponseEntity.ok(Map.of("success", true,
                "message", "Account activated. You can now sign in."));
    }

    @Operation(summary = "[APP] Resend activation link by email (silent if account unknown/active)")
    @PostMapping("/resend")
    public ResponseEntity<Map<String, Object>> resend(@Valid @RequestBody ResendRequest req,
                                                      HttpServletRequest http) {
        activationService.resendEmail(req.identifier(), clientIp(http));
        return ResponseEntity.ok(Map.of("success", true,
                "message", "If this account exists and is not yet activated, a new link has been sent."));
    }

    private static String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) return request.getRemoteAddr();
        int comma = ip.indexOf(',');
        return comma > 0 ? ip.substring(0, comma).trim() : ip.trim();
    }
}
