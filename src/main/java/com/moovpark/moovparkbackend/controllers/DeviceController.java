package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.DeviceToken;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.DeviceTokenRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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
// Phân quyền gom về SecurityConfig (Endpoints.MOBILE_DEVICE_ROUTES) — cả 2 endpoint TEACHER/PARENT.
@Tag(name = "Devices", description = "[APP] Đăng ký token thiết bị cho chuông gọi (FCM/APNs VoIP)")
public class DeviceController {

    private final DeviceTokenRepository deviceTokenRepository;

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

    /** Xoá token thuộc về userId hiện tại. Bỏ qua nếu rỗng/không khớp. Dữ liệu cũ có thể trùng token → xoá hết bản ghi khớp, không chỉ 1. */
    private void deleteOwned(String token, Integer userId) {
        if (token == null || token.isBlank()) return;
        deviceTokenRepository.findAllByToken(token.trim()).stream()
                .filter(d -> userId.equals(d.getUserId()))
                .forEach(deviceTokenRepository::delete);
    }

    /** Upsert 1 token (đáng lẽ UNIQUE). Bỏ qua nếu rỗng. Re-register chỉ cập nhật chủ sở hữu; nếu dữ liệu cũ trùng token thì gộp về 1 row, xoá các row thừa. */
    private void upsert(Integer userId, String platform, String tokenType, String token) {
        if (token == null || token.isBlank()) return;
        List<DeviceToken> existing = deviceTokenRepository.findAllByToken(token.trim());
        DeviceToken row;
        if (existing.isEmpty()) {
            row = DeviceToken.builder().token(token.trim()).build();
        } else {
            row = existing.get(0);
            existing.stream().skip(1).forEach(deviceTokenRepository::delete);
        }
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
