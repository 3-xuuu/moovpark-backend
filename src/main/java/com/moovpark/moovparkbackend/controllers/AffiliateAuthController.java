package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.AffiliateAuthI18n;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Đăng nhập cho affiliate tự đăng ký (KOL) tại moovpark.com/affiliate.
 *
 * <p><b>WHY namespace auth riêng (mirror PortalAuthController)?</b> KOL không có
 * row trong bảng {@code users} — họ không dùng bất kỳ chức năng vận hành nào của
 * app chính. Dùng chung UserDetailsService toàn cục sẽ lookup {@code users} và
 * fail, hoặc tệ hơn là resolve nhầm sang một User trùng username (chính lỗi đã
 * gặp ở portal investor, xem AppConfig#investorUserDetailsService).</p>
 *
 * <p>Chain bảo vệ: SecurityConfig#affiliateSecurityFilterChain khớp
 * {@code /api/affiliate/**}, mở {@code /auth/**} và bắt {@code hasRole("AFFILIATE")}
 * cho mọi endpoint còn lại.</p>
 */
@RestController
@RequestMapping("/api/affiliate/auth")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Affiliate Auth", description = "Đăng nhập cho đối tác giới thiệu (KOL)")
public class AffiliateAuthController {

    private final AuthenticationManager affiliateAuthenticationManager;
    private final AffiliateAccountRepository accountRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final com.moovpark.moovparkbackend.services.PasswordGeneratorService passwordGenerator;

    /** 14 ký tự ngẫu nhiên: mật khẩu tạm không được đoán ra trong thời gian chờ người dùng đổi. */
    private static final int TEMP_PASSWORD_LENGTH = 14;

    @Operation(summary = "[PUBLIC] Đăng nhập affiliate")
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request,
                                    @RequestParam(required = false) String lang) {
        String resolvedLang = LocalizationHelper.resolveLangCode(lang);
        // Normalize lowercase: đăng ký lưu email lowercase, Postgres so sánh phân
        // biệt hoa/thường → không normalize sẽ fail oan khi user gõ khác case.
        String email = request.email() == null ? null : request.email().trim().toLowerCase();
        try {
            affiliateAuthenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));

            AffiliateAccount account = accountRepository.findByEmailIgnoreCase(email)
                    .orElseThrow(() -> new IllegalStateException("Affiliate not found after auth"));

            Map<String, Object> claims = Map.of(
                    "role", "AFFILIATE",
                    "userType", "AFFILIATE",
                    "profileId", account.getId(),
                    "email", account.getEmail()
            );
            String accessToken = jwtService.generateTokenForSubject(account.getEmail(), claims);
            String refreshToken = jwtService.generateTokenForSubject(account.getEmail(), Map.of("type", "refresh"));

            log.info("Affiliate login successful: id={}, email={}", account.getId(), email);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "accessToken", accessToken,
                    "refreshToken", refreshToken,
                    "profile", Map.of(
                            "id", account.getId(),
                            "code", account.getCode(),
                            "displayName", account.getDisplayName(),
                            "email", account.getEmail())
            ));

        } catch (BadCredentialsException ex) {
            log.warn("Failed affiliate login attempt for email: {}", email);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "success", false,
                    "message", AffiliateAuthI18n.t(resolvedLang, AffiliateAuthI18n.Key.ERR_BAD_CREDENTIALS)));
        } catch (org.springframework.security.core.userdetails.UsernameNotFoundException ex) {
            // affiliateUserDetailsService ném khi: không tồn tại, chưa có password,
            // hoặc status ≠ ACTIVE (PENDING/REJECTED/SUSPENDED). Trả message phân
            // biệt được "chờ duyệt" để KOL không tưởng mình gõ sai mật khẩu.
            log.warn("Affiliate login rejected (not active/not found): {}", email);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "success", false,
                    "message", AffiliateAuthI18n.t(resolvedLang, AffiliateAuthI18n.Key.ERR_NOT_ACTIVE)));
        } catch (Exception ex) {
            log.error("Error during affiliate login", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "success", false,
                    "message", AffiliateAuthI18n.t(resolvedLang, AffiliateAuthI18n.Key.ERR_GENERIC)));
        }
    }

    /**
     * Quên mật khẩu — sinh mật khẩu mới + email. Luôn trả 200 generic để không
     * tiết lộ email nào đã đăng ký (chống dò tài khoản).
     */
    @Operation(summary = "[PUBLIC] Quên mật khẩu affiliate")
    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody ForgotPasswordRequest request,
                                             @RequestParam(required = false) String lang) {
        String resolvedLang = LocalizationHelper.resolveLangCode(lang);
        String email = request.email() != null ? request.email().trim().toLowerCase() : null;
        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false,
                    "message", AffiliateAuthI18n.t(resolvedLang, AffiliateAuthI18n.Key.ERR_EMAIL_REQUIRED)));
        }

        accountRepository.findByEmailIgnoreCase(email)
                // Chỉ reset cho account ĐÃ duyệt — hồ sơ PENDING/REJECTED chưa từng
                // có mật khẩu, gửi mật khẩu mới sẽ tạo đường vòng qua bước duyệt.
                .filter(AffiliateAccount::isActive)
                .ifPresent(account -> {
                    String newPassword = passwordGenerator.generate(TEMP_PASSWORD_LENGTH);
                    account.setPassword(passwordEncoder.encode(newPassword));
                    accountRepository.save(account);
                    emailService.sendEmail(email, "Your new password — MoovPark Affiliate",
                            EmailLayout.wrap("Your new password",
                                    EmailLayout.p("Hi " + EmailLayout.esc(account.getDisplayName()) + ",")
                                            + EmailLayout.p("Your affiliate account password has been reset. "
                                                    + "Here is your new password:")
                                            + EmailLayout.table("New password", EmailLayout.esc(newPassword))
                                            + EmailLayout.callout("For your account security, please sign in and "
                                                    + "change this password immediately.")
                                            + EmailLayout.signature()));
                    log.info("Affiliate password reset issued: id={}", account.getId());
                });

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", AffiliateAuthI18n.t(resolvedLang, AffiliateAuthI18n.Key.MSG_FORGOT_SENT)));
    }

    @Operation(summary = "Đăng xuất (stateless — client tự xoá token)")
    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        return ResponseEntity.ok(Map.of("success", true));
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record ForgotPasswordRequest(String email) {}
}
