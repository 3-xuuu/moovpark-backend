package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TalentClassRequests.Submit;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.OwnerView;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.PublicClass;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.PublicClassDetail;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.SubmitResult;
import com.moovpark.moovparkbackend.dto.response.TalentSitemapResponses.SitemapEntry;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import com.moovpark.moovparkbackend.services.talent.TalentClassOwnerService;
import com.moovpark.moovparkbackend.services.talent.TalentClassService;
import com.moovpark.moovparkbackend.services.talent.TalentClassService.Filters;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Bảng tin lớp phụ huynh đăng công khai + trang quản lý của phụ huynh (docs/TALENT_PLAN.md Phase 2c). Toàn bộ ẩn danh:
 * không tài khoản; token trong link email là quyền của phụ huynh trên đúng một lớp.
 *
 * <p>Bảng tin / chi tiết KHÔNG BAO GIỜ trả tên, SĐT, email phụ huynh hay địa chỉ chính xác. Gửi lớp qua cùng cổng chống bot
 * như yêu cầu gửi trung tâm (Turnstile + honeypot + hạn mức theo IP), thêm hạn mức số lớp mở của một email.</p>
 */
@RestController
@RequestMapping("/api/public/talent/classes")
@RequiredArgsConstructor
@Validated
@Tag(name = "Talent Classes (public)", description = "Lớp phụ huynh đăng công khai")
public class PublicTalentClassController {

    private final TalentClassService classes;
    private final TalentClassOwnerService owner;
    private final LeadIntakeRateLimiter limiter;
    private final BotVerificationService bots;
    private final ClientIpResolver ips;

    @Operation(summary = "Bảng tin lớp đang mở, lọc theo môn / khối / khu vực / online / học phí")
    @GetMapping
    public Page<PublicClass> board(
            @RequestParam(required = false) @Size(max = 60) String subject,
            @RequestParam(required = false) @Size(max = 30) String grade,
            @RequestParam(required = false) @Size(max = 120) String province,
            @RequestParam(required = false) @Size(max = 120) String district,
            @RequestParam(required = false) Boolean online,
            @RequestParam(required = false) @Min(0) Integer feeMin,
            @RequestParam(required = false) @Min(0) Integer feeMax,
            @RequestParam(required = false) SalaryUnit feeUnit,
            @RequestParam(required = false) @Size(max = 10) String feeCurrency,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page) {
        return classes.board(new Filters(subject, grade, province, district, online, feeMin, feeMax, feeUnit, feeCurrency), page);
    }

    @Operation(summary = "Slug lớp đang công khai cho sitemap.xml (tối đa 2000, chỉ slug + giờ đăng)")
    @GetMapping("/slugs")
    public List<SitemapEntry> slugs() {
        return classes.sitemapEntries();
    }

    @GetMapping("/{ref}")
    public PublicClassDetail detail(@PathVariable @Size(max = 200) String ref) {
        return classes.detail(ref);
    }

    @Operation(summary = "Phụ huynh đăng lớp (không cần tài khoản). Sạch → lên bảng tin ngay; bị gắn cờ → chờ duyệt")
    @PostMapping
    public SubmitResult submit(HttpServletRequest http, @Valid @RequestBody Submit body) {
        if (body.website() != null && !body.website().isBlank()) return new SubmitResult(true, null, null, null);
        String ip = ips.resolve(http);
        if (!limiter.tryAcquirePublicIntake(ip, "talent-class-submit")) throw new RateLimitedException("Too many submissions.");
        bots.verify(body.botToken(), "talent_class_submit", RequestOrigin.hostname(http), ip);
        if (!limiter.tryAcquireTenantTotal("talent-class-submit")) throw new RateLimitedException("Too many submissions.");
        return classes.submit(body);
    }

    // ───────────────────────── phụ huynh quản lý lớp (token trong link email) ─────────────────────────

    @GetMapping("/respond/{token}")
    public ResponseEntity<OwnerView> view(HttpServletRequest http, @PathVariable @Size(max = 100) String token) {
        throttle(http);
        return noStore(owner.view(token));
    }

    @Operation(summary = "Chọn người này: lớp thành FILLED, liên hệ phụ huynh gửi cho đúng người đó")
    @PostMapping("/respond/{token}/takes/{takeId}/choose")
    public ResponseEntity<OwnerView> choose(HttpServletRequest http, @PathVariable @Size(max = 100) String token,
                                            @PathVariable Integer takeId) {
        throttle(http);
        return noStore(owner.choose(token, takeId));
    }

    @PostMapping("/respond/{token}/takes/{takeId}/decline")
    public ResponseEntity<OwnerView> decline(HttpServletRequest http, @PathVariable @Size(max = 100) String token,
                                             @PathVariable Integer takeId) {
        throttle(http);
        return noStore(owner.decline(token, takeId));
    }

    @Operation(summary = "Phụ huynh sửa lớp đang mở (không đổi môn); nội dung đã sửa chạy lại bộ lọc rủi ro")
    @PostMapping("/respond/{token}/update")
    public ResponseEntity<OwnerView> update(HttpServletRequest http, @PathVariable @Size(max = 100) String token,
                                            @Valid @RequestBody com.moovpark.moovparkbackend.dto.request.TalentClassRequests.Update body) {
        throttle(http);
        return noStore(owner.update(token, body));
    }

    @PostMapping("/respond/{token}/close")
    public ResponseEntity<OwnerView> close(HttpServletRequest http, @PathVariable @Size(max = 100) String token) {
        throttle(http);
        return noStore(owner.close(token));
    }

    @Operation(summary = "Xoá lớp và dữ liệu của phụ huynh")
    @PostMapping("/respond/{token}/erase")
    public ResponseEntity<Map<String, Boolean>> erase(HttpServletRequest http, @PathVariable @Size(max = 100) String token) {
        throttle(http);
        owner.erase(token);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("success", true));
    }

    /** Rộng hơn form (một nhà có thể mở trang nhiều lần) nhưng chặn dò token hàng loạt; token 256-bit nên dò vẫn vô vọng. */
    private void throttle(HttpServletRequest http) {
        if (!limiter.tryAcquireVerification(ips.resolve(http), "talent-class-token")) {
            throw new RateLimitedException("Too many requests.");
        }
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
