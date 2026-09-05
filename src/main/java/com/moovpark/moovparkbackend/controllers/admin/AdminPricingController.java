package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.AdminPricingRequests.*;
import com.moovpark.moovparkbackend.dto.response.AdminPricingResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.PlanPricing;
import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PlanPricingRepository;
import com.moovpark.moovparkbackend.repositories.SubscriptionPlanRepository;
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
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;

/**
 * AdminPricingController — CRUD pricing cho SYSTEM_ADMIN.
 *
 * WHY tách khỏi SubscriptionController?
 * -> SubscriptionController phục vụ user-facing flow (Center mua gói).
 *    Pricing CRUD là admin domain — security context, audience, audit
 *    requirements hoàn toàn khác. Tách giúp:
 *    - @PreAuthorize ở class-level, không phải sprinkle khắp methods.
 *    - Swagger nhóm endpoint riêng → admin dev biết ngay scope.
 *    - Khi build admin gateway sau này, route /api/admin/* riêng dễ.
 */
@RestController
@RequestMapping("/api/admin/subscription")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Pricing", description = "Manage subscription plans + pricing (SYSTEM_ADMIN only)")
public class AdminPricingController {

    private final SubscriptionPlanRepository planRepository;
    private final PlanPricingRepository pricingRepository;
    private final ApplicationEventPublisher eventPublisher;

    // ===================================================
    // PLANS — list + update metadata
    // ===================================================

    @Operation(summary = "List all plans (active + inactive, including ENTERPRISE) with current pricing")
    @GetMapping("/plans")
    @Transactional(readOnly = true)
    public ResponseEntity<List<PlanWithPricing>> listPlans() {
        // WHY findAll thay vì findAllActiveOrdered?
        // -> Admin cần thấy CẢ inactive plans để tái kích hoạt. End-user list
        //    (SubscriptionService.getOverview) đã filter isActive ở service đó.
        List<SubscriptionPlan> plans = planRepository.findAll().stream()
                .sorted((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()))
                .toList();
        LocalDateTime now = LocalDateTime.now();

        List<PlanWithPricing> result = plans.stream()
                .map(plan -> {
                    PlanPricing active = pricingRepository.findActiveByPlanId(plan.getId(), now)
                            .orElse(null);
                    return new PlanWithPricing(
                            plan.getId(),
                            plan.getCode(),
                            plan.getDisplayName(),
                            plan.getMinPartners(),
                            plan.getIsPurchasable(),
                            plan.getIsActive(),
                            plan.getSortOrder(),
                            plan.getFeatures(),
                            plan.getFeaturesI18n(),
                            active == null ? null : toDetail(active, now)
                    );
                })
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Update plan metadata (displayName, minPartners, isPurchasable, isActive, sortOrder)")
    @PatchMapping("/plans/{planId}")
    @Transactional
    public ResponseEntity<PlanWithPricing> updatePlan(
            @PathVariable Integer planId,
            @Valid @RequestBody UpdatePlanRequest request) {
        SubscriptionPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + planId));

        // WHY null-check từng field thay vì map all?
        // -> PATCH semantics: chỉ update field client gửi (null = không đổi).
        //    Tránh accidentally clear field admin không muốn touch.
        if (request.displayName() != null) plan.setDisplayName(request.displayName());
        if (request.minPartners() != null) plan.setMinPartners(request.minPartners());
        if (request.isPurchasable() != null) plan.setIsPurchasable(request.isPurchasable());
        if (request.isActive() != null) plan.setIsActive(request.isActive());
        if (request.sortOrder() != null) plan.setSortOrder(request.sortOrder());
        // WHY new ArrayList copy thay vi set thang request list?
        // -> Request list la immutable view tu Jackson. Hibernate JdbcTypeCode(JSON)
        //    can ArrayList mutable de track dirty. Copy giup admin sau nay co the
        //    add/remove tung item ma khong throw UnsupportedOperationException.
        if (request.features() != null) {
            plan.setFeatures(new ArrayList<>(request.features()));
        }
        planRepository.save(plan);

        if (request.features() != null && !request.features().isEmpty()) {
            String sourceText = String.join("\n", request.features());
            eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                    "subscription_plan",
                    plan.getId(),
                    "features",
                    sourceText,
                    null,
                    null
            ));
        }

        LocalDateTime now = LocalDateTime.now();
        PlanPricing active = pricingRepository.findActiveByPlanId(planId, now).orElse(null);
        log.info("Plan updated: id={}, code={}, featuresCount={}",
                planId, plan.getCode(), plan.getFeatures() != null ? plan.getFeatures().size() : 0);
        return ResponseEntity.ok(new PlanWithPricing(
                plan.getId(), plan.getCode(), plan.getDisplayName(),
                plan.getMinPartners(), plan.getIsPurchasable(), plan.getIsActive(),
                plan.getSortOrder(),
                plan.getFeatures(),
                plan.getFeaturesI18n(),
                active == null ? null : toDetail(active, now)
        ));
    }

    // ===================================================
    // PRICING — history + create + expire
    // ===================================================

    @Operation(summary = "Get pricing history of a plan (all versions, newest first)")
    @GetMapping("/plans/{planId}/pricing-history")
    @Transactional(readOnly = true)
    public ResponseEntity<List<PricingDetail>> getPricingHistory(@PathVariable Integer planId) {
        if (!planRepository.existsById(planId)) {
            throw new ResourceNotFoundException("Plan not found: " + planId);
        }
        LocalDateTime now = LocalDateTime.now();
        // WHY sort by validFrom DESC tại memory?
        // -> Pricing history mỗi plan tối đa vài chục row → in-memory sort OK,
        //    không cần thêm @Query custom. Nếu sau này 1 plan có hàng trăm
        //    promo → đổi sang Pageable + repository sort.
        List<PricingDetail> result = pricingRepository.findAll().stream()
                .filter(p -> p.getPlanId().equals(planId))
                .sorted((a, b) -> b.getValidFrom().compareTo(a.getValidFrom()))
                .map(p -> toDetail(p, now))
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "Create new pricing version (append-only). Auto-closes current active by default.")
    @PostMapping("/plans/{planId}/pricing")
    @Transactional
    public ResponseEntity<PricingDetail> createPricing(
            @PathVariable Integer planId,
            @Valid @RequestBody CreatePricingRequest request,
            @AuthenticationPrincipal User user) {
        SubscriptionPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + planId));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime validFrom = request.validFrom() != null ? request.validFrom() : now;

        // Validation: validTo phải sau validFrom (DB CHECK đã cover, throw sớm cho UX tốt hơn)
        if (request.validTo() != null && !request.validTo().isAfter(validFrom)) {
            throw new BusinessException("validTo phải sau validFrom");
        }

        // WHY auto-close PHẢI làm BEFORE insert row mới?
        // -> Repository findActive ORDER BY validFrom DESC LIMIT 1 — nếu validFrom
        //    của row mới = now và row cũ vẫn open (validTo=null) → cả 2 đều "active"
        //    cùng lúc → query trả nondeterministic. Đóng row cũ trước = enforce
        //    "at most 1 active per plan at any moment".
        if (request.effectiveAutoClose()) {
            pricingRepository.findActiveByPlanId(planId, validFrom).ifPresent(old -> {
                old.setValidTo(validFrom);
                pricingRepository.save(old);
                log.info("Closed previous pricing: id={}, planId={}, validTo={}",
                        old.getId(), planId, validFrom);
            });
        }

        PlanPricing pricing = PlanPricing.builder()
                .planId(planId)
                .basePriceVnd(request.basePriceVnd())
                .basePriceSgdCents(request.basePriceSgdCents())
                .basePriceEurCents(request.basePriceEurCents())
                .extraPartnerPriceVnd(request.extraPartnerPriceVnd())
                .extraPartnerPriceSgdCents(request.extraPartnerPriceSgdCents())
                .extraPartnerPriceEurCents(request.extraPartnerPriceEurCents())
                .studentBlockPriceVnd(request.studentBlockPriceVnd())
                .studentBlockPriceSgdCents(request.studentBlockPriceSgdCents())
                .studentBlockPriceEurCents(request.studentBlockPriceEurCents())
                .discountPercent(request.effectiveDiscount())
                .yearlyDiscountPercent(request.effectiveYearlyDiscount())
                .yearlyPriceVnd(request.yearlyPriceVnd())
                .yearlyPriceSgdCents(request.yearlyPriceSgdCents())
                .yearlyPriceEurCents(request.yearlyPriceEurCents())
                .validFrom(validFrom)
                .validTo(request.validTo())
                .note(request.note())
                .createdByUserId(user != null ? user.getId() : null)
                .createdAt(now)
                .build();
        pricingRepository.save(pricing);

        log.info("Pricing created: id={}, planCode={}, validFrom={}, discount={}%, autoClosed={}",
                pricing.getId(), plan.getCode(), validFrom, pricing.getDiscountPercent(),
                request.effectiveAutoClose());

        return ResponseEntity.ok(toDetail(pricing, now));
    }

    /**
     * "Expire" 1 pricing row — set validTo=now.
     *
     * WHY chỉ cho phép set validTo, không cho DELETE pricing row?
     * -> Pricing đã issued invoice tham chiếu pricing_id (FK). DELETE sẽ vi phạm
     *    FK constraint hoặc orphan invoice. Set validTo = "soft retire" — vẫn giữ
     *    audit trail nhưng không còn áp dụng cho user mới.
     */
    @Operation(summary = "Expire a pricing version (soft retire — sets validTo=now)")
    @PostMapping("/pricing/{pricingId}/expire")
    @Transactional
    public ResponseEntity<PricingDetail> expirePricing(@PathVariable Integer pricingId) {
        PlanPricing pricing = pricingRepository.findById(pricingId)
                .orElseThrow(() -> new ResourceNotFoundException("Pricing not found: " + pricingId));

        LocalDateTime now = LocalDateTime.now();
        if (pricing.getValidTo() != null && !pricing.getValidTo().isAfter(now)) {
            throw new BusinessException("Pricing đã expired từ " + pricing.getValidTo());
        }
        pricing.setValidTo(now);
        pricingRepository.save(pricing);
        log.info("Pricing expired: id={}, planId={}", pricingId, pricing.getPlanId());
        return ResponseEntity.ok(toDetail(pricing, now));
    }

    // ===================================================
    // HELPERS
    // ===================================================

    /**
     * Build PricingDetail với discounted values + isActive flag tại thời điểm cụ thể.
     *
     * WHY truyền `now` thay vì gọi LocalDateTime.now() trong helper?
     * -> Multi-row list view: tất cả entries phải đánh giá isActive với CÙNG 1
     *    timestamp, tránh inconsistency nếu loop chạy hàng chục ms.
     */
    private PricingDetail toDetail(PlanPricing p, LocalDateTime now) {
        boolean active = !p.getValidFrom().isAfter(now)
                && (p.getValidTo() == null || p.getValidTo().isAfter(now));
        return new PricingDetail(
                p.getId(), p.getPlanId(),
                p.getBasePriceVnd(), p.getBasePriceSgdCents(), p.getBasePriceEurCents(),
                p.getExtraPartnerPriceVnd(), p.getExtraPartnerPriceSgdCents(), p.getExtraPartnerPriceEurCents(),
                p.getStudentBlockPriceVnd(), p.getStudentBlockPriceSgdCents(), p.getStudentBlockPriceEurCents(),
                p.getDiscountPercent(),
                p.getYearlyDiscountPercent(),
                p.getYearlyPriceVnd(), p.getYearlyPriceSgdCents(), p.getYearlyPriceEurCents(),
                p.discountedBaseVnd(), p.discountedBaseSgdCents(), p.discountedBaseEurCents(),
                p.discountedYearlyVnd(), p.discountedYearlySgdCents(), p.discountedYearlyEurCents(),
                p.getValidFrom(), p.getValidTo(), p.getNote(),
                p.getCreatedByUserId(), p.getCreatedAt(),
                active
        );
    }
}
