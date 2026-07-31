package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PartnerAffiliateResponses.MyAffiliateDashboard;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateDashboardBuilder;
import com.moovpark.moovparkbackend.utils.AffiliateAuthI18n;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Dashboard + hồ sơ cho affiliate tự đăng ký (KOL) — moovpark.com/affiliate.
 *
 * <p><b>WHY principal là {@link UserDetails} chứ không phải {@code User}?</b>
 * KOL không có row trong bảng {@code users}. affiliateUserDetailsService dựng
 * một {@code org.springframework.security.core.userdetails.User} tạm với
 * username = email, nên chỉ lấy được email từ principal rồi tra ngược
 * affiliate_accounts.</p>
 *
 * <p>Toàn bộ endpoint dưới {@code /api/affiliate/**} đã bị chặn
 * {@code hasRole("AFFILIATE")} ở SecurityConfig#affiliateSecurityFilterChain,
 * và affiliateUserDetailsService chỉ cấp UserDetails cho account ACTIVE — nên
 * account PENDING/SUSPENDED không bao giờ tới được đây.</p>
 */
@RestController
@RequestMapping("/api/affiliate")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Affiliate - Self", description = "Dashboard đối tác giới thiệu (KOL)")
public class AffiliateSelfController {

    private final AffiliateAccountRepository accountRepository;
    private final AffiliateDashboardBuilder dashboardBuilder;
    private final PasswordEncoder passwordEncoder;

    @Operation(summary = "Dashboard của chính KOL đang đăng nhập")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    public ResponseEntity<MyAffiliateDashboard> me(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam(defaultValue = "30") int clickDays) {
        return ResponseEntity.ok(dashboardBuilder.build(resolveSelf(principal), clickDays));
    }

    @Operation(summary = "Cập nhật hồ sơ nhận chi (tên hiển thị, SĐT, ngân hàng, MST)")
    @PatchMapping("/me")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateProfile(
            @AuthenticationPrincipal UserDetails principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        AffiliateAccount account = resolveSelf(principal);

        if (request.displayName() != null) account.setDisplayName(request.displayName());
        if (request.phone() != null) account.setPhone(request.phone());
        if (request.bankInfo() != null) account.setBankInfo(request.bankInfo());
        if (request.taxId() != null) account.setTaxId(request.taxId());
        if (request.channelUrl() != null) account.setChannelUrl(request.channelUrl());
        // KHÔNG cho tự sửa: email (username đăng nhập), code (mã đã phát ra ngoài),
        // status (chỉ admin duyệt/khoá) — sửa được sẽ vỡ đăng nhập hoặc tự mở khoá.
        accountRepository.save(account);

        log.info("Affiliate self-updated profile: id={}", account.getId());
        return ResponseEntity.ok(Map.of("success", true));
    }

    @Operation(summary = "Đổi mật khẩu")
    @PostMapping("/me/change-password")
    @Transactional
    public ResponseEntity<Map<String, Object>> changePassword(
            @AuthenticationPrincipal UserDetails principal,
            @Valid @RequestBody ChangePasswordRequest request,
            @RequestParam(required = false) String lang) {
        AffiliateAccount account = resolveSelf(principal);

        // Bắt buộc xác nhận mật khẩu cũ — token bị lộ không đủ để chiếm vĩnh viễn
        // tài khoản (kẻ tấn công vẫn phải biết mật khẩu hiện tại để đổi).
        if (account.getPassword() == null
                || !passwordEncoder.matches(request.currentPassword(), account.getPassword())) {
            throw new BusinessException(AffiliateAuthI18n.t(
                    LocalizationHelper.resolveLangCode(lang), AffiliateAuthI18n.Key.ERR_CURRENT_PASSWORD_WRONG));
        }
        account.setPassword(passwordEncoder.encode(request.newPassword()));
        accountRepository.save(account);

        log.info("Affiliate changed password: id={}", account.getId());
        return ResponseEntity.ok(Map.of("success", true));
    }

    private AffiliateAccount resolveSelf(UserDetails principal) {
        if (principal == null) {
            throw new ResourceNotFoundException("Không xác định được tài khoản đang đăng nhập.");
        }
        return accountRepository.findByEmailIgnoreCase(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản affiliate."));
    }

    public record UpdateProfileRequest(
            @Size(max = 255) String displayName,
            @Size(max = 15) String phone,
            String bankInfo,
            @Size(max = 20) String taxId,
            @Size(max = 500) String channelUrl
    ) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100, message = "Mật khẩu mới tối thiểu 8 ký tự") String newPassword
    ) {}
}
