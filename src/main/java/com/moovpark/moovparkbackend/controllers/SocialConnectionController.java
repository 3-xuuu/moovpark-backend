package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.SocialRequests.CallbackRequest;
import com.moovpark.moovparkbackend.dto.request.SocialRequests.ConnectRequest;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.ConnectUrlResponse;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.ConnectionResponse;
import com.moovpark.moovparkbackend.dto.response.SocialResponses.PageOption;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.social.SocialConnectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Kết nối Facebook / Instagram của trung tâm — /api/partner/social (staff-gated,
 * scope root-owner enforce trong service).
 *
 * <p>Luồng: {@code GET connect-url} → mở popup OAuth → Meta redirect về FE kèm code →
 * {@code POST callback} liệt kê Page → người dùng chọn → {@code POST connect}.</p>
 */
@RestController
@RequestMapping("/api/partner/social")
@RequiredArgsConstructor
@Tag(name = "Social Connections", description = "Kết nối Facebook/Instagram để hứng lead")
public class SocialConnectionController {

    private final SocialConnectionService service;

    @Operation(summary = "[OWNER] URL mở hộp thoại đăng nhập Facebook")
    @GetMapping("/meta/connect-url")
    public ResponseEntity<ConnectUrlResponse> connectUrl(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.getConnectUrl(user));
    }

    @Operation(summary = "[OWNER] Đổi OAuth code → danh sách Page để chọn kết nối")
    @PostMapping("/meta/callback")
    public ResponseEntity<List<PageOption>> callback(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody CallbackRequest request) {
        return ResponseEntity.ok(service.handleCallback(user, request.code()));
    }

    @Operation(summary = "[OWNER] Chốt kết nối một Page (subscribe webhook leadgen)")
    @PostMapping("/connections")
    public ResponseEntity<ConnectionResponse> connect(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ConnectRequest request) {
        return ResponseEntity.ok(service.connect(user, request));
    }

    @Operation(summary = "[OWNER] Các Page đã kết nối")
    @GetMapping("/connections")
    public ResponseEntity<List<ConnectionResponse>> list(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listConnections(user));
    }

    @Operation(summary = "[OWNER] Ngắt kết nối một Page")
    @DeleteMapping("/connections/{id}")
    public ResponseEntity<Void> disconnect(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        service.disconnect(user, id);
        return ResponseEntity.noContent().build();
    }
}
