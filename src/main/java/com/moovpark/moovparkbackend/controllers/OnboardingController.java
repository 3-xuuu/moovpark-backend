package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.OnboardingStatusResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.OnboardingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * OnboardingController — tiến độ đào tạo vận hành bắt buộc của user đang đăng nhập.
 *
 * <p>WHY chỉ còn 1 endpoint đọc? Từ 2026-08-06 tiến độ sinh ra từ việc học thật
 * trong Academy; không còn API "tự khai đã đọc" nữa. Xem
 * {@link OnboardingService}.</p>
 *
 * <p>WHY đọc user từ {@code @AuthenticationPrincipal} chứ không nhận id từ client:
 * server-authoritative — client không tự khai để giả mạo tiến độ.</p>
 */
@RestController
@RequestMapping("/api/me/onboarding")
@RequiredArgsConstructor
// Phân quyền gom về SecurityConfig (Endpoints.CENTER_ONLY_ROUTES).
@Tag(name = "Onboarding", description = "Cổng đào tạo — [WEB] buộc CENTER hoàn thành khoá Academy bắt buộc")
public class OnboardingController {

    private final OnboardingService onboardingService;

    @Operation(summary = "[WEB] Trạng thái hoàn tất đào tạo của user hiện tại")
    @GetMapping
    public ResponseEntity<OnboardingStatusResponse> getStatus(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(onboardingService.getStatus(user.getId()));
    }
}
