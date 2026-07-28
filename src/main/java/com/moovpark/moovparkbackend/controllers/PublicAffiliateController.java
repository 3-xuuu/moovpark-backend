package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateClickDailyRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

/**
 * Public affiliate click tracking — người click link giới thiệu CHƯA đăng
 * nhập, endpoint phải permitAll (xem Endpoints.PUBLIC_POST_ENDPOINTS).
 *
 * WHY không rate-limit như PublicLeadController?
 * -> Click count chỉ là vanity metric hiển thị cho đối tác — bot bơm số không
 *    tạo ra tiền (chỉ affiliate_commissions từ invoice PAID thật mới sinh hoa
 *    hồng). Rủi ro thấp hơn hẳn lead intake nên chưa cần rate limiter riêng.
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

    /**
     * Log 1 click. KHÔNG validate mã tồn tại/active trước khi đếm — mã sai chỉ
     * tạo ra 1 dòng click vô hại (không referral nào tạo ra vì attribute() ở
     * PartnerServiceImpl.register() tự validate lại từ đầu, độc lập với bước này).
     */
    @Operation(summary = "[PUBLIC] Ghi nhận 1 click link giới thiệu")
    @PostMapping("/clicks")
    public ResponseEntity<Map<String, Object>> recordClick(@Valid @RequestBody ClickRequest request) {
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
}
