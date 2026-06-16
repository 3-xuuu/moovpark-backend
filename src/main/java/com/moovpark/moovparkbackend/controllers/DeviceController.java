package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.DeviceToken;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.DeviceTokenRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * DeviceController — đăng ký token push của thiết bị để nhận "chuông gọi"
 * killed-state (FCM data cho Android, APNs VoIP cho iOS).
 *
 * <p>App mobile gọi sau khi đăng nhập (và mỗi khi token đổi). Idempotent: upsert
 * theo {@code token}. Không xoá token cũ ở đây — token chết sẽ bị FCM/APNs trả
 * lỗi lúc gửi và được dọn ở tầng push (xem CallRingPushService).</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/devices")
@Tag(name = "Devices", description = "[APP] Đăng ký token thiết bị cho chuông gọi (FCM/APNs VoIP)")
public class DeviceController {

    private final DeviceTokenRepository deviceTokenRepository;

    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT')")
    @Operation(summary = "[APP] Đăng ký/ cập nhật token push của thiết bị (idempotent theo token)")
    @PostMapping("/register")
    public ResponseEntity<Void> register(
            @RequestBody RegisterDeviceRequest req,
            @AuthenticationPrincipal User user) {

        if (req == null) return ResponseEntity.badRequest().build();
        String platform = normalizePlatform(req.platform());
        if (platform == null) return ResponseEntity.badRequest().build();

        // iOS có thể gửi cả 2 (fcm cho data + voip cho PushKit); Android chỉ fcm.
        upsert(user.getId(), platform, "FCM", req.fcmToken());
        upsert(user.getId(), platform, "VOIP", req.voipToken());

        return ResponseEntity.accepted().build();
    }

    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT')")
    @Operation(summary = "[APP] Gỡ token thiết bị khi logout (xoá theo token, scoped 1 thiết bị)")
    @DeleteMapping
    public ResponseEntity<Void> unregister(
            @RequestBody UnregisterDeviceRequest req,
            @AuthenticationPrincipal User user) {

        if (req == null) return ResponseEntity.badRequest().build();

        // Xoá THEO TOKEN (không theo userId) → logout máy này KHÔNG đụng device
        // khác cùng user (điện thoại + tablet). filter chủ sở hữu để 1 user không
        // gỡ được token của user khác (chống spoof body).
        deleteOwned(req.fcmToken(), user.getId());
        deleteOwned(req.voipToken(), user.getId());

        // 202: nhận yêu cầu; token không tồn tại/đã đổi chủ là chuyện bình thường.
        return ResponseEntity.accepted().build();
    }

    /** Xoá 1 token chỉ khi nó thuộc về userId hiện tại. Bỏ qua nếu rỗng/không khớp. */
    private void deleteOwned(String token, Integer userId) {
        if (token == null || token.isBlank()) return;
        deviceTokenRepository.findByToken(token.trim())
                .filter(d -> userId.equals(d.getUserId()))
                .ifPresent(deviceTokenRepository::delete);
    }

    /** Upsert 1 token (UNIQUE). Bỏ qua nếu rỗng. Re-register chỉ cập nhật chủ sở hữu. */
    private void upsert(Integer userId, String platform, String tokenType, String token) {
        if (token == null || token.isBlank()) return;
        DeviceToken row = deviceTokenRepository.findByToken(token.trim())
                .orElseGet(() -> DeviceToken.builder().token(token.trim()).build());
        row.setUserId(userId);
        row.setPlatform(platform);
        row.setTokenType(tokenType);
        deviceTokenRepository.save(row);
    }

    private static String normalizePlatform(String p) {
        if (p == null) return null;
        String v = p.trim().toUpperCase();
        return ("ANDROID".equals(v) || "IOS".equals(v)) ? v : null;
    }

    /** fcmToken: Android (& iOS-data nếu dùng); voipToken: iOS PushKit. */
    public record RegisterDeviceRequest(String platform, String fcmToken, String voipToken) {}

    /** Token cần gỡ khi logout (gửi token máy đang giữ; BE xoá đúng chủ sở hữu). */
    public record UnregisterDeviceRequest(String fcmToken, String voipToken) {}
}
