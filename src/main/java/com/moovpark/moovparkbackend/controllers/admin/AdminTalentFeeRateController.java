package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.talentwallet.TalentFeeRateService;
import com.moovpark.moovparkbackend.services.talentwallet.TalentFeeRateService.Settings;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Admin MoovPark chỉnh mức phí Talent: mức mặc định và mức riêng từng trung tâm gốc. Nằm dưới
 * {@code /api/admin/talent/**} (Endpoints.SYSTEM_ADMIN_ROUTES).
 */
@RestController
@RequestMapping("/api/admin/talent/fee-rates")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Talent fee rates", description = "Mức phí Talent do admin MoovPark đặt")
public class AdminTalentFeeRateController {

    private final TalentFeeRateService service;

    /** Basis point: 500 = 5%. */
    public record RateRequest(@NotNull @Min(0) @Max(TalentFeeRateService.MAX_BPS) Integer feeRateBps) {}

    @Operation(summary = "[ADMIN] Mức phí mặc định và các mức riêng")
    @GetMapping
    public ResponseEntity<Settings> get() {
        return ResponseEntity.ok(service.settings());
    }

    @Operation(summary = "[ADMIN] Đặt mức phí mặc định (áp cho gia sư giao từ nay)")
    @PutMapping("/default")
    public ResponseEntity<Settings> setDefault(@Valid @RequestBody RateRequest request, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.setDefault(request.feeRateBps(), user.getId()));
    }

    @Operation(summary = "[ADMIN] Đặt mức phí riêng cho một trung tâm gốc")
    @PutMapping("/partners/{partnerId}")
    public ResponseEntity<Settings> setForPartner(@PathVariable Integer partnerId, @Valid @RequestBody RateRequest request,
                                                  @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.setForPartner(partnerId, request.feeRateBps(), user.getId()));
    }

    @Operation(summary = "[ADMIN] Bỏ mức riêng, trung tâm quay về mức mặc định")
    @DeleteMapping("/partners/{partnerId}")
    public ResponseEntity<Settings> clearForPartner(@PathVariable Integer partnerId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.clearForPartner(partnerId, user.getId()));
    }
}
