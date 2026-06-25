package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.models.MeetingBooking;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.MeetingBookingRepository;
import com.moovpark.moovparkbackend.services.MeetingBookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * AdminBookingController — SYSTEM_ADMIN xem lịch hẹn + đổi trạng thái + HOST phòng.
 *
 * <h3>Host trực tiếp ở role admin (không cần teacher app):</h3>
 * Admin là {@link User} thật → BE mint token ProGuidePass {@code sub="moovpark:admin:<id>"}
 * (không gắn role TEACHER) cho FE connect SignalR hub. Admin gọi {@code CreateSession}
 * → HybeLive sinh code MỚI → FE gọi {@code PATCH /room} ghi code về booking + set
 * LIVE + gửi mail "phòng đã mở" cho investor.
 *
 * <p>{@code /api/admin/**} chỉ trong AUTHENTICATED_ROUTES; role siết method-level.</p>
 */
@RestController
@RequestMapping("/api/admin/bookings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminBookingController {

    private final MeetingBookingRepository bookingRepository;
    private final MeetingBookingService bookingService;
    private final ProGuidePassTokenFactory tokenFactory;
    private final HybeLiveSessionClient hybeLiveClient;

    private static final Set<String> ALLOWED_STATUS =
            Set.of("PENDING", "CONFIRMED", "LIVE", "COMPLETED", "CANCELLED");

    @GetMapping
    public ResponseEntity<List<MeetingBooking>> list() {
        return ResponseEntity.ok(bookingRepository.findAllByOrderByCreatedAtDesc());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Integer id,
                                          @RequestBody StatusRequest req) {
        if (req == null || req.status() == null
                || !ALLOWED_STATUS.contains(req.status().toUpperCase())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid status"));
        }
        MeetingBooking updated = bookingService.updateStatus(id, req.status().toUpperCase());
        if (updated == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(updated);
    }

    /**
     * Cấp token ProGuidePass để admin làm HOST phòng từ trình duyệt admin.
     * sub namespaced "moovpark:admin:&lt;userId&gt;"; FE dùng cùng giá trị
     * {@code hostUserId} khi invoke {@code CreateSession} để host-check nhất quán.
     */
    @PostMapping("/{id}/host-token")
    public ResponseEntity<?> hostToken(@PathVariable Integer id,
                                       @AuthenticationPrincipal User user) {
        if (!bookingRepository.existsById(id)) return ResponseEntity.notFound().build();
        String hostUserId = "moovpark:admin:" + user.getId();
        String name = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName() : "MoovPark Team";
        String token = tokenFactory.mintToken(hostUserId, name, name, user.getEmail());
        return ResponseEntity.ok(new HostTokenResponse(
                token, hybeLiveClient.getBaseUrl(), tokenFactory.getAccessTokenMinutes(),
                hostUserId, name));
    }

    /**
     * Admin đã tạo phòng (SignalR CreateSession trả code) → ghi code về booking,
     * set LIVE + gửi mail "phòng đã mở" cho investor.
     */
    @PatchMapping("/{id}/room")
    public ResponseEntity<?> setRoom(@PathVariable Integer id, @RequestBody RoomRequest req) {
        if (req == null || req.code() == null || req.code().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "code is required"));
        }
        MeetingBooking updated = bookingService.markLive(id, req.code().trim(), req.deepLink());
        if (updated == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(updated);
    }

    public record StatusRequest(String status) {}

    public record RoomRequest(String code, String deepLink) {}

    public record HostTokenResponse(
            String accessToken, String hybeLiveBaseUrl, long tokenExpiresMinutes,
            String hostUserId, String hostDisplayName) {}
}
