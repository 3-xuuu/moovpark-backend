package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.TalentAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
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

    private final TalentAuthService talentAuthService;

    @Operation(summary = "[PUBLIC] Gửi mã OTP đăng nhập tới email ứng viên")
    @PostMapping("/request-otp")
    public ResponseEntity<?> requestOtp(@Valid @RequestBody RequestOtpRequest request) {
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
    public ResponseEntity<?> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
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
    public record RequestOtpRequest(@NotBlank @Email String email) {}

    public record VerifyOtpRequest(@NotBlank String email, @NotBlank String code) {}
}
