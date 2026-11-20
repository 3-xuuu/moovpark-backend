package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TalentRosterRequests.ContactCentre;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.ConsentView;
import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.ContactResult;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import com.moovpark.moovparkbackend.services.talent.TalentRosterConsentService;
import com.moovpark.moovparkbackend.services.talent.TalentRosterContactService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Trung tâm gia sư đăng hộ, phần công khai (docs/TALENT_PLAN.md Phase 2b):
 * <ul>
 *   <li>Trang đồng ý của gia sư bằng token trong link email (không tài khoản). Bảo mật = token 256-bit (chỉ lưu SHA-256), hạn 14
 *       ngày khi mời; sai / hết hạn / đã dùng đều 404. Phản hồi {@code no-store}.</li>
 *   <li>Form liên hệ gia sư đăng hộ qua trung tâm (miễn phí, Turnstile + honeypot + hạn mức): chỉ gửi lời nhắn cho trung tâm,
 *       không bao giờ trả hay gửi SĐT / email gia sư.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/public/talent")
@RequiredArgsConstructor
@Validated
@Tag(name = "Talent Roster (public)", description = "Gia sư đồng ý đăng hộ bằng token; liên hệ gia sư qua trung tâm")
public class PublicTalentRosterController {

    private final TalentRosterConsentService consent;
    private final TalentRosterContactService contact;
    private final LeadIntakeRateLimiter limiter;
    private final BotVerificationService bots;
    private final ClientIpResolver ips;

    @Operation(summary = "Xem lời mời đăng hộ (hoặc trạng thái đã đồng ý để rút). Token sai / hết hạn: 404")
    @GetMapping("/roster/consent/{token}")
    public ResponseEntity<ConsentView> view(HttpServletRequest http, @PathVariable @Size(max = 100) String token) {
        throttle(http);
        return noStore(consent.view(token));
    }

    @Operation(summary = "Gia sư đồng ý: từ đây trung tâm đăng hộ hồ sơ (nếu đủ điều kiện công khai)")
    @PostMapping("/roster/consent/{token}/accept")
    public ResponseEntity<ConsentView> accept(HttpServletRequest http, @PathVariable @Size(max = 100) String token) {
        throttle(http);
        return noStore(consent.accept(token, ips.resolve(http)));
    }

    @Operation(summary = "Gia sư từ chối lời mời")
    @PostMapping("/roster/consent/{token}/decline")
    public ResponseEntity<ConsentView> decline(HttpServletRequest http, @PathVariable @Size(max = 100) String token) {
        throttle(http);
        return noStore(consent.decline(token));
    }

    @Operation(summary = "Gia sư rút khỏi danh sách: hồ sơ ẩn ngay")
    @PostMapping("/roster/consent/{token}/withdraw")
    public ResponseEntity<ConsentView> withdraw(HttpServletRequest http, @PathVariable @Size(max = 100) String token) {
        throttle(http);
        return noStore(consent.withdraw(token));
    }

    @Operation(summary = "Gửi lời nhắn cho trung tâm đại diện gia sư (miễn phí). Không lộ liên hệ gia sư")
    @PostMapping("/tutors/{slug}/contact-centre")
    public ResponseEntity<ContactResult> contactCentre(HttpServletRequest http, @PathVariable @Size(max = 80) String slug,
                                                       @Valid @RequestBody ContactCentre body) {
        if (body.website() != null && !body.website().isBlank()) return ResponseEntity.ok(new ContactResult(true)); // honeypot
        String ip = ips.resolve(http);
        if (!limiter.tryAcquirePublicIntake(ip, "talent-roster-contact") || !limiter.tryAcquireKeyed(ip, "tutor-contact:" + slug)) {
            throw new RateLimitedException("Too many messages. Please try again later.");
        }
        bots.verify(body.botToken(), "talent_roster_contact", RequestOrigin.hostname(http), ip);
        contact.send(slug, body);
        return ResponseEntity.ok(new ContactResult(true));
    }

    /** Chặn dò token hàng loạt; token 256-bit nên dò vẫn vô vọng. */
    private void throttle(HttpServletRequest http) {
        if (!limiter.tryAcquireVerification(ips.resolve(http), "talent-roster-token")) {
            throw new RateLimitedException("Too many requests.");
        }
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
