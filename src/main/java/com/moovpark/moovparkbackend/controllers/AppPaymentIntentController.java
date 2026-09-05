package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PaymentIntentForParentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.RegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AppPaymentIntentController — phụ huynh xem các khoản học phí đang chờ trả
 * (link do staff tạo qua {@code POST /api/partner/registrations/{id}/payment-intent}).
 * <p>
 * WHY controller riêng thay vì nhét vào AppRegistrationController: đối tượng
 * trả về là TuitionPaymentIntent (đa nguồn — REGISTRATION hiện tại, sẽ có
 * thêm nguồn khác), không phải RegistrationRequest — tách route để không khoá
 * cứng theo registration khi có nguồn mới (xem TuitionPaymentSourceType).
 */
@RestController
@RequestMapping("/api/app/payment-intents")
@RequiredArgsConstructor
@Tag(name = "App - Payment Intents", description = "Parent views pending tuition payment links (mobile app)")
public class AppPaymentIntentController {

    private final RegistrationService registrationService;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "Parent's pending tuition payment links (all children)")
    @GetMapping("/for-parent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<PaymentIntentForParentResponse>> getForParent(
            @RequestParam Integer parentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(registrationService.getPendingPaymentIntentsForParent(parent.getId()));
    }
}
