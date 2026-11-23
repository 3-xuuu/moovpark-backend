package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.AdminRoyaltyRequests.*;
import com.moovpark.moovparkbackend.dto.response.AdminRoyaltyResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlatformFeeRule;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlatformFeeRuleRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyAdjustmentRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * AdminRoyaltyController — đối soát % phí nền tảng + royalty theo tháng cho
 * SYSTEM_ADMIN. Đây là hạ tầng thu phí nhượng quyền ĐỘC LẬP với chương trình
 * affiliate — Luồng 2 (MoovOS Franchise) chỉ là 1 phép nhân cuối cùng khi 1
 * kỳ chuyển COLLECTED, xem AffiliateService.accrueRoyalty.
 */
@RestController
@RequestMapping("/api/admin/royalty")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Royalty", description = "Platform fee rules + monthly royalty reconciliation (SYSTEM_ADMIN only)")
public class AdminRoyaltyController {

    private final PlatformFeeRuleRepository feeRuleRepository;
    private final RoyaltyPeriodRepository periodRepository;
    private final RoyaltyAdjustmentRepository adjustmentRepository;
    private final RoyaltyService royaltyService;
    private final PartnerRepository partnerRepository;

    // ===================================================
    // FEE RULES — APPEND-ONLY (mirror AdminAffiliateController#rules)
    // ===================================================

    @Operation(summary = "List all platform fee rules (newest first)")
    @GetMapping("/fee-rules")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'SYSTEM_ACCOUNTANT')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<FeeRuleView>> listFeeRules() {
        LocalDateTime now = LocalDateTime.now();
        List<FeeRuleView> result = feeRuleRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(r -> FeeRuleView.of(r, now))
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Create new fee rule (append-only). Auto-closes current active same scope by default.")
    @PostMapping("/fee-rules")
    @Transactional
    public ResponseEntity<FeeRuleView> createFeeRule(
            @Valid @RequestBody CreateFeeRuleRequest request,
            @AuthenticationPrincipal User user) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime validFrom = request.validFrom() != null ? request.validFrom() : now;
        if (request.validTo() != null && !request.validTo().isAfter(validFrom)) {
            throw new BusinessException("validTo must be after validFrom.");
        }

        if (request.effectiveAutoClose()) {
            Optional<PlatformFeeRule> prior = request.partnerId() != null
                    ? feeRuleRepository.findActiveOverride(request.partnerId(), validFrom)
                    : feeRuleRepository.findActiveDefault(validFrom);
            prior.ifPresent(old -> {
                old.setValidTo(validFrom);
                feeRuleRepository.save(old);
                log.info("Closed previous fee rule: id={}, partnerId={}, validTo={}",
                        old.getId(), request.partnerId(), validFrom);
            });
        }

        PlatformFeeRule rule = PlatformFeeRule.builder()
                .partnerId(request.partnerId())
                .feePercent(request.feePercent())
                .validFrom(validFrom)
                .validTo(request.validTo())
                .isActive(true)
                .note(request.note())
                .createdByUserId(user != null ? user.getId() : null)
                .createdAt(now)
                .build();
        feeRuleRepository.save(rule);
        log.info("Fee rule created: id={}, partnerId={}, percent={}%", rule.getId(), request.partnerId(), request.feePercent());
        return ResponseEntity.ok(FeeRuleView.of(rule, now));
    }

    @Operation(summary = "Expire a fee rule (soft retire — sets validTo=now)")
    @PostMapping("/fee-rules/{id}/expire")
    @Transactional
    public ResponseEntity<FeeRuleView> expireFeeRule(@PathVariable Long id) {
        PlatformFeeRule rule = feeRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fee rule not found: " + id));
        LocalDateTime now = LocalDateTime.now();
        if (rule.getValidTo() != null && !rule.getValidTo().isAfter(now)) {
            throw new BusinessException("Rule expired on " + rule.getValidTo());
        }
        rule.setValidTo(now);
        feeRuleRepository.save(rule);
        log.info("Fee rule expired: id={}", id);
        return ResponseEntity.ok(FeeRuleView.of(rule, now));
    }

    // ===================================================
    // PERIODS — đối soát tháng
    // ===================================================

    /**
     * Danh sách partner được phép tạo kỳ đối soát — nạp dropdown "Đối tác" ở
     * {@code /admin/system/royalty}. Gồm CẢ 2 nhánh: COMPLEX (MoovPark
     * Licensing) và CENTER gói Hyper License (MoovOS Franchise).
     *
     * <p>Lọc bằng ĐÚNG {@code chargesPlatformFee} mà {@code getOrRefreshDraft}
     * dùng để guard — dropdown và guard không thể lệch nhau.</p>
     */
    @Operation(summary = "List partner đủ điều kiện đối soát royalty (COMPLEX + CENTER Hyper License)")
    @GetMapping("/eligible-partners")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'SYSTEM_ACCOUNTANT')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<RoyaltyEligiblePartnerView>> listEligiblePartners() {
        List<RoyaltyEligiblePartnerView> result = partnerRepository.findByParentIdIsNull().stream()
                .filter(PlatformFeeCalculator::chargesPlatformFee)
                .sorted(Comparator.comparing(p -> p.getName() != null ? p.getName() : ""))
                .map(RoyaltyEligiblePartnerView::of)
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "List all royalty periods, filter theo partnerId/status")
    @GetMapping("/periods")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'SYSTEM_ACCOUNTANT')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<PeriodView>> listPeriods(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) RoyaltyPeriodStatus status) {

        List<RoyaltyPeriod> rows;
        if (partnerId != null) {
            rows = periodRepository.findAllByPartnerIdOrderByPeriodDesc(partnerId);
        } else if (status != null) {
            rows = periodRepository.findAllByStatusOrderByPeriodDesc(status);
        } else {
            rows = periodRepository.findAllByOrderByPeriodDescCreatedAtDesc();
        }
        if (partnerId != null && status != null) {
            rows = rows.stream().filter(r -> r.getStatus() == status).toList();
        }

        // Tên partner: 1 câu cho mọi partner trong danh sách (trước: 1 câu mỗi partner khác nhau).
        Map<Integer, String> partnerNames = new java.util.HashMap<>();
        partnerRepository.findAllById(rows.stream().map(RoyaltyPeriod::getPartnerId)
                        .filter(java.util.Objects::nonNull).distinct().toList())
                .forEach(p -> partnerNames.put(p.getId(), p.getName()));
        List<PeriodView> result = rows.stream()
                .map(p -> PeriodView.of(p, partnerNames.get(p.getPartnerId())))
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Get-or-create DRAFT period cho partner+tháng (tự tính lại nếu đang DRAFT)")
    @PostMapping("/periods")
    @Transactional
    public ResponseEntity<PeriodView> getOrCreatePeriod(@Valid @RequestBody GetOrCreatePeriodRequest request) {
        RoyaltyPeriod period = royaltyService.getOrRefreshDraft(request.partnerId(), request.period());
        return ResponseEntity.ok(PeriodView.of(period, resolvePartnerName(period.getPartnerId())));
    }

    @Operation(summary = "Refresh lại snapshot 1 period đang DRAFT (doanh thu tháng vừa phát sinh thêm)")
    @PostMapping("/periods/{id}/refresh")
    @Transactional
    public ResponseEntity<PeriodView> refreshPeriod(@PathVariable Long id) {
        RoyaltyPeriod existing = periodRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Royalty period not found: " + id));
        RoyaltyPeriod period = royaltyService.getOrRefreshDraft(existing.getPartnerId(), existing.getPeriod());
        return ResponseEntity.ok(PeriodView.of(period, resolvePartnerName(period.getPartnerId())));
    }

    @Operation(summary = "List adjustments của 1 period")
    @GetMapping("/periods/{id}/adjustments")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'SYSTEM_ACCOUNTANT')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AdjustmentView>> listAdjustments(@PathVariable Long id) {
        List<AdjustmentView> result = adjustmentRepository.findAllByPeriodIdOrderByCreatedAtDesc(id).stream()
                .map(AdjustmentView::of)
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Thêm bút toán điều chỉnh (chỉ khi period DRAFT)")
    @PostMapping("/periods/{id}/adjustments")
    @Transactional
    public ResponseEntity<PeriodView> addAdjustment(
            @PathVariable Long id, @Valid @RequestBody AddAdjustmentRequest request,
            @AuthenticationPrincipal User user) {
        RoyaltyPeriod period = royaltyService.addAdjustment(
                id, request.amount(), request.reason(), user != null ? user.getId() : null);
        return ResponseEntity.ok(PeriodView.of(period, resolvePartnerName(period.getPartnerId())));
    }

    @Operation(summary = "Chốt sổ: DRAFT → CLOSED")
    @PostMapping("/periods/{id}/close")
    @Transactional
    public ResponseEntity<PeriodView> closePeriod(@PathVariable Long id, @AuthenticationPrincipal User user) {
        RoyaltyPeriod period = royaltyService.closePeriod(id, user != null ? user.getId() : null);
        return ResponseEntity.ok(PeriodView.of(period, resolvePartnerName(period.getPartnerId())));
    }

    @Operation(summary = "Mở lại kỳ CLOSED → DRAFT (chỉ SYSTEM_ADMIN, chưa COLLECTED, bắt buộc lý do)")
    @PostMapping("/periods/{id}/reopen")
    @Transactional
    public ResponseEntity<PeriodView> reopenPeriod(
            @PathVariable Long id, @Valid @RequestBody ReopenPeriodRequest request,
            @AuthenticationPrincipal User user) {
        RoyaltyPeriod period = royaltyService.reopenPeriod(id, request.reason(), user != null ? user.getId() : null);
        return ResponseEntity.ok(PeriodView.of(period, resolvePartnerName(period.getPartnerId())));
    }

    @Operation(summary = "Xác nhận đã thu tiền royalty: CLOSED → COLLECTED (kích hoạt affiliate Luồng 2)")
    @PostMapping("/periods/{id}/collect")
    @Transactional
    public ResponseEntity<PeriodView> collectPeriod(
            @PathVariable Long id, @Valid @RequestBody CollectPeriodRequest request) {
        RoyaltyPeriod period = royaltyService.markCollected(id, request.proofUrl());
        return ResponseEntity.ok(PeriodView.of(period, resolvePartnerName(period.getPartnerId())));
    }

    // ===================================================
    // HELPERS
    // ===================================================

    private String resolvePartnerName(Integer partnerId) {
        if (partnerId == null) return null;
        return partnerRepository.findById(partnerId).map(Partner::getName).orElse(null);
    }
}
