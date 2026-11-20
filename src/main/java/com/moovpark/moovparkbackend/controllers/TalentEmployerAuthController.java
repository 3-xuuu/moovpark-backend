package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.LoginRequest;
import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.RequestOtpRequest;
import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.SignupRequest;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.AuthResult;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import com.moovpark.moovparkbackend.services.talent.TalentEmployerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Đăng ký / đăng nhập nhà tuyển dụng Talent Lite (docs/TALENT_PLAN.md Phase 1a) — OTP email, không mật khẩu.
 *
 * <p>Dùng chung máy OTP, giới hạn theo IP và Turnstile với đăng nhập ứng viên (TalentAuthController): cùng bảng mã,
 * cùng hành động Turnstile "talent_otp", cùng bucket giới hạn IP. Lỗi nghiệp vụ trả ProblemDetail 400 kèm
 * {@code errorCode} (GlobalExceptionHandler).</p>
 */
@RestController
@RequestMapping("/api/talent/employer/auth")
@RequiredArgsConstructor
@Tag(name = "Talent Employer Auth", description = "Đăng ký / đăng nhập nhà tuyển dụng Talent Lite (OTP email)")
public class TalentEmployerAuthController {

    private final TalentAuthService talentAuthService;
    private final TalentEmployerService employerService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;

    @Operation(summary = "[PUBLIC] Gửi mã OTP tới email nhà tuyển dụng")
    @PostMapping("/request-otp")
    public ResponseEntity<Map<String, Object>> requestOtp(@Valid @RequestBody RequestOtpRequest request,
                                                          HttpServletRequest http) {
        // Cùng thứ tự với TalentAuthController: giới hạn IP rồi Turnstile TRƯỚC khi tạo mã và gửi thư.
        String clientIp = ipResolver.resolve(http);
        if (!rateLimiter.tryAcquireTalentOtp(clientIp, "request")) {
            throw new RateLimitedException("Too many login code requests. Please try again later.");
        }
        botVerification.verify(request.turnstileToken(), TalentAuthController.BOT_ACTION, RequestOrigin.hostname(http), clientIp);
        talentAuthService.requestOtp(request.email());
        return ResponseEntity.ok(Map.of("success", true));
    }

    @Operation(summary = "[PUBLIC] Đăng ký tổ chức Talent Lite bằng mã OTP")
    @PostMapping("/signup")
    public ResponseEntity<AuthResult> signup(@Valid @RequestBody SignupRequest request, HttpServletRequest http) {
        assertVerifyAllowed(http);
        return ResponseEntity.ok(employerService.signup(request));
    }

    @Operation(summary = "[PUBLIC] Đăng nhập nhà tuyển dụng Talent Lite bằng mã OTP")
    @PostMapping("/login")
    public ResponseEntity<AuthResult> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        assertVerifyAllowed(http);
        return ResponseEntity.ok(employerService.login(request.email(), request.code()));
    }

    /** Mỗi mã đã giới hạn số lần nhập; giới hạn theo IP chặn dò mã trên nhiều email cùng lúc. */
    private void assertVerifyAllowed(HttpServletRequest http) {
        if (!rateLimiter.tryAcquireTalentOtp(ipResolver.resolve(http), "verify")) {
            throw new RateLimitedException("Too many attempts. Please try again later.");
        }
    }
}
