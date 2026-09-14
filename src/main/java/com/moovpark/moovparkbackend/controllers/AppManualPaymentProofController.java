package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.PaymentBankOption;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.ManualPaymentProofService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Phụ huynh chuyển khoản tay + upload ảnh khi trung tâm CHƯA connect cổng
 * thanh toán — fallback cho TUITION_CHARGE (màn Học phí) và MOOVPASS_TOPUP
 * (thẻ Session Pass đã staff duyệt giá). Staff xác nhận ở
 * {@code ManualPaymentProofController}.
 */
@RestController
@RequestMapping("/api/app/manual-payments")
@RequiredArgsConstructor
@Tag(name = "App - Manual Payment Proofs", description = "Parent bank-transfer fallback when no gateway is connected")
public class AppManualPaymentProofController {

    private final ManualPaymentProofService proofService;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "STK trung tâm để chuyển khoản — resolve theo center sở hữu nguồn")
    @GetMapping("/bank-accounts")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<PaymentBankOption>> listBankAccounts(
            @RequestParam String sourceType,
            @RequestParam Integer sourceRefId,
            @RequestParam Integer parentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(
                proofService.listBankAccounts(parseSourceType(sourceType), sourceRefId, parent.getId()));
    }

    /**
     * WHY multipart @RequestParam thay vì 1 JSON record? — Mirror
     * {@code AttendanceController.submitLeaveRequest}: cần gửi kèm file ảnh, JSON body
     * không mang được multipart. Số tiền KHÔNG nằm trong tham số nào — luôn đọc từ
     * chính nguồn (charge/request) ở tầng service, phụ huynh không tự khai được.
     */
    @Operation(summary = "Nộp ảnh chuyển khoản — vào PENDING chờ staff duyệt")
    @PostMapping(consumes = "multipart/form-data")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<ProofSummary> submit(
            @RequestParam String sourceType,
            @RequestParam Integer sourceRefId,
            @RequestParam Integer parentId,
            @RequestParam(required = false) Integer bankAccountIndex,
            @RequestParam(required = false) String note,
            // Người thực chuyển — PH tự khai (đợt A). senderName bắt buộc ở tầng service;
            // transferredAt là ISO-8601 local (yyyy-MM-ddTHH:mm) do <input type=datetime-local>.
            @RequestParam(required = false) String senderName,
            @RequestParam(required = false) String senderBank,
            @RequestParam(required = false) String senderAccountLast4,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime transferredAt,
            @RequestParam(required = false) String transferRef,
            @RequestParam(value = "file") MultipartFile file,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        var sender = PaymentSenderInfo.of(senderName, senderBank, senderAccountLast4, transferredAt, transferRef);
        return ResponseEntity.ok(proofService.submit(
                parseSourceType(sourceType), sourceRefId, parent.getId(), bankAccountIndex, note, sender, file));
    }

    @Operation(summary = "Lịch sử ảnh chuyển khoản đã nộp của phụ huynh")
    @GetMapping("/mine")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<ProofSummary>> listMine(
            @RequestParam Integer parentId,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(proofService.listForParent(parent.getId()));
    }

    /** WHY defensive parse: mobile có thể gửi string case-sensitive sai — mirror AttendanceController. */
    private TuitionPaymentSourceType parseSourceType(String raw) {
        try {
            return TuitionPaymentSourceType.valueOf(raw.trim().toUpperCase());
        } catch (Exception ex) {
            throw new BusinessException("sourceType không hợp lệ: " + raw);
        }
    }
}
