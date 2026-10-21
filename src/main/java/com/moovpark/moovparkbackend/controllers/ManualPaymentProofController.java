package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofSummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofPage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.ManualPaymentProofService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Staff duyệt/từ chối ảnh chuyển khoản tay của phụ huynh — fallback khi trung
 * tâm CHƯA connect cổng thanh toán (docs/TUITION_PLAN.md).
 *
 * <p>Route nằm trong {@code MANUAL_PAYMENT_ROUTES} (Endpoints.java) — RECEPTION
 * duyệt ở quầy, ACCOUNTANT đối chiếu sổ sách, cả hai đều hợp lý cho việc này.</p>
 */
@RestController
@RequestMapping("/api/partner/manual-payment-proofs")
@RequiredArgsConstructor
@Tag(name = "Partner - Manual Payment Proofs", description = "Staff review of parent-submitted bank transfer proofs")
public class ManualPaymentProofController {

    private final ManualPaymentProofService proofService;
    private final PartnerService partnerService;
    private final FinanceSettingsService financeSettingsService;

    @Operation(summary = "Đợt B: hàng chờ + lịch sử, tab/tìm/phân trang")
    @GetMapping
    public ResponseEntity<ProofPage> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal User user) {
        ManualPaymentProofStatus st = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                st = ManualPaymentProofStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new BusinessException("Invalid status: " + status);
            }
        }
        return ResponseEntity.ok(proofService.listForStaff(getPartnerId(user), st, q, page, size));
    }

    @Operation(summary = "Hàng chờ duyệt (status=PENDING) của center")
    @GetMapping("/pending")
    public ResponseEntity<List<ProofSummary>> listPending(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(proofService.listPendingForPartner(getPartnerId(user)));
    }

    @Operation(summary = "Xác nhận đã nhận tiền — áp side-effect (settle charge / cộng buổi)")
    @PostMapping("/{id}/confirm")
    public ResponseEntity<ProofSummary> confirm(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        financeSettingsService.assertCanConfirmPayments(user);
        return ResponseEntity.ok(proofService.confirm(id, getPartnerId(user), user.getId()));
    }

    @Operation(summary = "Từ chối — phụ huynh nộp lại được")
    @PostMapping("/{id}/reject")
    public ResponseEntity<ProofSummary> reject(
            @PathVariable Integer id,
            @RequestParam String reason,
            @AuthenticationPrincipal User user) {
        financeSettingsService.assertCanConfirmPayments(user);
        return ResponseEntity.ok(proofService.reject(id, getPartnerId(user), user.getId(), reason));
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
