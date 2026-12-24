package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.services.signing.SignedDocumentService;
import java.io.IOException;
import java.util.Base64;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentPayment;
import com.moovpark.moovparkbackend.models.PhysicalContractUpload;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.InvestmentPaymentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PhysicalContractUploadRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.portal.InvestmentAccessGuard;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Việc của SYSTEM_ACCOUNTANT trong luồng đầu tư — xem PORTAL_SALES_TERRITORY_PLAN.md
 * mục C2–C4. Tách khỏi {@code AdminInvestmentController} (gate ADMIN+SALES) vì đây là
 * quyền của accountant, không phải sales.
 */
@RestController
@RequestMapping("/api/admin/investments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN','SYSTEM_ACCOUNTANT')")
public class AdminInvestmentFinanceController {

    private final InvestmentRepository investmentRepository;
    private final InvestmentPaymentRepository paymentRepository;
    private final PhysicalContractUploadRepository physicalUploadRepository;
    private final FileService fileService;
    private final InvestmentDocumentAcceptanceRepository acceptances;
    private final SignedDocumentService signedDocuments;
    private final ApplicationEventPublisher eventPublisher;
    private final InvestmentAccessGuard accessGuard;

    @Value("${app.portal.countersign-seal-url:}")
    private String defaultSealUrl;

    private ResponseEntity<Map<String, Object>> forbiddenResponse() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("success", false, "message", "You are not assigned to this investment."));
    }

    // ──────────────────── C2 — Duyệt tài chính (chặn trước approve) ────────────────────

    public record FinanceReviewRequest(@NotNull Boolean approved, String note) {}

    @PostMapping("/{id}/finance-review")
    public ResponseEntity<?> financeReview(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody FinanceReviewRequest request,
                                            @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        // WHY chỉ SUBMITTED (không nhận REJECTED nữa — P9): hồ sơ đã bị từ chối
        // hồ sơ không còn "chờ duyệt tài chính", cho kế toán duyệt tài chính nó gây
        // nhiễu số liệu và khiến kế toán tưởng hồ sơ còn sống.
        if (!"SUBMITTED".equalsIgnoreCase(investment.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "The profile is not pending review."));
        }

        investment.setFinanceStatus(request.approved() ? "APPROVED" : "REJECTED");
        investment.setFinanceReviewedBy(user != null ? Long.valueOf(user.getId()) : null);
        investment.setFinanceReviewedAt(LocalDateTime.now());
        investment.setFinanceReviewNote(request.note());
        investmentRepository.save(investment);

        eventPublisher.publishEvent(new PortalNotificationEvent(
                id,
                request.approved() ? PortalNotificationType.FINANCE_APPROVED : PortalNotificationType.FINANCE_REJECTED,
                Map.of("note", request.note() != null ? request.note() : "")));

        return ResponseEntity.ok(Map.of("success", true, "financeStatus", investment.getFinanceStatus()));
    }

    // ──────────────────── C3 — Countersign hợp đồng phía MoovPark ────────────────────
    // Con dấu công ty là ảnh CẤU HÌNH SẴN (property), không vẽ tay mỗi lần — vẽ tay
    // mỗi lần vừa phiền vừa yếu về pháp lý (chữ ký không nhất quán giữa các hợp đồng).

    public record CountersignRequest(String sealUrl) {}

    @PostMapping("/{id}/countersign")
    public ResponseEntity<?> countersign(@PathVariable Integer id, @RequestBody(required = false) CountersignRequest request,
                                          @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        // PortalContractController.signContract() đặt currentStage=5 khi investor e-sign xong.
        if (investment.getCurrentStage() < 5) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false, "message", "The investor has not signed the e-contract yet."));
        }

        String sealUrl = request != null && request.sealUrl() != null && !request.sealUrl().isBlank()
                ? request.sealUrl() : defaultSealUrl;

        applyCountersign(investment, user, sealUrl);
        storeCountersigned(investment, null);
        return ResponseEntity.ok(Map.of("success", true));
    }

    /**
     * Countersign bằng chữ ký vẽ tay (canvas) — giống hệt cách investor e-sign ở
     * Stage 4 (xem SignatureModal.tsx phía portal), thay vì dùng con dấu cấu hình sẵn.
     * FE convert canvas.toDataURL() → Blob rồi gửi multipart, KHÔNG gửi base64 qua JSON
     * (giữ endpoint nhất quán kiểu multipart với physical-contract/upload ở trên).
     */
    @PostMapping("/{id}/countersign/draw")
    public ResponseEntity<?> countersignWithDrawnSignature(@PathVariable Integer id, @RequestParam("file") MultipartFile file,
                                                            @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        if (investment.getCurrentStage() < 5) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false, "message", "The investor has not signed the e-contract yet."));
        }

        String sealUrl = fileService.saveFile(file, "investor/seals");
        applyCountersign(investment, user, sealUrl);
        storeCountersigned(investment, imageUri(file));
        return ResponseEntity.ok(Map.of("success", true));
    }

    /** Ký tay trên Portal: dựng lại bản đã ký có xác nhận của MoovPark. Hợp đồng DocuSign tự có bản của nó. */
    private void storeCountersigned(Investment investment, String sealUri) {
        acceptances.findByInvestmentIdAndDocumentCodeIgnoreCase(investment.getId(), "CONTRACT")
                .ifPresent(signature -> signedDocuments.storeDrawn(investment, signature, sealUri));
    }

    private static String imageUri(MultipartFile file) {
        try {
            String type = file.getContentType();
            if (!"image/png".equals(type) && !"image/jpeg".equals(type)) return null;
            return "data:" + type + ";base64," + Base64.getEncoder().encodeToString(file.getBytes());
        } catch (IOException e) {
            return null;
        }
    }

    private void applyCountersign(Investment investment, User user, String sealUrl) {
        investment.setCountersignedBy(user != null ? Long.valueOf(user.getId()) : null);
        investment.setCountersignedAt(LocalDateTime.now());
        investment.setCountersignSealUrl(sealUrl);
        investmentRepository.save(investment);

        eventPublisher.publishEvent(new PortalNotificationEvent(investment.getId(), PortalNotificationType.CONTRACT_COUNTERSIGNED));
    }

    // ──────────────────── C3b — Admin/kế toán upload thay hợp đồng giấy đã ký ────────────────────
    // Case: investor gửi bản giấy qua bưu điện/email thay vì tự upload trong portal.
    // Mirror PortalContractController#uploadPhysicalContract (investor tự upload) — cùng
    // effect (upsert PhysicalContractUpload + advance stage 5→6), khác actor.

    @PostMapping("/{id}/physical-contract/upload")
    public ResponseEntity<?> uploadPhysicalContractOnBehalf(@PathVariable Integer id, @RequestParam("file") MultipartFile file,
                                                             @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        if (investment.getCurrentStage() < 5) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false, "message", "The investor has not signed the e-contract yet."));
        }

        String realUrl = fileService.saveFile(file, "investor/contracts");
        String originalName = file.getOriginalFilename();
        String extension = "";
        if (originalName != null && originalName.contains(".")) {
            extension = originalName.substring(originalName.lastIndexOf("."));
        }
        String storedName = realUrl.contains("/") ? realUrl.substring(realUrl.lastIndexOf("/") + 1) : realUrl;

        PhysicalContractUpload upload = physicalUploadRepository.findByInvestmentId(id).orElse(null);
        if (upload == null) {
            upload = new PhysicalContractUpload();
            upload.setInvestmentId(id);
            upload.setCreatedAt(LocalDateTime.now());
        }

        upload.setFilePath(realUrl);
        upload.setOriginalFileName(originalName);
        upload.setStoredFileName(storedName);
        upload.setFileExtension(extension);
        upload.setContentType(file.getContentType());
        upload.setFileSize(file.getSize());
        upload.setUploadedAt(LocalDateTime.now());
        upload.setUpdatedAt(LocalDateTime.now());
        upload.setStatus("PENDING_REVIEW");
        physicalUploadRepository.save(upload);

        eventPublisher.publishEvent(new PortalNotificationEvent(id, PortalNotificationType.PHYSICAL_CONTRACT_UPLOADED));

        return ResponseEntity.ok(Map.of("success", true, "message", "Signed paper contract uploaded"));
    }

    // ──────────────────── C4 — Thu tiền đầu tư ────────────────────

    public record CreatePaymentRequest(
            @NotBlank String kind,
            @NotNull BigDecimal amount,
            @NotBlank String currency,
            String paidAt,
            String proofUrl,
            String note
    ) {}

    @PostMapping("/{id}/payments")
    public ResponseEntity<?> createPayment(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody CreatePaymentRequest request,
                                            @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();

        InvestmentPayment payment = InvestmentPayment.builder()
                .investmentId(id)
                .kind(request.kind())
                .amount(request.amount())
                .currency(request.currency())
                .paidAt(request.paidAt() != null ? LocalDateTime.parse(request.paidAt()) : null)
                .proofUrl(request.proofUrl())
                .note(request.note())
                .recordedBy(user != null ? Long.valueOf(user.getId()) : null)
                .createdAt(LocalDateTime.now())
                .build();
        paymentRepository.save(payment);

        return ResponseEntity.status(HttpStatus.CREATED).body(payment);
    }
}
