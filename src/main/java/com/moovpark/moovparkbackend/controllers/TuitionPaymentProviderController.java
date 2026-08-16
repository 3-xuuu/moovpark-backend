package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SavePayOsRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPaymentProviderResponses.ProviderStatus;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Center tự kết nối vendor thu học phí (PayOS trước — xem
 * {@code services.payment.TuitionPaymentGateway} javadoc, HOÀN TOÀN tách
 * biệt {@code /api/payments/*} = subscription billing của MoovPark).
 *
 * WHY @PreAuthorize hasAnyRole('CENTER','COMPLEX') cho save/delete?
 * -> Mirror BankAccountController.pending/approve/reject: đây là thao tác
 *    CHẠM CREDENTIAL, chỉ root owner (không phải zone/branch delegate) —
 *    tránh 1 zone tự đổi vendor thu tiền của cả cây.
 */
@RestController
@RequestMapping("/api/partner/tuition-payment-provider")
@RequiredArgsConstructor
@Tag(name = "Partner - Tuition Payment Provider", description = "Per-tenant PayOS/SePay/Casso connection for tuition collection")
public class TuitionPaymentProviderController {

    private final TuitionPaymentProviderService providerService;
    private final PartnerService partnerService;

    @Operation(summary = "Trạng thái kết nối hiện tại (không lộ apiKey/checksumKey)")
    @GetMapping
    public ResponseEntity<ProviderStatus> getStatus(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(providerService.getStatus(getPartnerId(user)));
    }

    @Operation(summary = "Kết nối/cập nhật tài khoản PayOS")
    @PostMapping("/payos")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<Void> savePayOs(
            @Valid @RequestBody SavePayOsRequest request,
            @AuthenticationPrincipal User user) {
        providerService.savePayOs(getPartnerId(user), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Ngắt kết nối vendor hiện tại")
    @DeleteMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user) {
        providerService.delete(getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
