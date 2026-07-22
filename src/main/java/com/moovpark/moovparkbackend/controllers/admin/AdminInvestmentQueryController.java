package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ContractNegotiationRequestRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentPaymentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentTimelineMilestoneRepository;
import com.moovpark.moovparkbackend.repositories.PhysicalContractUploadRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentCommentRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentVersionRepository;
import com.moovpark.moovparkbackend.services.portal.ContractPdfService;
import com.moovpark.moovparkbackend.services.portal.InvestmentAccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

/**
 * Mọi GET của investment tách khỏi {@code AdminInvestmentController} (chỉ mutation)
 * — xem PORTAL_SALES_TERRITORY_PLAN.md mục C1.
 *
 * WHY tách thay vì nới {@code @PreAuthorize} class-level của controller mutation rồi
 * vá method-level: giữ class-level hẹp thì method mutation MỚI thêm sau mặc định an
 * toàn (không role nào lọt qua vì quên annotate). Nới class-level rồi vá từng
 * method dễ quên 1 lần → accountant duyệt/sửa được hồ sơ dù chỉ nên đọc.
 */
@RestController
@RequestMapping("/api/admin/investments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN','SYSTEM_SALES','SYSTEM_ACCOUNTANT')")
public class AdminInvestmentQueryController {

    private final InvestmentRepository investmentRepository;
    private final ContractNegotiationRequestRepository negotiationRepository;
    private final PhysicalContractUploadRepository physicalUploadRepository;
    private final InvestmentTimelineMilestoneRepository milestoneRepository;
    private final PortalDocumentCommentRepository commentRepository;
    private final PortalDocumentVersionRepository documentVersionRepository;
    private final InvestmentPaymentRepository paymentRepository;
    private final InvestmentDocumentAcceptanceRepository documentAcceptanceRepository;
    private final ContractPdfService contractPdfService;
    private final InvestmentAccessGuard accessGuard;

    private static final Set<String> ALLOWED_DOC_TYPES = Set.of("nda", "terms", "contract");

    private ResponseEntity<Map<String, Object>> forbiddenResponse() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("success", false, "message", "Bạn không được phân công phụ trách đầu tư này."));
    }

    @GetMapping
    public ResponseEntity<?> listInvestments(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(accessGuard.filterForUser(investmentRepository.findAll(), user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getInvestment(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();

        var negotiations = negotiationRepository.findByInvestmentId(id);
        var physicalUpload = physicalUploadRepository.findByInvestmentId(id).orElse(null);

        return ResponseEntity.ok(Map.of(
                "investment", investment,
                "negotiations", negotiations,
                "physicalUpload", physicalUpload != null ? physicalUpload : Map.of()
        ));
    }

    @GetMapping("/{id}/timeline")
    public ResponseEntity<?> getTimeline(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(milestoneRepository.findByInvestmentIdOrderBySortOrder(id));
    }

    @GetMapping("/{id}/comments/{type}")
    public ResponseEntity<?> listComments(@PathVariable Integer id, @PathVariable String type, @AuthenticationPrincipal User user) {
        if (!ALLOWED_DOC_TYPES.contains(type)) return ResponseEntity.badRequest().build();
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(commentRepository.findByInvestmentIdAndDocumentTypeOrderByCreatedAtAsc(id, type));
    }

    @GetMapping("/{id}/documents/{type}/versions")
    public ResponseEntity<?> listVersions(@PathVariable Integer id, @PathVariable String type, @AuthenticationPrincipal User user) {
        if (!ALLOWED_DOC_TYPES.contains(type)) return ResponseEntity.badRequest().build();
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(documentVersionRepository.findByInvestmentIdAndDocumentTypeOrderByVersionNoDesc(id, type));
    }

    @GetMapping("/{id}/payments")
    public ResponseEntity<?> listPayments(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(paymentRepository.findByInvestmentIdOrderByCreatedAtDesc(id));
    }

    /** Chứng nhận chữ ký (investor + MoovPark nếu đã countersign) — admin/sales/accountant xem lại. */
    @GetMapping("/{id}/contract/signature-certificate")
    public ResponseEntity<?> downloadSignatureCertificate(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (accessGuard.forbidden(investment, user)) return forbiddenResponse();

        InvestmentDocumentAcceptance contractDoc = documentAcceptanceRepository
                .findByInvestmentIdAndDocumentCodeIgnoreCase(id, "CONTRACT")
                .orElse(null);
        byte[] pdf = contractPdfService.renderSignatureCertificate(investment, contractDoc);
        String fileName = "MoovPark_Signature_Certificate_" + id + ".pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(pdf);
    }
}
