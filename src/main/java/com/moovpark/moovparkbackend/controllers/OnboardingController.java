package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.OnboardingStatusResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.OnboardingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * OnboardingController — tiến độ đào tạo vận hành bắt buộc của partner đang đăng nhập.
 *
 * <p>WHY chỉ CENTER: theo quyết định sản phẩm, chỉ chủ trung tâm (CENTER vừa đăng ký)
 * mới bị buộc đọc tài liệu trước khi vận hành. PARTNER/STAFF không gate ở phase này.</p>
 *
 * <p>WHY đọc partner từ {@code @AuthenticationPrincipal} chứ không nhận id từ client:
 * server-authoritative — client không tự khai partnerId để giả mạo tiến độ.</p>
 */
@RestController
@RequestMapping("/api/me/onboarding")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CENTER')")
@Tag(name = "Onboarding", description = "Training onboarding gate — [WEB] buộc CENTER đọc tài liệu đào tạo")
public class OnboardingController {

    private final OnboardingService onboardingService;

    @Operation(summary = "[WEB] Trạng thái hoàn tất đào tạo của CENTER hiện tại")
    @GetMapping
    public ResponseEntity<OnboardingStatusResponse> getStatus(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(onboardingService.getStatus(user.getId()));
    }

    @Operation(summary = "[WEB] Đánh dấu đã đọc 1 tài liệu đào tạo")
    @PostMapping("/materials/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        onboardingService.markRead(user.getId(), id);
    }

    @Operation(summary = "[WEB] Bỏ đánh dấu đã đọc 1 tài liệu đào tạo")
    @DeleteMapping("/materials/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unmarkRead(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        onboardingService.unmarkRead(user.getId(), id);
    }
}
