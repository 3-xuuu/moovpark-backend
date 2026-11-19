package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import jakarta.servlet.http.HttpServletRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Đăng nhập ứng viên talent.moovpark.com — OTP 6 số qua email, không mật khẩu
 * (xem TalentProfile.java WHY không gắn User/Auth).
 */
@RestController
@RequestMapping("/api/talent/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Talent Auth", description = "Đăng nhập ứng viên (OTP email)")
public class TalentAuthController {

    /** Hành động Turnstile của form đăng nhập talent (BOT_PROTECTION_ACTION_MODES=talent_otp=...). */
    static final String BOT_ACTION = "talent_otp";

    private final TalentAuthService talentAuthService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;

    @Operation(summary = "[PUBLIC] Gửi mã OTP đăng nhập tới email ứng viên")
    @PostMapping("/request-otp")
    public ResponseEntity<?> requestOtp(@Valid @RequestBody RequestOtpRequest request, HttpServletRequest http) {
        // Mỗi lần gọi gửi một thư: giới hạn theo IP rồi xác minh người thật (Turnstile) TRƯỚC khi tạo mã, cùng thứ tự với các
        // form công khai khác (EmployerInquiryController). Cooldown theo email ở service không chặn được bot rải nhiều email.
        String clientIp = ipResolver.resolve(http);
        if (!rateLimiter.tryAcquireTalentOtp(clientIp, "request")) {
            throw new RateLimitedException("Too many login code requests. Please try again later.");
        }
        botVerification.verify(request.botToken(), BOT_ACTION, RequestOrigin.hostname(http), clientIp);
        try {
            talentAuthService.requestOtp(request.email());
            return ResponseEntity.ok(Map.of("success", true));
        } catch (BusinessException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "[PUBLIC] Xác thực OTP, trả access token")
    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@Valid @RequestBody VerifyOtpRequest request, HttpServletRequest http) {
        // Mỗi mã đã giới hạn số lần nhập; giới hạn theo IP chặn thêm việc dò mã trên nhiều email cùng lúc.
        if (!rateLimiter.tryAcquireTalentOtp(ipResolver.resolve(http), "verify")) {
            throw new RateLimitedException("Too many attempts. Please try again later.");
        }
        try {
            TalentAuthService.TalentAuthResult result =
                    talentAuthService.verifyOtp(request.email(), request.code());
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "accessToken", result.accessToken(),
                    "profile", Map.of(
                            "id", result.profileId(),
                            "email", result.email(),
                            "fullName", result.fullName(),
                            "profileComplete", result.profileComplete())));
        } catch (BusinessException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Đăng xuất (stateless — client tự xoá token)")
    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        return ResponseEntity.ok(Map.of("success", true));
    }

    // @Email: không gửi OTP tới chuỗi tùy ý (TC-J-285).
    public record RequestOtpRequest(@NotBlank @Email String email, @Size(max = 2048) String botToken) {}

    public record VerifyOtpRequest(@NotBlank String email, @NotBlank String code) {}
}
