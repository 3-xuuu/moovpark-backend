package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.PortalLoginRequest;
import com.moovpark.moovparkbackend.dto.response.portal.InvestorProfileResponse;
import com.moovpark.moovparkbackend.dto.response.portal.PortalLoginResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import com.moovpark.moovparkbackend.services.EmailService;
import jakarta.validation.Valid;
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

@RestController
@RequestMapping("/api/portal/auth")
@RequiredArgsConstructor
@Slf4j
public class PortalAuthController {

    private final AuthenticationManager portalAuthenticationManager;
    private final InvestmentRepository investmentRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final com.moovpark.moovparkbackend.services.PasswordGeneratorService passwordGenerator;

    /** 14 ký tự ngẫu nhiên: mật khẩu tạm không được đoán ra trong thời gian chờ người dùng đổi. */
    private static final int TEMP_PASSWORD_LENGTH = 14;

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody PortalLoginRequest request) {
        // Chuẩn hoá email về lowercase: register lưu email lowercase, còn Postgres
        // findByEmail phân biệt hoa/thường → không normalize ở login sẽ khiến user
        // gõ khác case (John@x.com vs john@x.com) không khớp → đăng nhập fail oan.
        String email = request.email() == null ? null : request.email().trim().toLowerCase();
        try {
            // portalAuthenticationManager chỉ resolve investor (bảng investments),
            // tách hẳn khỏi UserDetailsService của app chính (bảng users).
            portalAuthenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password())
            );

            // Fetch the investor to build the response
            Investment investor = investmentRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("Investor not found after auth"));

            // Build custom claims for the portal token
            Map<String, Object> claims = Map.of(
                    "role", "INVESTOR",
                    "userType", "INVESTOR",
                    "profileId", investor.getId(),
                    "email", investor.getEmail()
            );

            // Generate token using the overloaded method we added
            String accessToken = jwtService.generateTokenForSubject(investor.getEmail(), claims);
            String refreshToken = jwtService.generateTokenForSubject(investor.getEmail(), Map.of("type", "refresh"));

            InvestorProfileResponse profileResponse = new InvestorProfileResponse(
                    investor.getId(),
                    investor.getEmail(),
                    investor.getFullName(),
                    investor.getPhone(),
                    investor.getStatus(),
                    investor.getCurrentStage(),
                    null, // avatarUrl
                    investor.getAvailableCapital(),
                    investor.getProductLine()
            );

            PortalLoginResponse response = new PortalLoginResponse(
                    true,
                    "Login successful",
                    accessToken,
                    refreshToken,
                    profileResponse
            );

            log.info("Portal login successful for investor: {}", investor.getEmail());
            return ResponseEntity.ok(response);

        } catch (BadCredentialsException ex) {
            log.warn("Failed portal login attempt for email: {}", request.email());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "success", false,
                    "message", "Invalid email or password"
            ));
        } catch (Exception ex) {
            log.error("Error during portal login", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "success", false,
                    "message", "An error occurred during login"
            ));
        }
    }

    /**
     * Quên mật khẩu — sinh mật khẩu mới, lưu (đã encode) + email cho investor.
     *
     * <p><b>WHY trả generic response:</b> không tiết lộ email có tồn tại hay không
     * (chống dò tài khoản). Luôn 200 "nếu email tồn tại, đã gửi mật khẩu mới".</p>
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody ForgotPasswordRequest request) {
        String email = request.email() != null ? request.email().trim().toLowerCase() : null;
        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Email is required"));
        }

        investmentRepository.findByEmail(email).ifPresent(investor -> {
            String newPassword = passwordGenerator.generate(TEMP_PASSWORD_LENGTH);
            investor.setPassword(passwordEncoder.encode(newPassword));
            investor.setHasPassword("true");
            investmentRepository.save(investor);
            // Tái dùng template "tài khoản đã tạo" — cùng layout credentials.
            emailService.sendNewAccountEmail(email, email, newPassword, "INVESTOR");
            log.info("Portal password reset issued for investor: {}", email);
        });

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "If that email is registered, a new password has been sent."
        ));
    }

    public record ForgotPasswordRequest(String email) {}

    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        // Stateless JWT logout - frontend will clear the token
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Logged out successfully"
        ));
    }
}
