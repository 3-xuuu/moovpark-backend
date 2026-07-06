package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.models.MeetingBooking;
import com.moovpark.moovparkbackend.repositories.MeetingBookingRepository;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * PortalGuestController — cấp token cho KHÁCH MỜI join phòng họp bằng CODE mà
 * KHÔNG cần tài khoản portal.
 *
 * <p><b>WHY tách khỏi PortalBookingController:</b> booking controller nằm dưới
 * {@code /api/portal/booking/**} bị SecurityFilterChain portal ép
 * {@code hasRole('INVESTOR')}. Guest chưa đăng nhập → cần path PUBLIC
 * ({@code /api/portal/guest/**}, khai trong {@code Endpoints.PORTAL_PUBLIC_ENDPOINTS}).</p>
 *
 * <p><b>Gate:</b> chỉ mint token khi CODE khớp 1 booking có thật (tức phòng đã
 * được admin mở). Không cho mint token cho code bịa → chống spam phòng lạ.
 * HybeLive vẫn là nguồn chân lý về việc phòng còn "live" hay không (join code
 * chết sẽ nhận SESSION_NOT_FOUND vô hại).</p>
 */
@RestController
@RequestMapping("/api/portal/guest")
@RequiredArgsConstructor
@Slf4j
public class PortalGuestController {

    private final MeetingBookingRepository bookingRepository;
    private final ProGuidePassTokenFactory tokenFactory;
    private final HybeLiveSessionClient hybeLiveClient;

    /** Cấp token ProGuidePass ngắn hạn cho khách mời join phòng bằng code. */
    @PostMapping("/live-token")
    public ResponseEntity<?> guestLiveToken(@RequestBody GuestTokenRequest request) {
        String code = request.code() != null ? request.code().trim() : null;
        if (code == null || code.isBlank()) {
            return ResponseEntity.badRequest().body(java.util.Map.of(
                    "success", false, "message", "Room code is required."));
        }

        MeetingBooking booking = bookingRepository.findByHybeliveCode(code).orElse(null);
        if (booking == null) {
            // 404: code không ứng với phòng nào → không mint token.
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(java.util.Map.of(
                    "success", false, "message", "Meeting room not found or not open yet."));
        }

        // Tên khách hiển thị trong phòng — cắt gọn, fallback "Guest".
        String name = request.name() != null ? request.name().trim() : "";
        if (name.isBlank()) name = "Guest";
        if (name.length() > 60) name = name.substring(0, 60);

        // sub namespaced riêng "guest" + UUID → không đụng investor/user thật,
        // mỗi khách 1 identity riêng trong LiveKit.
        String sub = "moovpark:guest:" + UUID.randomUUID();
        String token = tokenFactory.mintToken(sub, name, name, null);

        log.info("Guest live-token issued for room {} (guest '{}')", code, name);
        return ResponseEntity.ok(new LiveTokenResponse(
                token, hybeLiveClient.getBaseUrl(), tokenFactory.getAccessTokenMinutes(), sub, name));
    }

    public record GuestTokenRequest(@NotBlank String code, String name) {}

    public record LiveTokenResponse(String accessToken, String hybeLiveBaseUrl,
                                    long tokenExpiresMinutes, String userId, String displayName) {}
}
