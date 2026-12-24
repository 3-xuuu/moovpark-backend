package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.AdminAffiliateRequests.*;
import com.moovpark.moovparkbackend.dto.response.AdminAffiliateResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliateDocument;
import com.moovpark.moovparkbackend.models.AffiliatePayout;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.AffiliateRule;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.models.enums.AffiliateEntityKind;
import com.moovpark.moovparkbackend.models.enums.AffiliateKycStatus;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateDocumentRepository;
import com.moovpark.moovparkbackend.repositories.AffiliatePayoutRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateRuleRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateAccountDecidedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateCommissionApprovedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliatePayoutPaidEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateWithholding;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AdminAffiliateController — quản trị chương trình affiliate cho SYSTEM_ADMIN.
 *
 * WHY gộp 4 sub-resource (rules/accounts/commissions/payouts) vào 1 controller?
 * -> Cùng 1 module nghiệp vụ "Affiliate", 4 tab trên FE cùng 1 trang. Mirror
 *    AdminPricingController (plans + pricing trong 1 class). Tách controller
 *    riêng khi 1 sub-resource phình to đủ để đứng độc lập (chưa xảy ra ở đây).
 */
@RestController
@RequestMapping("/api/admin/affiliate")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Affiliate", description = "Manage affiliate program (SYSTEM_ADMIN only)")
public class AdminAffiliateController {

    /** Ngưỡng chi trả tối thiểu mỗi kỳ theo hợp đồng Affiliate. */
    static final long MIN_PAYOUT_VND = 500_000L;

    private static final int CODE_LENGTH = 8;
    private static final int MAX_CODE_RETRIES = 10;
    /** 14 ký tự ngẫu nhiên: mật khẩu tạm không được đoán ra trong thời gian chờ người dùng đổi. */
    private static final int TEMP_PASSWORD_LENGTH = 14;

    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final AffiliateRuleRepository ruleRepository;
    private final AffiliateAccountRepository accountRepository;
    private final AffiliateReferralRepository referralRepository;
    private final AffiliateCommissionRepository commissionRepository;
    private final AffiliatePayoutRepository payoutRepository;
    private final AffiliateDocumentRepository documentRepository;
    private final InvoiceSubscriptionRepository invoiceRepository;
    /** Chỉ để sinh mã không đụng namespace promo — xem generateUniqueCode(). */
    private final com.moovpark.moovparkbackend.repositories.PromoCodeRepository promoCodeRepository;
    private final AffiliateService affiliateService;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.InvestmentRepository investmentRepository;
    private final com.moovpark.moovparkbackend.services.affiliate.AffiliateDiagnosticService diagnosticService;
    private final ApplicationEventPublisher eventPublisher;
    private final com.moovpark.moovparkbackend.services.PasswordGeneratorService passwordGenerator;

    // ===================================================
    // RULES — tỷ lệ % hoa hồng, APPEND-ONLY (mirror AdminPricingController)
    // ===================================================

    @Operation(summary = "List all affiliate rules (newest first)")
    @GetMapping("/rules")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliateRuleView>> listRules() {
        LocalDateTime now = LocalDateTime.now();
        List<AffiliateRuleView> result = ruleRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(r -> AffiliateRuleView.of(r, now))
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * Tạo rule mới. Mặc định auto-đóng rule cũ CÙNG productLine đang active
     * (validTo=validFrom mới) — đảm bảo tại 1 thời điểm chỉ có tối đa 1 rule
     * active/productLine, tránh findActiveRule trả về nondeterministic.
     */
    @Operation(summary = "Create new affiliate rule (append-only). Auto-closes current active by default.")
    @PostMapping("/rules")
    @Transactional
    public ResponseEntity<AffiliateRuleView> createRule(
            @Valid @RequestBody CreateRuleRequest request,
            @AuthenticationPrincipal User user) {
        // Hợp đồng Affiliate: chỉ trả 1 lần cho gói Moov OS của khách mới, không chia royalty (chốt 24/12/2026).
        if (request.productLine() != AffiliateProductLine.SAAS_PROFESSIONAL) {
            throw new BusinessException("AFFILIATE_ROYALTY_COMMISSION_CLOSED",
                    "Affiliates are paid once on a new customer's Moov OS plan. Royalty commissions are no longer offered.");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime validFrom = request.validFrom() != null ? request.validFrom() : now;
        if (request.validTo() != null && !request.validTo().isAfter(validFrom)) {
            throw new BusinessException("validTo must be after validFrom.");
        }

        if (request.effectiveAutoClose()) {
            ruleRepository.findActiveRule(request.productLine(), validFrom).ifPresent(old -> {
                old.setValidTo(validFrom);
                ruleRepository.save(old);
                log.info("Closed previous affiliate rule: id={}, productLine={}, validTo={}",
                        old.getId(), request.productLine(), validFrom);
            });
        }

        AffiliateRule rule = AffiliateRule.builder()
                .productLine(request.productLine())
                .commissionPercent(request.commissionPercent())
                .recurringMonths(request.recurringMonths())
                .validFrom(validFrom)
                .validTo(request.validTo())
                .isActive(true)
                .note(request.note())
                .createdByUserId(user != null ? user.getId() : null)
                .createdAt(now)
                .build();
        ruleRepository.save(rule);
        log.info("Affiliate rule created: id={}, productLine={}, percent={}%",
                rule.getId(), request.productLine(), request.commissionPercent());
        return ResponseEntity.ok(AffiliateRuleView.of(rule, now));
    }

    /**
     * Soft-retire 1 rule (validTo=now). KHÔNG cho DELETE — commission đã ghi
     * snapshot commissionPercent riêng, xoá rule không ảnh hưởng lịch sử,
     * nhưng giữ lại để audit "tỷ lệ này áp dụng trong khoảng nào".
     */
    @Operation(summary = "Expire an affiliate rule (soft retire — sets validTo=now)")
    @PostMapping("/rules/{id}/expire")
    @Transactional
    public ResponseEntity<AffiliateRuleView> expireRule(@PathVariable Long id) {
        AffiliateRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found: " + id));
        LocalDateTime now = LocalDateTime.now();
        if (rule.getValidTo() != null && !rule.getValidTo().isAfter(now)) {
            throw new BusinessException("Rule expired on " + rule.getValidTo());
        }
        rule.setValidTo(now);
        ruleRepository.save(rule);
        log.info("Affiliate rule expired: id={}", id);
        return ResponseEntity.ok(AffiliateRuleView.of(rule, now));
    }

    // ===================================================
    // ACCOUNTS — đối tác giới thiệu
    // ===================================================

    @Operation(summary = "List all affiliate accounts (newest first)")
    @GetMapping("/accounts")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliateAccountView>> listAccounts() {
        // Số lượt đã giảm giá theo mã — 1 query GROUP BY cho cả trang, không phải
        // 1 query/account (danh sách đối tác sẽ dài dần theo thời gian).
        Map<String, Long> discountUsesByCode = invoiceRepository.countPaidAffiliateDiscountUsesGrouped()
                .stream().collect(java.util.stream.Collectors.toMap(
                        InvoiceSubscriptionRepository.AffiliateDiscountUsage::getCode,
                        InvoiceSubscriptionRepository.AffiliateDiscountUsage::getUses));

        List<AffiliateAccountView> result = accountRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(a -> AffiliateAccountView.of(a, discountUsesByCode.getOrDefault(a.getCode(), 0L)))
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * 4 hàng đợi đang chờ admin — nguồn cho badge trên tab của trang Affiliate.
     *
     * <p>WHY 1 endpoint riêng thay vì để FE đếm từ 4 list nó vốn đã gọi?
     * FE chỉ gọi list của tab ĐANG mở; badge phải hiện cả 4 con số ngay lúc vào
     * trang. 4 câu COUNT rẻ hơn hẳn 4 lần load toàn bộ danh sách.</p>
     */
    @Operation(summary = "Đếm việc đang chờ xử lý (badge 4 tab)")
    @GetMapping("/pending-counts")
    @Transactional(readOnly = true)
    public ResponseEntity<AffiliatePendingCounts> pendingCounts() {
        return ResponseEntity.ok(new AffiliatePendingCounts(
                accountRepository.countByStatus("PENDING"),
                accountRepository.countByKycStatus(AffiliateKycStatus.SUBMITTED),
                commissionRepository.countByStatus(AffiliateCommissionStatus.HOLD),
                payoutRepository.countByStatus("DRAFT")
        ));
    }

    @Operation(summary = "Create affiliate account — code auto-generated")
    @PostMapping("/accounts")
    @Transactional
    public ResponseEntity<AffiliateAccountView> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        AffiliateEntityKind entityKind = request.entityKind() != null ? request.entityKind() : AffiliateEntityKind.INDIVIDUAL;
        AffiliateAccount account = AffiliateAccount.builder()
                .referrerType(request.referrerType())
                .referrerRefId(request.referrerRefId())
                .entityKind(entityKind)
                .code(request.code() != null && !request.code().isBlank()
                        ? claimVanityCode(request.code()) : generateUniqueCode())
                .displayName(request.displayName())
                .email(request.email())
                .phone(request.phone())
                .taxId(request.taxId())
                .addressLine(request.addressLine())
                .ward(request.ward())
                .district(request.district())
                .province(request.province())
                .countryCode(request.countryCode())
                .postalCode(request.postalCode())
                .idNumber(request.idNumber())
                .idIssuedDate(request.idIssuedDate())
                .idIssuedPlace(request.idIssuedPlace())
                .dateOfBirth(request.dateOfBirth())
                .legalName(request.legalName())
                .businessRegNo(request.businessRegNo())
                .repName(request.repName())
                .repTitle(request.repTitle())
                .bankName(request.bankName())
                .bankAccountNo(request.bankAccountNo())
                .bankAccountHolder(request.bankAccountHolder())
                .bankBranch(request.bankBranch())
                .swiftCode(request.swiftCode())
                // Đối tác ngoài Việt Nam: defaultPercentFor trả null (không đoán mức
                // thuế xuyên biên giới) → phiếu chi sẽ bị chặn tới khi admin đặt tay.
                .withholdingPercent(request.withholdingPercent() != null
                        ? request.withholdingPercent()
                        : AffiliateWithholding.defaultPercentFor(entityKind, request.countryCode()))
                .customerDiscountPercent(request.customerDiscountPercent())
                .discountValidTo(request.discountValidTo())
                .discountMaxRedemptions(request.discountMaxRedemptions())
                .commissionPercentOverride(request.commissionPercentOverride())
                .status("ACTIVE")
                .kycStatus(AffiliateKycStatus.NONE)
                .createdAt(LocalDateTime.now())
                .build();
        accountRepository.save(account);
        log.info("Affiliate account created: id={}, code={}, referrerType={}, referrerRefId={}",
                account.getId(), account.getCode(), request.referrerType(), request.referrerRefId());
        return ResponseEntity.ok(AffiliateAccountView.of(account));
    }

    /**
     * Nhận mã tự đặt của admin — chuẩn hoá UPPERCASE rồi kiểm trùng ở CẢ 2
     * namespace. Xem javadoc của CreateAccountRequest#code để biết vì sao mã
     * trùng promo là lỗi câm nếu để lọt.
     */
    private String claimVanityCode(String raw) {
        String code = raw.trim().toUpperCase();
        if (accountRepository.existsByCode(code)) {
            throw new BusinessException("Code '" + code + "' is already used by another affiliate.");
        }
        if (promoCodeRepository.existsByCode(code)) {
            throw new BusinessException("Code '" + code + "' is currently a promo code. At checkout, "
                    + "affiliate codes take priority, so reusing it would disable that promo code. Choose another code.");
        }
        return code;
    }


    @Operation(summary = "Update affiliate account (PATCH — null = giữ nguyên)")
    @PatchMapping("/accounts/{id}")
    @Transactional
    public ResponseEntity<AffiliateAccountView> updateAccount(
            @PathVariable Long id, @Valid @RequestBody UpdateAccountRequest request) {
        AffiliateAccount account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + id));

        if (request.entityKind() != null) account.setEntityKind(request.entityKind());
        if (request.displayName() != null) account.setDisplayName(request.displayName());
        if (request.email() != null) account.setEmail(request.email());
        if (request.phone() != null) account.setPhone(request.phone());
        if (request.taxId() != null) account.setTaxId(request.taxId());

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
        if (request.withholdingPercent() != null) account.setWithholdingPercent(request.withholdingPercent());

        if (request.customerDiscountPercent() != null) account.setCustomerDiscountPercent(request.customerDiscountPercent());
        // Hạn giảm giá: cờ xoá thắng giá trị mới (gửi cả 2 = ý định "bỏ hạn").
        if (Boolean.TRUE.equals(request.clearDiscountValidTo())) {
            account.setDiscountValidTo(null);
        } else if (request.discountValidTo() != null) {
            account.setDiscountValidTo(request.discountValidTo());
        }
        // 0 tường minh = bỏ trần lượt (mirror quy ước của customerDiscountPercent).
        if (request.discountMaxRedemptions() != null) {
            account.setDiscountMaxRedemptions(request.discountMaxRedemptions() == 0
                    ? null : request.discountMaxRedemptions());
        }
        if (request.commissionPercentOverride() != null) {
            account.setCommissionPercentOverride(request.commissionPercentOverride());
        }
        if (request.status() != null) {
            if (!"ACTIVE".equals(request.status()) && !"SUSPENDED".equals(request.status())) {
                throw new BusinessException("status must be ACTIVE or SUSPENDED.");
            }
            account.setStatus(request.status());
        }
        accountRepository.save(account);
        log.info("Affiliate account updated: id={}, status={}", id, account.getStatus());
        return ResponseEntity.ok(AffiliateAccountView.of(account));
    }

    // ===================================================
    // KYC — thẩm định hồ sơ, chặn CHI TIỀN khi chưa VERIFIED (tách khỏi status
    // hoạt động — xem AffiliateKycStatus).
    // ===================================================

    @Operation(summary = "List chứng từ hồ sơ của 1 affiliate")
    @GetMapping("/accounts/{id}/documents")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliateDocumentView>> listDocuments(@PathVariable Long id) {
        return ResponseEntity.ok(documentRepository.findAllByAffiliateIdOrderByUploadedAtDesc(id).stream()
                .map(AffiliateDocumentView::of).toList());
    }

    /**
     * Duyệt/từ chối KYC. VERIFIED mở khoá {@code mark-paid}; REJECTED yêu cầu
     * KOL bổ sung/nộp lại — cả 2 KHÔNG đụng {@code status} (vẫn giới thiệu
     * khách + ăn hoa hồng bình thường trong lúc bổ sung hồ sơ).
     */
    @Operation(summary = "Duyệt/từ chối KYC — VERIFIED mở khoá payout, không đụng status hoạt động")
    @PatchMapping("/accounts/{id}/kyc")
    @Transactional
    public ResponseEntity<AffiliateAccountView> decideKyc(
            @PathVariable Long id, @Valid @RequestBody DecideKycRequest request,
            @AuthenticationPrincipal User user) {
        AffiliateAccount account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + id));
        if (request.status() != AffiliateKycStatus.VERIFIED && request.status() != AffiliateKycStatus.REJECTED) {
            throw new BusinessException("status must be VERIFIED or REJECTED.");
        }
        if (request.status() == AffiliateKycStatus.VERIFIED
                && !documentRepository.existsByAffiliateIdAndVerifiedAtIsNotNull(id)) {
            throw new BusinessException("No document has been approved yet — cannot set VERIFIED.");
        }
        account.setKycStatus(request.status());
        account.setRejectReason(request.status() == AffiliateKycStatus.REJECTED ? request.reason() : account.getRejectReason());
        accountRepository.save(account);
        log.info("Affiliate KYC decided: id={}, status={}, byUserId={}", id, request.status(),
                user != null ? user.getId() : null);
        return ResponseEntity.ok(AffiliateAccountView.of(account));
    }

    @Operation(summary = "Duyệt 1 chứng từ")
    @PatchMapping("/documents/{docId}/verify")
    @Transactional
    public ResponseEntity<AffiliateDocumentView> verifyDocument(
            @PathVariable Long docId, @AuthenticationPrincipal User user) {
        AffiliateDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docId));
        doc.setVerifiedAt(LocalDateTime.now());
        doc.setVerifiedByUserId(user != null ? user.getId() : null);
        doc.setRejectReason(null);
        documentRepository.save(doc);
        return ResponseEntity.ok(AffiliateDocumentView.of(doc));
    }

    @Operation(summary = "Từ chối 1 chứng từ — yêu cầu KOL nộp lại")
    @PatchMapping("/documents/{docId}/reject")
    @Transactional
    public ResponseEntity<AffiliateDocumentView> rejectDocument(
            @PathVariable Long docId, @Valid @RequestBody RejectDocumentRequest request) {
        AffiliateDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docId));
        doc.setVerifiedAt(null);
        doc.setVerifiedByUserId(null);
        doc.setRejectReason(request.reason());
        documentRepository.save(doc);
        return ResponseEntity.ok(AffiliateDocumentView.of(doc));
    }

    /**
     * Duyệt hồ sơ KOL tự đăng ký: PENDING → ACTIVE, sinh mật khẩu + gửi mail
     * kèm mã giới thiệu và link đăng nhập.
     *
     * <p><b>WHY sinh mật khẩu ở đây chứ không lúc đăng ký?</b> Hồ sơ chưa duyệt
     * chưa được phép đăng nhập. Sinh sớm rồi gửi mail sẽ tạo đường vòng qua bước
     * duyệt nếu affiliateUserDetailsService lỡ nới điều kiện status sau này.</p>
     */
    @Operation(summary = "Duyệt hồ sơ affiliate tự đăng ký (PENDING → ACTIVE)")
    @PostMapping("/accounts/{id}/approve")
    @Transactional
    public ResponseEntity<AffiliateAccountView> approveAccount(
            @PathVariable Long id, @AuthenticationPrincipal User user) {
        AffiliateAccount account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + id));
        if (!"PENDING".equals(account.getStatus())) {
            throw new BusinessException("Only PENDING applications can be approved (current: "
                    + account.getStatus() + ").");
        }
        if (account.getEmail() == null || account.getEmail().isBlank()) {
            throw new BusinessException("The application has no email — cannot grant login access.");
        }

        String rawPassword = passwordGenerator.generate(TEMP_PASSWORD_LENGTH);
        account.setPassword(passwordEncoder.encode(rawPassword));
        account.setStatus("ACTIVE");
        account.setApprovedAt(LocalDateTime.now());
        account.setApprovedByUserId(user != null ? user.getId() : null);
        account.setRejectReason(null);
        accountRepository.save(account);

        eventPublisher.publishEvent(new AffiliateAccountDecidedEvent(id, true, rawPassword));
        log.info("Affiliate account approved: id={}, code={}", id, account.getCode());
        return ResponseEntity.ok(AffiliateAccountView.of(account));
    }

    @Operation(summary = "Từ chối hồ sơ affiliate tự đăng ký (PENDING → REJECTED)")
    @PostMapping("/accounts/{id}/reject")
    @Transactional
    public ResponseEntity<AffiliateAccountView> rejectAccount(
            @PathVariable Long id, @Valid @RequestBody RejectAccountRequest request) {
        AffiliateAccount account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + id));
        if (!"PENDING".equals(account.getStatus())) {
            throw new BusinessException("Only PENDING applications can be rejected (current: "
                    + account.getStatus() + ").");
        }
        account.setStatus("REJECTED");
        account.setRejectReason(request.reason());
        accountRepository.save(account);

        eventPublisher.publishEvent(new AffiliateAccountDecidedEvent(id, false, null));
        log.info("Affiliate account rejected: id={}, reason={}", id, request.reason());
        return ResponseEntity.ok(AffiliateAccountView.of(account));
    }

    @Operation(summary = "List referrals of 1 affiliate")
    @GetMapping("/accounts/{id}/referrals")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliateReferralView>> listReferrals(@PathVariable Long id) {
        List<AffiliateReferralView> result = referralRepository
                .findAllByAffiliateIdOrderByAttributedAtDesc(id).stream()
                .map(AffiliateReferralView::of)
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * Admin Override — gán tay 1 khách cho affiliate (chốt deal qua điện thoại/
     * Hyper Live, không qua link/nhập mã). Dùng chung AffiliateService.attribute()
     * với source=ADMIN nên vẫn qua đủ guard (tự giới thiệu, đã gắn từ trước...).
     */
    @Operation(summary = "Admin override — gán tay 1 khách cho affiliate")
    @PostMapping("/accounts/{id}/referrals")
    @Transactional
    public ResponseEntity<Void> attributeManually(
            @PathVariable Long id,
            @Valid @RequestBody AdminAttributeRequest request,
            @AuthenticationPrincipal User user) {
        AffiliateAccount account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + id));

        // Đối tượng được gán phải tồn tại, nếu không sẽ sinh referral mồ côi (TC-J-019).
        boolean targetExists = switch (request.referredType()) {
            case PARTNER -> partnerRepository.existsById(request.referredRefId());
            case INVESTMENT -> investmentRepository.existsById(request.referredRefId());
        };
        if (!targetExists) {
            throw new ResourceNotFoundException(request.referredType() + " not found: " + request.referredRefId());
        }

        boolean alreadyExists = referralRepository.existsByReferredTypeAndReferredRefId(
                request.referredType(), request.referredRefId());
        affiliateService.attribute(request.referredType(), request.referredRefId(), account.getCode(),
                AffiliateAttributionSource.ADMIN, null, null, null,
                user != null ? user.getId() : null);

        // attribute() no-op im lặng nếu đã gắn trước đó — báo rõ cho admin thay vì
        // trả 200 giả vờ thành công.
        if (alreadyExists) {
            throw new BusinessException("This customer is already linked to another affiliate.");
        }
        log.info("Affiliate admin-override attributed: affiliateId={}, referredType={}, referredRefId={}, adminId={}",
                id, request.referredType(), request.referredRefId(), user != null ? user.getId() : null);
        return ResponseEntity.noContent().build();
    }

    /**
     * Rà soát "vì sao khách này không ra hoa hồng" — công cụ trả lời support,
     * READ-ONLY. Logic ở {@link AffiliateDiagnosticService}.
     */
    @Operation(summary = "Chẩn đoán: vì sao 1 khách không sinh hoa hồng")
    @GetMapping("/diagnose")
    @Transactional(readOnly = true)
    public ResponseEntity<AffiliateDiagnosis> diagnose(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(diagnosticService.diagnose(partnerId));
    }

    @Operation(summary = "Số dư khả dụng để chi (APPROVED) của 1 affiliate, theo currency")
    @GetMapping("/accounts/{id}/balance")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliateBalance>> getBalance(@PathVariable Long id) {
        // Chỉ tính dòng CHƯA bị khoá vào payout nào — nếu không, số dư sẽ báo còn
        // tiền trong khi createPayout lại nói "không có dòng nào trống", và admin
        // không hiểu vì sao (dòng đó đang nằm trong 1 phiếu chi nháp).
        List<AffiliateCommission> approved = commissionRepository
                .findAllByAffiliateIdAndStatusOrderByCreatedAtDesc(id, AffiliateCommissionStatus.APPROVED)
                .stream().filter(c -> c.getPayoutId() == null).toList();

        Map<String, long[]> byCurrency = new HashMap<>(); // [sum, count]
        for (AffiliateCommission c : approved) {
            long[] agg = byCurrency.computeIfAbsent(c.getCurrency(), k -> new long[2]);
            agg[0] += c.getCommissionAmount();
            agg[1] += 1;
        }
        List<AffiliateBalance> result = byCurrency.entrySet().stream()
                .map(e -> new AffiliateBalance(e.getKey(), e.getValue()[0], (int) e.getValue()[1]))
                .toList();
        return ResponseEntity.ok(result);
    }

    // ===================================================
    // COMMISSIONS — duyệt / từ chối
    // ===================================================

    @Operation(summary = "List commissions, filter theo status và/hoặc affiliateId")
    @GetMapping("/commissions")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliateCommissionView>> listCommissions(
            @RequestParam(required = false) AffiliateCommissionStatus status,
            @RequestParam(required = false) Long affiliateId) {

        List<AffiliateCommission> rows;
        if (affiliateId != null && status != null) {
            rows = commissionRepository.findAllByAffiliateIdAndStatusOrderByCreatedAtDesc(affiliateId, status);
        } else if (affiliateId != null) {
            rows = commissionRepository.findAllByAffiliateIdOrderByCreatedAtDesc(affiliateId);
        } else if (status != null) {
            rows = commissionRepository.findAllByStatusOrderByCreatedAtDesc(status);
        } else {
            rows = commissionRepository.findAllByOrderByCreatedAtDesc();
        }

        // Fetch accounts 1 lần theo batch — tránh N+1 (findById mỗi dòng) khi list dài.
        Map<Long, AffiliateAccount> accountsById = accountRepository
                .findAllById(rows.stream().map(AffiliateCommission::getAffiliateId).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(AffiliateAccount::getId, a -> a));

        List<AffiliateCommissionView> result = rows.stream()
                .map(c -> AffiliateCommissionView.of(c, accountsById.get(c.getAffiliateId())))
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * Tạo 1 dòng hoa hồng ĐIỀU CHỈNH TAY — thưởng, bù dòng từ chối nhầm, hoặc
     * clawback (số âm) khi khách được hoàn tiền sau lúc đã duyệt/đã chi.
     *
     * <p><b>WHY vào thẳng HOLD chứ không APPROVED?</b> Đi đúng một cửa với mọi
     * dòng hoa hồng khác: người tạo và người duyệt vẫn là 2 bước tách biệt, và
     * dòng tay là dòng DỄ SAI NHẤT (số do người gõ). Chỉ APPROVED mới vào số dư
     * và mới gộp được vào payout.</p>
     *
     * <p><b>WHY không bắn AffiliateCommissionAccruedEvent?</b> Mail đó nói "khách
     * bạn giới thiệu vừa trả tiền" — sai hoàn toàn với dòng tay, và với clawback
     * (số âm) thì còn phản tác dụng. Admin tự thông báo cho đối tác theo ngữ cảnh.</p>
     */
    @Operation(summary = "Tạo dòng hoa hồng điều chỉnh tay (thưởng / bù / clawback số âm)")
    @PostMapping("/accounts/{id}/commissions")
    @Transactional
    public ResponseEntity<AffiliateCommissionView> createAdjustment(
            @PathVariable Long id,
            @Valid @RequestBody CreateAdjustmentRequest request,
            @AuthenticationPrincipal User user) {
        AffiliateAccount account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + id));

        if (request.amount() == 0) {
            throw new BusinessException("amount must not be 0 (positive = add, negative = claw back).");
        }

        // Referral tuỳ chọn — nếu có PHẢI thuộc chính affiliate này, nếu không dòng
        // tiền sẽ hiển thị dưới tên khách của một đối tác khác.
        if (request.referralId() != null) {
            AffiliateReferral referral = referralRepository.findById(request.referralId())
                    .orElseThrow(() -> new ResourceNotFoundException("Referral not found: " + request.referralId()));
            if (!referral.getAffiliateId().equals(id)) {
                throw new BusinessException("This customer does not belong to the selected affiliate.");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        AffiliateCommission commission = AffiliateCommission.builder()
                .affiliateId(id)
                .referralId(request.referralId())
                .sourceType(AffiliateCommissionSourceType.MANUAL_ADJUSTMENT)
                .sourceRefId(null)
                .period(null)
                // base/percent = 0: số tiền do admin quyết trực tiếp, không suy ra
                // từ tỷ lệ nào — để khác 0 sẽ khiến bảng trông như có công thức.
                .baseAmount(0L)
                .revenueSharePercent(null)
                .commissionPercent(BigDecimal.ZERO)
                .commissionAmount(request.amount())
                .currency(request.currency().trim().toUpperCase())
                .status(AffiliateCommissionStatus.HOLD)
                .holdUntil(now)
                .note(request.reason())
                .createdByUserId(user != null ? user.getId() : null)
                .createdAt(now)
                .build();
        commissionRepository.save(commission);

        log.info("Affiliate manual adjustment created: affiliateId={}, amount={} {}, byUserId={}, reason={}",
                id, request.amount(), commission.getCurrency(),
                user != null ? user.getId() : null, request.reason());
        return ResponseEntity.ok(AffiliateCommissionView.of(commission, account));
    }

    @Operation(summary = "Duyệt 1 commission: HOLD → APPROVED")
    @PatchMapping("/commissions/{id}/approve")
    @Transactional
    public ResponseEntity<AffiliateCommissionView> approveCommission(@PathVariable Long id) {
        AffiliateCommission commission = commissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Commission not found: " + id));
        if (commission.getStatus() != AffiliateCommissionStatus.HOLD) {
            throw new BusinessException("Only commissions in HOLD status can be approved (current: "
                    + commission.getStatus() + ").");
        }
        commission.setStatus(AffiliateCommissionStatus.APPROVED);
        commissionRepository.save(commission);
        eventPublisher.publishEvent(new AffiliateCommissionApprovedEvent(id));
        log.info("Affiliate commission approved: id={}", id);
        return ResponseEntity.ok(AffiliateCommissionView.of(
                commission, accountRepository.findById(commission.getAffiliateId()).orElse(null)));
    }

    /**
     * Duyệt nhiều dòng cùng lúc.
     *
     * <p><b>WHY bỏ qua dòng không hợp lệ thay vì ném lỗi cả lô?</b> Admin quét
     * chọn 40 dòng; nếu 1 dòng vừa bị người khác duyệt xong thì ném lỗi toàn bộ
     * sẽ khiến 39 dòng còn lại không được xử lý và không nói rõ dòng nào hỏng.
     * Ở đây duyệt hết phần duyệt được rồi báo lại con số — thao tác lặp lại vẫn
     * an toàn (dòng đã APPROVED lần trước bị bỏ qua ở lần sau).</p>
     */
    @Operation(summary = "Duyệt nhiều commission cùng lúc (bỏ qua dòng không ở trạng thái HOLD)")
    @PatchMapping("/commissions/bulk-approve")
    @Transactional
    public ResponseEntity<Map<String, Object>> bulkApproveCommissions(
            @Valid @RequestBody BulkApproveRequest request) {
        List<AffiliateCommission> found = commissionRepository.findAllById(request.ids());

        List<Long> approved = new java.util.ArrayList<>();
        for (AffiliateCommission c : found) {
            if (c.getStatus() != AffiliateCommissionStatus.HOLD) continue;
            c.setStatus(AffiliateCommissionStatus.APPROVED);
            commissionRepository.save(c);
            approved.add(c.getId());
        }
        // Publish SAU khi lưu hết — listener chạy AFTER_COMMIT nên thứ tự không
        // đổi kết quả, nhưng gom lại giúp đọc log dễ hơn khi lô lớn.
        approved.forEach(id -> eventPublisher.publishEvent(new AffiliateCommissionApprovedEvent(id)));

        int skipped = request.ids().size() - approved.size();
        log.info("Affiliate commissions bulk-approved: approved={}, skipped={}", approved.size(), skipped);
        return ResponseEntity.ok(Map.of(
                "approved", approved.size(),
                "skipped", skipped,
                "approvedIds", approved));
    }

    @Operation(summary = "Từ chối 1 commission (HOLD/APPROVED → REJECTED)")
    @PatchMapping("/commissions/{id}/reject")
    @Transactional
    public ResponseEntity<AffiliateCommissionView> rejectCommission(
            @PathVariable Long id, @Valid @RequestBody RejectCommissionRequest request) {
        AffiliateCommission commission = commissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Commission not found: " + id));
        if (commission.getStatus() == AffiliateCommissionStatus.PAID
                || commission.getStatus() == AffiliateCommissionStatus.REJECTED) {
            throw new BusinessException("Cannot reject a commission in status " + commission.getStatus() + ".");
        }
        commission.setStatus(AffiliateCommissionStatus.REJECTED);
        commissionRepository.save(commission);
        log.info("Affiliate commission rejected: id={}, reason={}", id, request.reason());
        return ResponseEntity.ok(AffiliateCommissionView.of(
                commission, accountRepository.findById(commission.getAffiliateId()).orElse(null)));
    }

    // ===================================================
    // PAYOUTS — chi tiền
    // ===================================================

    @Operation(summary = "List all payouts (newest first)")
    @GetMapping("/payouts")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AffiliatePayoutView>> listPayouts() {
        List<AffiliatePayout> payouts = payoutRepository.findAllByOrderByCreatedAtDesc();

        // Batch account + commission-count — tránh N+1 (findById/findAllByPayoutId mỗi
        // dòng) khi số payout lớn.
        Map<Long, AffiliateAccount> accountsById = accountRepository
                .findAllById(payouts.stream().map(AffiliatePayout::getAffiliateId).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(AffiliateAccount::getId, a -> a));
        Map<Long, Long> commissionCountByPayoutId = commissionRepository
                .findAllByPayoutIdIn(payouts.stream().map(AffiliatePayout::getId).toList())
                .stream().collect(java.util.stream.Collectors.groupingBy(
                        AffiliateCommission::getPayoutId, java.util.stream.Collectors.counting()));

        List<AffiliatePayoutView> result = payouts.stream()
                .map(p -> AffiliatePayoutView.of(
                        p, accountsById.get(p.getAffiliateId()),
                        commissionCountByPayoutId.getOrDefault(p.getId(), 0L).intValue()))
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * Gộp MỌI commission APPROVED cùng affiliate + currency thành 1 payout DRAFT.
     * KHÔNG chuyển commission sang PAID ở bước này — chỉ "khoá" chúng vào payout
     * (set payoutId) để tránh gộp trùng vào payout khác. PAID thực sự xảy ra ở
     * markPaid() sau khi admin xác nhận đã chuyển khoản.
     */
    @Operation(summary = "Tạo payout — gộp mọi commission APPROVED cùng affiliate+currency")
    @PostMapping("/payouts")
    @Transactional
    public ResponseEntity<AffiliatePayoutView> createPayout(
            @Valid @RequestBody CreatePayoutRequest request,
            @AuthenticationPrincipal User user) {
        AffiliateAccount account = accountRepository.findById(request.affiliateId())
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + request.affiliateId()));

        // Loại dòng ĐÃ bị khoá vào một payout khác.
        //
        // WHY: dòng nằm trong payout DRAFT vẫn giữ status APPROVED (chỉ markPaid
        // mới chuyển PAID), nên query theo status sẽ hút lại chính chúng. Bấm
        // "Tạo payout" 2 lần liên tiếp cho cùng đối tác+currency sẽ ghi đè
        // payout_id sang phiếu mới: phiếu cũ giữ nguyên total nhưng mất sạch dòng
        // liên kết, và tổng tiền bị đếm 2 lần ở 2 phiếu — chi trùng.
        List<AffiliateCommission> approved = commissionRepository
                .findAllByAffiliateIdAndCurrencyAndStatus(
                        request.affiliateId(), request.currency(), AffiliateCommissionStatus.APPROVED)
                .stream()
                .filter(c -> c.getPayoutId() == null)
                .toList();
        if (approved.isEmpty()) {
            throw new BusinessException("There are no approved, unassigned commissions in currency "
                    + request.currency() + " for this affiliate (lines already in another payout "
                    + "will not be merged).");
        }

        // Chọn tập con (tuỳ chọn) — lọc TỪ danh sách hợp lệ ở trên chứ không tra
        // thẳng theo id, nên id lạ/của đối tác khác/sai currency tự động rơi ra
        // thay vì lọt vào payout.
        if (request.commissionIds() != null && !request.commissionIds().isEmpty()) {
            java.util.Set<Long> wanted = new java.util.HashSet<>(request.commissionIds());
            List<AffiliateCommission> picked = approved.stream()
                    .filter(c -> wanted.contains(c.getId()))
                    .toList();
            if (picked.size() != wanted.size()) {
                throw new BusinessException("The selection contains invalid commission lines (not belonging to this "
                        + "affiliate, different currency, not approved, or already in another payout). "
                        + "Reload the page and select again.");
            }
            approved = picked;
        }

        long total = approved.stream().mapToLong(AffiliateCommission::getCommissionAmount).sum();

        // Dòng CLAWBACK (số âm) có thể kéo tổng xuống <= 0. Payout âm là vô nghĩa
        // (không ai chuyển khoản số âm) và sẽ khoá luôn các dòng dương vào một
        // payout không bao giờ chi được. Đối tác đang "nợ lại" → chờ hoa hồng mới
        // bù, hoặc admin thu hồi ngoài hệ thống rồi ghi 1 dòng điều chỉnh.
        if (total <= 0) {
            throw new BusinessException("The total available commission is " + total + " " + request.currency()
                    + " (≤ 0 due to clawback lines). Cannot create a payout — wait for new commissions to offset it "
                    + "or settle the clawback first.");
        }

        // Điều 4.2 hợp đồng Affiliate: dưới 500.000đ thì cộng dồn sang kỳ sau; chấm dứt hợp đồng thì quyết toán hết.
        if (account.isActive() && "VND".equalsIgnoreCase(request.currency()) && total < MIN_PAYOUT_VND) {
            throw new BusinessException("AFFILIATE_PAYOUT_BELOW_MINIMUM",
                    "The total is below the 500,000 VND minimum payout. It carries over to the next period.");
        }

        // "Chưa cấu hình" KHÔNG đồng nghĩa với 0%. Trước đây null bị lặng lẽ coi
        // là 0 và mọi hồ sơ KOL tự đăng ký đều rơi vào nhánh đó — chuyển đủ số
        // gộp, không khấu trừ đồng nào. Chặn tường minh, buộc người phụ trách
        // quyết định trước khi tiền ra khỏi tài khoản.
        if (account.getWithholdingPercent() == null) {
            throw new BusinessException(AffiliateWithholding.isVietnam(account.getCountryCode())
                    ? "Tax withholding % is not configured for this affiliate. Open the affiliate profile, set the rate "
                            + "(suggested: 10% for individuals, 0% for organizations) and create the payout again."
                    : "This affiliate is outside Vietnam (" + account.getCountryCode() + "), so the system does NOT automatically "
                            + "set a tax withholding rate — cross-border payouts depend on the affiliate's country of residence "
                            + "and the tax treaty between the two countries. Agree with the accounting team, set the rate on the "
                            + "affiliate profile and create the payout again.");
        }

        // Ngưỡng miễn khấu trừ + tỷ lệ thực áp — xem AffiliateWithholding.
        BigDecimal withholdingPercent = AffiliateWithholding.effectivePercent(
                account.getWithholdingPercent(), total, request.currency());
        long withholdingAmount = AffiliateWithholding.amount(withholdingPercent, total);
        long netAmount = total - withholdingAmount;

        AffiliatePayout payout = AffiliatePayout.builder()
                .affiliateId(request.affiliateId())
                .currency(request.currency())
                .totalAmount(total)
                .withholdingPercent(withholdingPercent)
                .withholdingAmount(withholdingAmount)
                .netAmount(netAmount)
                .status("DRAFT")
                .bankInfoSnapshot(formatBankSnapshot(account))
                .note(request.note())
                .adminId(user != null ? user.getId() : null)
                .createdAt(LocalDateTime.now())
                .build();
        payoutRepository.save(payout);

        for (AffiliateCommission c : approved) {
            c.setPayoutId(payout.getId());
            commissionRepository.save(c);
        }

        log.info("Affiliate payout created: id={}, affiliateId={}, currency={}, total={}, commissions={}",
                payout.getId(), request.affiliateId(), request.currency(), total, approved.size());
        return ResponseEntity.ok(AffiliatePayoutView.of(payout, account, approved.size()));
    }

    /**
     * Đánh dấu payout đã chi thực tế — chỉ đổi trạng thái + đóng dấu thời gian,
     * KHÔNG tự động gọi cổng thanh toán nào (chi tiền là hành động ngoài hệ thống,
     * admin làm thủ công rồi xác nhận ở đây kèm chứng từ).
     */
    @Operation(summary = "Xác nhận đã thanh toán payout (kèm chứng từ)")
    @PatchMapping("/payouts/{id}/mark-paid")
    @Transactional
    public ResponseEntity<AffiliatePayoutView> markPayoutPaid(
            @PathVariable Long id, @Valid @RequestBody MarkPayoutPaidRequest request,
            @AuthenticationPrincipal User user) {
        AffiliatePayout payout = payoutRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payout not found: " + id));
        if ("PAID".equals(payout.getStatus())) {
            throw new BusinessException("The payout was already marked as PAID.");
        }

        // Gate KYC — chỉ chặn CHI TIỀN, không đụng status hoạt động (xem
        // AffiliateKycStatus). Affiliate thiếu hồ sơ vẫn giới thiệu khách/ăn hoa
        // hồng bình thường, chỉ riêng bước chuyển khoản thật bị khoá lại.
        AffiliateAccount payee = accountRepository.findById(payout.getAffiliateId())
                .orElseThrow(() -> new ResourceNotFoundException("Affiliate account not found: " + payout.getAffiliateId()));
        if (payee.getKycStatus() != AffiliateKycStatus.VERIFIED) {
            throw new BusinessException("Cannot pay out yet — the affiliate's KYC profile has not been approved (VERIFIED).");
        }

        LocalDateTime now = LocalDateTime.now();
        payout.setStatus("PAID");
        payout.setProofUrl(request.proofUrl());
        if (request.note() != null) payout.setNote(request.note());
        payout.setPaidAt(now);
        payout.setAdminId(user != null ? user.getId() : payout.getAdminId());
        payoutRepository.save(payout);

        List<AffiliateCommission> linked = commissionRepository.findAllByPayoutId(id);
        for (AffiliateCommission c : linked) {
            c.setStatus(AffiliateCommissionStatus.PAID);
            commissionRepository.save(c);
        }

        eventPublisher.publishEvent(new AffiliatePayoutPaidEvent(id));
        log.info("Affiliate payout marked PAID: id={}, commissions={}", id, linked.size());
        return ResponseEntity.ok(AffiliatePayoutView.of(payout, payee, linked.size()));
    }

    /**
     * Huỷ 1 payout DRAFT tạo nhầm (gộp sai affiliate/currency, thiếu chứng từ...).
     * CHỈ cho phép khi status=DRAFT — payout PAID là tiền đã chi thật, không có
     * đường lùi qua API (sửa sai ở đây phải làm thủ công + note, không tự động).
     * Mở khoá lại các commission APPROVED đã bị gán payoutId để gộp lại payout khác.
     */
    @Operation(summary = "Huỷ payout DRAFT — mở khoá lại các commission đã gộp")
    @DeleteMapping("/payouts/{id}")
    @Transactional
    public ResponseEntity<Void> voidPayout(@PathVariable Long id) {
        AffiliatePayout payout = payoutRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payout not found: " + id));
        if (!"DRAFT".equals(payout.getStatus())) {
            throw new BusinessException("Only DRAFT payouts can be cancelled (current: "
                    + payout.getStatus() + "). A PAID payout means money was actually paid out and cannot be cancelled via the API.");
        }

        List<AffiliateCommission> linked = commissionRepository.findAllByPayoutId(id);
        for (AffiliateCommission c : linked) {
            c.setPayoutId(null);
            commissionRepository.save(c);
        }
        payoutRepository.delete(payout);

        log.info("Affiliate payout voided: id={}, commissions unlocked={}", id, linked.size());
        return ResponseEntity.noContent().build();
    }

    // ===================================================
    // HELPERS
    // ===================================================

    /**
     * Mirror GuestOrderServiceImpl.generateUniqueKeyCode — UUID hex, uppercase, retry on collision.
     *
     * <p>Tránh trùng CẢ promo_codes: ô "mã giảm giá" ở checkout thử affiliate
     * trước, nên một mã affiliate trùng mã khuyến mãi sẽ âm thầm vô hiệu hoá mã
     * khuyến mãi đó (xem SubscriptionServiceImpl.applyDiscountIfPresent).</p>
     */
    private String generateUniqueCode() {
        for (int i = 0; i < MAX_CODE_RETRIES; i++) {
            String candidate = UUID.randomUUID().toString().replace("-", "")
                    .substring(0, CODE_LENGTH).toUpperCase();
            if (!accountRepository.existsByCode(candidate) && !promoCodeRepository.existsByCode(candidate)) {
                return candidate;
            }
        }
        throw new BusinessException("Failed to generate a unique affiliate code after " + MAX_CODE_RETRIES + " retries.");
    }

    /** Snapshot text ngân hàng lúc tạo payout — số tài khoản có thể đổi sau, giữ nguyên lúc chi. */
    private String formatBankSnapshot(AffiliateAccount a) {
        StringBuilder sb = new StringBuilder();
        if (a.getBankName() != null) sb.append(a.getBankName());
        if (a.getBankBranch() != null) sb.append(" - ").append(a.getBankBranch());
        if (a.getBankAccountNo() != null) sb.append(" | STK: ").append(a.getBankAccountNo());
        if (a.getBankAccountHolder() != null) sb.append(" | CTK: ").append(a.getBankAccountHolder());
        if (a.getSwiftCode() != null) sb.append(" | SWIFT: ").append(a.getSwiftCode());
        return sb.length() > 0 ? sb.toString() : null;
    }
}
