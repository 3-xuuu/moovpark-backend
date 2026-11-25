package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateClickDailyRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateAccountRegisteredEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateWithholding;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

/**
 * Public affiliate click tracking — người click link giới thiệu CHƯA đăng
 * nhập, endpoint phải permitAll (xem Endpoints.PUBLIC_POST_ENDPOINTS).
 *
 * Click: giới hạn rộng theo IP (60/10 phút) chỉ để chặn bơm số click. Bot bơm số
 * không tạo ra tiền (chỉ affiliate_commissions từ invoice PAID thật mới sinh hoa
 * hồng). Register: giới hạn theo IP như các form public khác (TC-J-243).
 * Chưa có Turnstile vì form FE chưa gửi botToken — xem báo cáo TC-J-243.
 */
@RestController
@RequestMapping("/api/public/affiliate")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Public Affiliate", description = "Click tracking công khai cho link giới thiệu")
public class PublicAffiliateController {

    private static final Set<String> ALLOWED_LANDINGS =
            Set.of("home", "professional", "licensing", "franchise");

    private final AffiliateAccountRepository accountRepository;
    private final AffiliateClickDailyRepository clickRepository;
    /** Chỉ để sinh mã không đụng namespace promo — xem generateUniqueCode(). */
    private final com.moovpark.moovparkbackend.repositories.PromoCodeRepository promoCodeRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final LeadIntakeRateLimiter rateLimiter;
    private final ClientIpResolver ipResolver;

    /**
     * Log 1 click. KHÔNG validate mã tồn tại/active trước khi đếm — mã sai chỉ
     * tạo ra 1 dòng click vô hại (không referral nào tạo ra vì attribute() ở
     * PartnerServiceImpl.register() tự validate lại từ đầu, độc lập với bước này).
     */
    @Operation(summary = "[PUBLIC] Ghi nhận 1 click link giới thiệu")
    @PostMapping("/clicks")
    public ResponseEntity<Map<String, Object>> recordClick(HttpServletRequest http,
                                                            @Valid @RequestBody ClickRequest request) {
        if (!rateLimiter.tryAcquireAffiliateClick(ipResolver.resolve(http))) {
            throw new RateLimitedException("Too many requests. Please try again later.");
        }
        String code = request.code().trim().toUpperCase();
        String landing = ALLOWED_LANDINGS.contains(request.landing()) ? request.landing() : "home";

        // Chỉ đếm neu code THỰC SỰ tồn tại — tránh phình bảng vì gõ nhầm/scan URL rác.
        if (!accountRepository.existsByCode(code)) {
            return ResponseEntity.ok(Map.of("success", false));
        }
        clickRepository.incrementClick(code, landing, LocalDate.now());
        return ResponseEntity.ok(Map.of("success", true));
    }

    public record ClickRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9]{1,12}$") String code,
            @NotBlank String landing
    ) {}

    /**
     * KOL/cộng tác viên tự nộp hồ sơ làm đối tác giới thiệu.
     *
     * <p>Tạo account <b>PENDING</b> — chưa đăng nhập được, chưa gắn được khách,
     * chưa ăn hoa hồng (AffiliateAccount.isActive() chỉ nhận 'ACTIVE'). Mã giới
     * thiệu sinh sẵn ngay nhưng vô hại cho tới khi admin duyệt.</p>
     *
     * <p><b>WHY trả generic response khi email đã tồn tại?</b> Không tiết lộ
     * email nào đã đăng ký (chống dò tài khoản) — mirror
     * PortalAuthController.forgotPassword.</p>
     */
    @Operation(summary = "[PUBLIC] KOL nộp hồ sơ làm đối tác giới thiệu (chờ admin duyệt)")
    @PostMapping("/register")
    @Transactional
    public ResponseEntity<Map<String, Object>> register(HttpServletRequest http,
                                                        @Valid @RequestBody RegisterRequest request) {
        // Per-IP cap: every accepted registration creates a PENDING account and mails the admin queue.
        if (!rateLimiter.tryAcquirePublicIntake(ipResolver.resolve(http), "affiliate_register")) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        String email = request.email().trim().toLowerCase();

        // Email trùng → trả 200 giả vờ thành công, KHÔNG tạo row thứ 2 (email là
        // username đăng nhập, trùng sẽ làm affiliateUserDetailsService mơ hồ).
        if (accountRepository.findByEmailIgnoreCase(email).isPresent()) {
            log.info("Affiliate self-register: email already exists, silently ignored email={}", email);
            return ResponseEntity.ok(Map.of("success", true));
        }

        AffiliateEntityKind entityKind = request.entityKind() != null
                ? request.entityKind() : AffiliateEntityKind.INDIVIDUAL;

        AffiliateAccount account = AffiliateAccount.builder()
                .referrerType(AffiliateReferrerType.STANDALONE)
                .referrerRefId(null)
                .entityKind(entityKind)
                // Đặt mức khấu trừ NGAY từ lúc nộp hồ sơ. Trước đây đường này bỏ
                // trống, và lúc lập phiếu chi thì "bỏ trống" bị hiểu thành 0% —
                // KOL cá nhân được chuyển nguyên số gộp, MoovPark không khấu trừ
                // đồng thuế TNCN nào. Xem AffiliateWithholding.
                // Form tự đăng ký chưa hỏi quốc gia → mặc định theo quy định trong
                // nước. Người duyệt hồ sơ phải đối chiếu lại: nếu là đối tác nước
                // ngoài thì mức này sai và phải đặt lại tay.
                .withholdingPercent(AffiliateWithholding.defaultPercentFor(entityKind, null))
                .code(generateUniqueCode())
                .displayName(request.fullName().trim())
                .email(email)
                .phone(request.phone())
                .channelUrl(request.channelUrl())
                .audienceNote(request.audienceNote())
                .status("PENDING")
                .createdAt(LocalDateTime.now())
                .build();
        accountRepository.save(account);
        // Bao SYSTEM_ADMIN co ho so KOL moi cho duyet — truoc day im lang hoan
        // toan, chi phat hien khi admin tinh co mo trang Accounts (mirror
        // AffiliateEmailListener.onCommissionAccrued da vá cùng bệnh này).
        eventPublisher.publishEvent(new AffiliateAccountRegisteredEvent(account.getId()));

        log.info("Affiliate self-registration submitted: id={}, email={}", account.getId(), email);
        return ResponseEntity.ok(Map.of("success", true));
    }

    public record RegisterRequest(
            /** Tư cách pháp lý KOL tự khai — mặc định INDIVIDUAL, sửa được sau khi đăng nhập. */
            AffiliateEntityKind entityKind,
            @NotBlank @Size(max = 255) String fullName,
            @NotBlank @Email @Size(max = 100) String email,
            @Size(max = 15) String phone,
            @Size(max = 500) String channelUrl,
            @Size(max = 500) String audienceNote
    ) {}

    /**
     * Mirror AdminAffiliateController.generateUniqueCode — UUID hex, uppercase,
     * retry on collision, tránh trùng cả promo_codes (mã affiliate được ưu tiên ở
     * checkout nên trùng sẽ âm thầm vô hiệu hoá mã khuyến mãi cùng tên).
     */
    private String generateUniqueCode() {
        for (int i = 0; i < 10; i++) {
            String candidate = java.util.UUID.randomUUID().toString().replace("-", "")
                    .substring(0, 8).toUpperCase();
            if (!accountRepository.existsByCode(candidate) && !promoCodeRepository.existsByCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Failed to generate a unique affiliate code after 10 retries.");
    }
}
