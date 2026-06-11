package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PromoRequests.ValidatePromoRequest;
import com.moovpark.moovparkbackend.dto.response.PromoResponses.PromoValidation;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * PromoController — user nhập mã giảm giá để xem trước mức giảm trước khi thanh toán.
 *
 * WHY endpoint preview tách riêng checkout?
 * -> UX giống Shopee/Grab: user gõ mã + bấm "Áp dụng" thấy ngay số giảm TRƯỚC khi
 *    bấm thanh toán. Server vẫn re-validate + re-tính lần 2 trong prepareCheckout
 *    (không tin FE) nên preview chỉ là gợi ý hiển thị.
 */
@RestController
@RequestMapping("/api/subscription/promo")
@RequiredArgsConstructor
@Tag(name = "Promo", description = "Validate/preview promo code (authenticated Center)")
public class PromoController {

    private final SubscriptionService subscriptionService;
    private final PartnerService partnerService;

    @Operation(summary = "Validate + preview discount của 1 mã cho đơn hiện tại")
    @PostMapping("/validate")
    public ResponseEntity<PromoValidation> validate(
            @Valid @RequestBody ValidatePromoRequest request,
            @AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(subscriptionService.previewPromo(partnerId, request));
    }
}
