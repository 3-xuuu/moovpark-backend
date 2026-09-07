package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AppMoovPassTopUpRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpQuote;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpRequestSummary;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.MoovPassTopUpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Phụ huynh XIN nạp thêm buổi vào thẻ Session Pass, chờ staff duyệt mới trả
 * tiền được (Pha 3). Không tự ý nạp — xem javadoc MoovPassTopUpServiceImpl
 * cho lý do đổi hướng khỏi bản tự phục vụ ban đầu.
 */
@RestController
@RequestMapping("/api/app/moovpass")
@RequiredArgsConstructor
@Tag(name = "App - MoovPass Top-up", description = "Parent requests session top-up, staff must approve (Pha 3)")
public class AppMoovPassTopUpController {

    private final MoovPassTopUpService topUpService;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "Báo giá THAM KHẢO — available=false kèm lý do nếu không xin được")
    @GetMapping("/cards/{keyId}/top-up-quote")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<TopUpQuote> quote(
            @PathVariable Integer keyId,
            @RequestParam Integer parentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(topUpService.quote(keyId, parent.getId()));
    }

    @Operation(summary = "Xin nạp thêm buổi — tạo yêu cầu PENDING, KHÔNG trả tiền ngay")
    @PostMapping("/cards/{keyId}/top-up-requests")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<TopUpRequestSummary> requestTopUp(
            @PathVariable Integer keyId,
            @Valid @RequestBody AppMoovPassTopUpRequest request,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, request.parentId());
        return ResponseEntity.ok(
                topUpService.requestTopUp(keyId, parent.getId(), request.requestedSessions()));
    }

    @Operation(summary = "Lịch sử yêu cầu nạp buổi của phụ huynh")
    @GetMapping("/top-up-requests")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<TopUpRequestSummary>> listForParent(
            @RequestParam Integer parentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(topUpService.listForParent(parent.getId()));
    }

    /**
     * WHY chỉ nhận requestId, không nhận số buổi/số tiền? — Giá và số buổi đã CHỐT
     * lúc staff duyệt (nằm trên chính request). Nhận lại từ client là mở đường sửa
     * một con số đã được cam kết.
     */
    @Operation(summary = "Sinh link thanh toán cho yêu cầu ĐÃ ĐƯỢC DUYỆT")
    @PostMapping("/top-up-requests/{requestId}/payment-intent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<PaymentIntentResponse> createPaymentIntent(
            @PathVariable Integer requestId,
            @RequestParam Integer parentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(topUpService.createPaymentIntent(requestId, parent.getId()));
    }
}
