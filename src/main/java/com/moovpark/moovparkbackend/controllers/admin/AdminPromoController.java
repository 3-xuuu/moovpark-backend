package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.PromoRequests.CreatePromoRequest;
import com.moovpark.moovparkbackend.dto.request.PromoRequests.UpdatePromoRequest;
import com.moovpark.moovparkbackend.dto.response.PromoResponses.PromoCodeView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.PromoCode;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PromoDiscountType;
import com.moovpark.moovparkbackend.repositories.PromoCodeRepository;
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
import java.util.ArrayList;
import java.util.List;

/**
 * AdminPromoController — CRUD promo/voucher code cho SYSTEM_ADMIN.
 *
 * WHY mount cùng prefix /api/admin/subscription với AdminPricingController?
 * -> Promo thuộc cùng domain "subscription pricing". FE admin gom 1 trang quản lý.
 *    @PreAuthorize ở class-level giữ mọi endpoint chỉ SYSTEM_ADMIN.
 */
@RestController
@RequestMapping("/api/admin/subscription/promo-codes")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Promo", description = "Manage promo / voucher codes (SYSTEM_ADMIN only)")
public class AdminPromoController {

    private final PromoCodeRepository promoRepository;
    /** Chỉ để chặn trùng mã với affiliate lúc tạo — xem create(). */
    private final com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository affiliateAccountRepository;

    @Operation(summary = "List all promo codes (newest first)")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<PromoCodeView>> list() {
        LocalDateTime now = LocalDateTime.now();
        List<PromoCodeView> result = promoRepository.findAll().stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(p -> toView(p, now))
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Create promo code")
    @PostMapping
    @Transactional
    public ResponseEntity<PromoCodeView> create(@Valid @RequestBody CreatePromoRequest req,
                                                @AuthenticationPrincipal User user) {
        String code = normalize(req.code());
        if (promoRepository.existsByCode(code)) {
            throw new BusinessException("Code '" + code + "' already exists.");
        }
        // Ô "mã giảm giá" ở checkout THỬ AFFILIATE TRƯỚC (xem
        // SubscriptionServiceImpl.applyDiscountIfPresent). Một promo trùng mã
        // affiliate sẽ không bao giờ được chạm tới: không lỗi, không log, không
        // cách nào chẩn đoán ngoài đọc lại code. Chặn ngay từ lúc tạo.
        if (affiliateAccountRepository.existsByCode(code)) {
            throw new BusinessException("Code '" + code
                    + "' is currently an affiliate (referral partner) code. At checkout, "
                    + "affiliate codes take priority, so this promo code would never apply. "
                    + "Please choose another code.");
        }
        validateDiscountShape(req.discountType(), req.percentOff(),
                req.amountOffVnd(), req.amountOffSgdCents());

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime validFrom = req.validFrom() != null ? req.validFrom() : now;
        if (req.validTo() != null && !req.validTo().isAfter(validFrom)) {
            throw new BusinessException("validTo must be after validFrom.");
        }

        PromoCode promo = PromoCode.builder()
                .code(code)
                .discountType(req.discountType())
                .percentOff(req.percentOff())
                .maxDiscountVnd(req.maxDiscountVnd())
                .maxDiscountSgdCents(req.maxDiscountSgdCents())
                .amountOffVnd(req.amountOffVnd())
                .amountOffSgdCents(req.amountOffSgdCents())
                .minOrderVnd(req.minOrderVnd())
                .minOrderSgdCents(req.minOrderSgdCents())
                .applicablePlans(req.applicablePlans() != null ? new ArrayList<>(req.applicablePlans()) : new ArrayList<>())
                .applicablePeriods(req.applicablePeriods() != null ? new ArrayList<>(req.applicablePeriods()) : new ArrayList<>())
                .appliesToTopup(req.appliesToTopup() == null || req.appliesToTopup())
                .validFrom(validFrom)
                .validTo(req.validTo())
                .maxRedemptions(req.maxRedemptions())
                .maxRedemptionsPerPartner(req.maxRedemptionsPerPartner())
                .redeemedCount(0)
                .isActive(req.isActive() == null || req.isActive())
                .note(req.note())
                .createdByUserId(user != null ? user.getId() : null)
                .createdAt(now)
                .build();
        promoRepository.save(promo);
        log.info("Promo created: code={}, type={}, maxRedemptions={}", code, req.discountType(), req.maxRedemptions());
        return ResponseEntity.ok(toView(promo, now));
    }

    @Operation(summary = "Update promo code (PATCH — null = giữ nguyên). Không đổi code.")
    @PatchMapping("/{id}")
    @Transactional
    public ResponseEntity<PromoCodeView> update(@PathVariable Long id,
                                                @Valid @RequestBody UpdatePromoRequest req) {
        PromoCode promo = promoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Promo not found: " + id));

        if (req.discountType() != null) promo.setDiscountType(req.discountType());
        if (req.percentOff() != null) promo.setPercentOff(req.percentOff());
        if (req.maxDiscountVnd() != null) promo.setMaxDiscountVnd(req.maxDiscountVnd());
        if (req.maxDiscountSgdCents() != null) promo.setMaxDiscountSgdCents(req.maxDiscountSgdCents());
        if (req.amountOffVnd() != null) promo.setAmountOffVnd(req.amountOffVnd());
        if (req.amountOffSgdCents() != null) promo.setAmountOffSgdCents(req.amountOffSgdCents());
        if (req.minOrderVnd() != null) promo.setMinOrderVnd(req.minOrderVnd());
        if (req.minOrderSgdCents() != null) promo.setMinOrderSgdCents(req.minOrderSgdCents());
        if (req.applicablePlans() != null) promo.setApplicablePlans(new ArrayList<>(req.applicablePlans()));
        if (req.applicablePeriods() != null) promo.setApplicablePeriods(new ArrayList<>(req.applicablePeriods()));
        if (req.appliesToTopup() != null) promo.setAppliesToTopup(req.appliesToTopup());
        if (req.validFrom() != null) promo.setValidFrom(req.validFrom());
        if (req.validTo() != null) promo.setValidTo(req.validTo());
        if (req.maxRedemptions() != null) promo.setMaxRedemptions(req.maxRedemptions());
        // 0 tường minh = bỏ trần lượt/khách (null trong PATCH đã mang nghĩa "giữ nguyên").
        if (req.maxRedemptionsPerPartner() != null) {
            promo.setMaxRedemptionsPerPartner(req.maxRedemptionsPerPartner() == 0
                    ? null : req.maxRedemptionsPerPartner());
        }
        if (req.isActive() != null) promo.setIsActive(req.isActive());
        if (req.note() != null) promo.setNote(req.note());

        // Validate lại shape sau khi merge (vd đổi type PERCENT→FIXED phải có amount).
        validateDiscountShape(promo.getDiscountType(), promo.getPercentOff(),
                promo.getAmountOffVnd(), promo.getAmountOffSgdCents());
        if (promo.getValidTo() != null && !promo.getValidTo().isAfter(promo.getValidFrom())) {
            throw new BusinessException("validTo must be after validFrom.");
        }

        promoRepository.save(promo);
        log.info("Promo updated: id={}, code={}", id, promo.getCode());
        return ResponseEntity.ok(toView(promo, LocalDateTime.now()));
    }

    /**
     * Xoá mã — CHỈ khi chưa từng dùng (redeemedCount=0).
     *
     * WHY chặn xoá mã đã dùng? -> Invoice đã PAID tham chiếu promo_code_id để audit.
     * Xoá sẽ orphan dữ liệu đối soát. Mã đã dùng nên DEACTIVATE (isActive=false).
     */
    @Operation(summary = "Delete promo code (chỉ khi chưa có lượt dùng)")
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        PromoCode promo = promoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Promo not found: " + id));
        if (promo.getRedeemedCount() != null && promo.getRedeemedCount() > 0) {
            throw new BusinessException(
                    "The code has already been used — it cannot be deleted. Deactivate it instead.");
        }
        promoRepository.delete(promo);
        log.info("Promo deleted: id={}, code={}", id, promo.getCode());
        return ResponseEntity.noContent().build();
    }

    // ===================================================
    // HELPERS
    // ===================================================

    private String normalize(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    /** PERCENT cần percentOff>0; FIXED cần ít nhất 1 amountOff>0. */
    private void validateDiscountShape(PromoDiscountType type, java.math.BigDecimal percentOff,
                                       Long amountOffVnd, Long amountOffSgdCents) {
        if (type == PromoDiscountType.PERCENT) {
            if (percentOff == null || percentOff.signum() <= 0) {
                throw new BusinessException("PERCENT codes must have percentOff > 0.");
            }
        } else { // FIXED
            boolean hasVnd = amountOffVnd != null && amountOffVnd > 0;
            boolean hasSgd = amountOffSgdCents != null && amountOffSgdCents > 0;
            if (!hasVnd && !hasSgd) {
                throw new BusinessException(
                        "FIXED codes must have at least one discount amount (VND or USD).");
            }
        }
    }

    private PromoCodeView toView(PromoCode p, LocalDateTime now) {
        return new PromoCodeView(
                p.getId(), p.getCode(), p.getDiscountType().name(),
                p.getPercentOff(), p.getMaxDiscountVnd(), p.getMaxDiscountSgdCents(),
                p.getAmountOffVnd(), p.getAmountOffSgdCents(),
                p.getMinOrderVnd(), p.getMinOrderSgdCents(),
                p.getApplicablePlans(), p.getApplicablePeriods(),
                Boolean.TRUE.equals(p.getAppliesToTopup()),
                p.getValidFrom(), p.getValidTo(),
                p.getMaxRedemptions(), p.getMaxRedemptionsPerPartner(),
                p.getRedeemedCount() != null ? p.getRedeemedCount() : 0,
                Boolean.TRUE.equals(p.getIsActive()), p.getNote(),
                p.getCreatedByUserId(), p.getCreatedAt(),
                p.isLiveAt(now) && p.hasRemainingRedemptions()
        );
    }
}
