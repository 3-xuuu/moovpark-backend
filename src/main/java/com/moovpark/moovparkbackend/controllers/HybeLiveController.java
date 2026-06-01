package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient.HybeLiveSession;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.models.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * HybeLiveController — cầu nối MoovPark ↔ HybeLive (live session của ProGuidePass).
 *
 * <h3>WHY có controller này (token exchange):</h3>
 * Teacher login MoovPark cầm token MoovPark (HS512, không iss/aud) — HybeLive
 * KHÔNG chấp nhận. SigningKey của ProGuidePass chỉ được giữ ở server MoovPark,
 * tuyệt đối không đẩy xuống FE. Nên FE gọi controller này (Bearer = token
 * MoovPark); BE xác thực teacher rồi mint token ProGuidePass để (1) gọi HybeLive
 * tạo phòng và (2) cấp lại cho FE 1 token ngắn hạn để vào hub/LiveKit.
 *
 * <h3>Identity:</h3>
 * {@code sub = "moovpark:<userId>"} — namespace để không đụng user thật của
 * ProGuidePass; mint NHẤT QUÁN cho cùng teacher (HybeLive check host theo sub).
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/hybelive")
@Tag(name = "HybeLive", description = "[WEB/APP] Tạo & tham gia phòng live HybeLive (ProGuidePass)")
public class HybeLiveController {

    private final HybeLiveSessionClient hybeLiveClient;
    private final ProGuidePassTokenFactory tokenFactory;

    /** sub gửi sang ProGuidePass — namespace theo userId của MoovPark. */
    private static String subFor(User user) {
        return "moovpark:" + user.getId();
    }

    private static String displayNameOf(User user) {
        return (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName() : user.getUsername();
    }

    // Chỉ TEACHER được host (tạo phòng). PARENT chỉ join nên không có quyền ở đây.
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "[WEB/APP] Tạo phòng live HybeLive (BE broker, FE không cầm key ProGuidePass)")
    @PostMapping("/sessions")
    public ResponseEntity<CreateSessionResponse> createSession(
            @RequestBody(required = false) CreateSessionRequest req,
            @AuthenticationPrincipal User user) {

        String sub = subFor(user);
        String name = displayNameOf(user);
        String sessionName = (req != null && req.name() != null && !req.name().isBlank())
                ? req.name() : "Live • " + name;
        String hostDisplay = (req != null && req.hostDisplayName() != null && !req.hostDisplayName().isBlank())
                ? req.hostDisplayName() : name;

        HybeLiveSession session = hybeLiveClient.createSession(
                sub, name, user.getEmail(), sessionName, hostDisplay);

        // Token ngắn hạn cho FE vào hub/LiveKit. Cùng sub → host-check ở HybeLive
        // (DELETE / livekit-token role=host) sẽ khớp đúng phòng vừa tạo.
        String feToken = tokenFactory.mintToken(sub, name, name, user.getEmail());

        return ResponseEntity.ok(new CreateSessionResponse(
                session,
                hybeLiveClient.getBaseUrl(),
                hybeLiveClient.getBaseUrl() + session.qrUrl(),
                feToken,
                tokenFactory.getAccessTokenMinutes()));
    }

    // TEACHER (host) + PARENT (visitor web join) đều cần token để vào hub/LiveKit.
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT')")
    @Operation(summary = "[WEB/APP] Cấp token ProGuidePass ngắn hạn cho FE (vào hub/LiveKit, refresh)")
    @PostMapping("/token")
    public ResponseEntity<TokenResponse> issueToken(@AuthenticationPrincipal User user) {
        String name = displayNameOf(user);
        String token = tokenFactory.mintToken(subFor(user), name, name, user.getEmail());
        return ResponseEntity.ok(new TokenResponse(
                token, hybeLiveClient.getBaseUrl(), tokenFactory.getAccessTokenMinutes()));
    }

    // ──────────────────── DTOs ────────────────────

    public record CreateSessionRequest(String name, String hostDisplayName) {}

    public record CreateSessionResponse(
            HybeLiveSession session,
            String hybeLiveBaseUrl,
            String qrUrl,           // URL tuyệt đối ảnh QR (public, dùng cho <img src>)
            String accessToken,     // token ProGuidePass ngắn hạn cho FE
            long tokenExpiresMinutes
    ) {}

    public record TokenResponse(
            String accessToken,
            String hybeLiveBaseUrl,
            long tokenExpiresMinutes
    ) {}
}
