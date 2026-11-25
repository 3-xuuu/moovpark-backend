package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.BookingRequest;
import com.moovpark.moovparkbackend.dto.response.portal.BookingResponse;
import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.MeetingBooking;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.MeetingBookingRepository;
import com.moovpark.moovparkbackend.services.MeetingBookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * PortalBookingController — investor đặt lịch hẹn họp (thay Zoom bằng HybeLive).
 *
 * <p>Nằm dưới {@code /api/portal/**} → SecurityFilterChain portal đã ép
 * {@code hasRole('INVESTOR')} (xem {@code SecurityConfig}). Nên principal ở đây
 * luôn là investor đã đăng nhập; {@code auth.getName()} = email investor.</p>
 */
@RestController
@RequestMapping("/api/portal/booking")
@RequiredArgsConstructor
@Slf4j
public class PortalBookingController {

    private final InvestmentRepository investmentRepository;
    private final MeetingBookingRepository bookingRepository;
    private final MeetingBookingService bookingService;
    private final ProGuidePassTokenFactory tokenFactory;
    private final HybeLiveSessionClient hybeLiveClient;

    private String currentEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null ? auth.getName() : null;
    }

    /** Tạo lịch hẹn → reserve phòng HybeLive + gửi mail (admin + investor). */
    @PostMapping("/meeting")
    public ResponseEntity<BookingResponse> bookMeeting(@RequestBody BookingRequest request) {
        String email = currentEmail();
        Investment investor = email != null
                ? investmentRepository.findByEmail(email).orElse(null) : null;

        LocalDateTime when = parseWhen(request.date());
        int duration = request.duration() != null ? request.duration() : 30;
        String fullName = investor != null ? investor.getFullName() : email;
        String phone = investor != null ? investor.getPhone() : null;

        MeetingBooking booking = bookingService.createBooking(
                investor != null ? investor.getId() : null,
                fullName, email, phone, when, duration, request.note());

        log.info("Meeting booked #{} by {} at {}", booking.getId(), email, when);

        return ResponseEntity.ok(new BookingResponse(
                true,
                "Meeting booked successfully. A confirmation email is on its way.",
                booking.getId(),
                booking.getHybeliveCode())); // meetingLink slot dùng cho code phòng
    }

    /** Investor xem lại các lịch hẹn của chính mình (để bấm Join khi đến giờ). */
    @GetMapping("/mine")
    public ResponseEntity<List<MeetingBooking>> myBookings() {
        String email = currentEmail();
        if (email == null) return ResponseEntity.ok(List.of());
        return ResponseEntity.ok(bookingRepository.findByEmailOrderByCreatedAtDesc(email));
    }

    /**
     * Cấp token ProGuidePass ngắn hạn để investor join phòng (LiveKit/SignalR) từ
     * portal web. sub namespaced theo email để không đụng user thật ProGuidePass.
     */
    @PostMapping("/live-token")
    public ResponseEntity<LiveTokenResponse> liveToken() {
        String email = currentEmail();
        Investment investor = email != null
                ? investmentRepository.findByEmail(email).orElse(null) : null;
        String sub = "moovpark:investor:" + (investor != null ? investor.getId() : email);
        String name = investor != null ? investor.getFullName() : email;

        String token = tokenFactory.mintToken(sub, name, name, email);
        return ResponseEntity.ok(new LiveTokenResponse(
                token, hybeLiveClient.getBaseUrl(), tokenFactory.getAccessTokenMinutes()));
    }

    /**
     * ISO-8601 (FE sends {@code Date.toISOString()}, UTC 'Z') → LocalDateTime UTC. Blank means "now". A value without a zone
     * offset is read as UTC (the stored zone). An unparseable value or a time clearly in the past is a 400: previously both
     * were silently replaced by "now", so a booking for next week was stored as an immediate meeting (TC-H-17).
     * A small grace ({@link #PAST_TOLERANCE_MINUTES}) absorbs a visitor's device clock running behind, so "book now" still works.
     */
    /** How far in the past a requested time may be before it counts as a mistake (client clock skew). */
    static final long PAST_TOLERANCE_MINUTES = 15;

    static LocalDateTime parseWhen(String iso) {
        return parseWhen(iso, LocalDateTime.now(ZoneOffset.UTC));
    }

    static LocalDateTime parseWhen(String iso, LocalDateTime nowUtc) {
        if (iso == null || iso.isBlank()) return nowUtc;
        LocalDateTime when;
        try {
            when = OffsetDateTime.parse(iso.trim()).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (Exception offsetFailed) {
            try {
                when = LocalDateTime.parse(iso.trim());
            } catch (Exception localFailed) {
                throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                        "Invalid meeting time. Use an ISO-8601 date-time, for example 2026-12-01T10:00:00Z.");
            }
        }
        if (when.isBefore(nowUtc.minusMinutes(PAST_TOLERANCE_MINUTES))) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("The meeting time must be in the future.");
        }
        return when;
    }

    public record LiveTokenResponse(String accessToken, String hybeLiveBaseUrl, long tokenExpiresMinutes) {}
}
