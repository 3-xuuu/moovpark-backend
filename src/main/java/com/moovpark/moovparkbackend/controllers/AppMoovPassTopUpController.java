package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AppMoovPassTopUpRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpQuote;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.MoovPassTopUpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Phu huynh tu nap them buoi vao the Session Pass (Pha 3).
 *
 * <p>Truoc day {@code topUpSessions} chi staff bam duoc va so tien go tay. Gia da
 * co san o {@code center_key_configs.price_per_session} nen phu huynh tu mua duoc —
 * mon re nhat cua Pha 3 vi khong can bang gia moi, khong can migration.</p>
 */
@RestController
@RequestMapping("/api/app/moovpass")
@RequiredArgsConstructor
@Tag(name = "App - MoovPass Top-up", description = "Parent self-service session top-up (Pha 3)")
public class AppMoovPassTopUpController {

    private final MoovPassTopUpService topUpService;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "Bao gia nap them buoi cho 1 the — available=false kem ly do neu khong mua duoc")
    @GetMapping("/cards/{keyId}/top-up-quote")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<TopUpQuote> quote(
            @PathVariable Integer keyId,
            @RequestParam Integer parentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(topUpService.quote(keyId, parent.getId()));
    }

    /**
     * WHY khong nhan so tien tu client? — So tien luon do server nhan tu don gia trong
     * bang gia cua trung tam. Nhan so tien tu app la mo duong mua 10 buoi gia 1 dong.
     * Mirror dung {@code AppTuitionChargeController.createPaymentIntent}.
     */
    @Operation(summary = "Sinh link thanh toan de nap them buoi — amount do server tinh")
    @PostMapping("/cards/{keyId}/top-up-intent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<PaymentIntentResponse> createTopUpIntent(
            @PathVariable Integer keyId,
            @Valid @RequestBody AppMoovPassTopUpRequest request,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, request.parentId());
        return ResponseEntity.ok(
                topUpService.createTopUpIntent(keyId, parent.getId(), request.additionalSessions()));
    }
}
