package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AdminAffiliateRequests.UploadDocumentRequest;
import com.moovpark.moovparkbackend.dto.response.AdminAffiliateResponses.AffiliateDocumentView;
import com.moovpark.moovparkbackend.dto.response.PartnerAffiliateResponses.MyAffiliateDashboard;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateDocument;
import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import com.moovpark.moovparkbackend.models.enums.AffiliateKycStatus;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateDocumentRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateDashboardBuilder;
import com.moovpark.moovparkbackend.utils.AffiliateAuthI18n;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
    private final AffiliateDocumentRepository documentRepository;
    private final AffiliateDashboardBuilder dashboardBuilder;
    private final PasswordEncoder passwordEncoder;
    private final FileService fileService;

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

        if (request.entityKind() != null) account.setEntityKind(request.entityKind());
        if (request.displayName() != null) account.setDisplayName(request.displayName());
        if (request.phone() != null) account.setPhone(request.phone());
        if (request.taxId() != null) account.setTaxId(request.taxId());
        if (request.channelUrl() != null) account.setChannelUrl(request.channelUrl());

        if (request.addressLine() != null) account.setAddressLine(request.addressLine());
        if (request.ward() != null) account.setWard(request.ward());
        if (request.district() != null) account.setDistrict(request.district());
        if (request.province() != null) account.setProvince(request.province());
        if (request.countryCode() != null) account.setCountryCode(request.countryCode());
        if (request.postalCode() != null) account.setPostalCode(request.postalCode());

        if (request.idNumber() != null) account.setIdNumber(request.idNumber());
        if (request.idIssuedDate() != null) account.setIdIssuedDate(request.idIssuedDate());
        if (request.idIssuedPlace() != null) account.setIdIssuedPlace(request.idIssuedPlace());
        if (request.dateOfBirth() != null) account.setDateOfBirth(request.dateOfBirth());

        if (request.legalName() != null) account.setLegalName(request.legalName());
        if (request.businessRegNo() != null) account.setBusinessRegNo(request.businessRegNo());
        if (request.repName() != null) account.setRepName(request.repName());
        if (request.repTitle() != null) account.setRepTitle(request.repTitle());

        if (request.bankName() != null) account.setBankName(request.bankName());
        if (request.bankAccountNo() != null) account.setBankAccountNo(request.bankAccountNo());
        if (request.bankAccountHolder() != null) account.setBankAccountHolder(request.bankAccountHolder());
        if (request.bankBranch() != null) account.setBankBranch(request.bankBranch());
        if (request.swiftCode() != null) account.setSwiftCode(request.swiftCode());
        // KHÔNG cho tự sửa: email (username đăng nhập), code (mã đã phát ra ngoài),
        // status/kycStatus/withholdingPercent (chỉ admin quyết định) — sửa được sẽ
        // vỡ đăng nhập, tự mở khoá, hoặc tự đổi mức thuế khấu trừ của chính mình.
        accountRepository.save(account);

        log.info("Affiliate self-updated profile: id={}", account.getId());
        return ResponseEntity.ok(Map.of("success", true));
    }

    @Operation(summary = "List chứng từ hồ sơ của chính mình")
    @GetMapping("/me/documents")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliateDocumentView>> myDocuments(@AuthenticationPrincipal UserDetails principal) {
        AffiliateAccount account = resolveSelf(principal);
        return ResponseEntity.ok(documentRepository.findAllByAffiliateIdOrderByUploadedAtDesc(account.getId())
                .stream().map(AffiliateDocumentView::of).toList());
    }

    /**
     * Upload file chứng từ KYC (ảnh CCCD/PDF ĐKKD...) rồi trả URL — dùng riêng
     * cho affiliate thay vì {@code /api/upload/**} chung, vì endpoint đó nằm
     * trong AUTHENTICATED_ROUTES validate bằng UserDetailsService của bảng
     * {@code users}; KOL không có row ở đó nên request luôn 401 rồi bị FE
     * redirect nhầm sang trang login admin.
     */
    @Operation(summary = "Upload file chứng từ KYC (ảnh hoặc PDF)")
    @PostMapping(value = "/me/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadFile(
            @AuthenticationPrincipal UserDetails principal,
            @RequestPart("file") MultipartFile file) {
        resolveSelf(principal);
        String contentType = file.getContentType();
        String url = "application/pdf".equals(contentType)
                ? fileService.saveDocumentFile(file, "affiliate", 20 * 1024 * 1024)
                : fileService.saveImageFile(file, "affiliate", 10 * 1024 * 1024);
        return ResponseEntity.ok(Map.of("url", url));
    }

    /**
     * Nộp 1 chứng từ hồ sơ (CCCD, ĐKKD, xác nhận ngân hàng...) — file đã lên
     * storage trước qua endpoint upload chung, đây chỉ lưu URL. Nộp chứng từ
     * đầu tiên tự chuyển kycStatus NONE → SUBMITTED để admin biết có hồ sơ chờ
     * xem, KHÔNG tự động VERIFIED (vẫn phải admin duyệt tay).
     */
    @Operation(summary = "Nộp 1 chứng từ hồ sơ (CCCD/ĐKKD/xác nhận ngân hàng...)")
    @PostMapping("/me/documents")
    @Transactional
    public ResponseEntity<AffiliateDocumentView> uploadDocument(
            @AuthenticationPrincipal UserDetails principal,
            @Valid @RequestBody UploadDocumentRequest request) {
        AffiliateAccount account = resolveSelf(principal);

        AffiliateDocument doc = AffiliateDocument.builder()
                .affiliateId(account.getId())
                .docType(request.docType())
                .fileUrl(request.fileUrl())
                .uploadedAt(LocalDateTime.now())
                .build();
        documentRepository.save(doc);

        if (account.getKycStatus() == AffiliateKycStatus.NONE) {
            account.setKycStatus(AffiliateKycStatus.SUBMITTED);
            accountRepository.save(account);
        }

        log.info("Affiliate self-uploaded document: affiliateId={}, docType={}", account.getId(), request.docType());
        return ResponseEntity.ok(AffiliateDocumentView.of(doc));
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
            throw new ResourceNotFoundException("Could not identify the signed-in account.");
        }
        return accountRepository.findByEmailIgnoreCase(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found."));
    }

    public record UpdateProfileRequest(
            AffiliateEntityKind entityKind,
            @Size(max = 255) String displayName,
            @Pattern(regexp = "^[0-9+\\-\\s]{8,15}$", message = "Invalid phone number") String phone,
            @Pattern(regexp = "^[A-Za-z0-9\\-]{5,20}$", message = "Invalid tax ID") String taxId,
            @Size(max = 500) String channelUrl,

            @Size(max = 255) String addressLine,
            @Size(max = 100) String ward,
            @Size(max = 100) String district,
            @Size(max = 100) String province,
            @Pattern(regexp = "^[A-Za-z]{2}$", message = "Country code must be 2 characters") String countryCode,
            @Size(max = 20) String postalCode,

            @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "Invalid ID card/passport number") String idNumber,
            @Past(message = "Issue date must be in the past") LocalDate idIssuedDate,
            @Size(max = 255) String idIssuedPlace,
            @Past(message = "Date of birth must be in the past") LocalDate dateOfBirth,

            @Size(max = 255) String legalName,
            @Pattern(regexp = "^[A-Za-z0-9\\-]{5,20}$", message = "Invalid business registration number") String businessRegNo,
            @Size(max = 255) String repName,
            @Size(max = 100) String repTitle,

            @Size(max = 255) String bankName,
            @Pattern(regexp = "^[0-9]{6,20}$", message = "Account number must contain digits only") String bankAccountNo,
            @Size(max = 255) String bankAccountHolder,
            @Size(max = 255) String bankBranch,
            @Pattern(regexp = "^[A-Z0-9]{8}([A-Z0-9]{3})?$", message = "Invalid SWIFT/BIC (8 or 11 characters)") String swiftCode
    ) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100, message = "New password must be at least 8 characters") String newPassword
    ) {}
}
