package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.ContractKind;
import com.moovpark.moovparkbackend.services.signing.SignedDocumentService;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.models.InvestmentJourney;
import com.moovpark.moovparkbackend.models.ContractNegotiationRequest;
import com.moovpark.moovparkbackend.models.PhysicalContractUpload;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.ContractNegotiationRequestRepository;
import com.moovpark.moovparkbackend.repositories.PhysicalContractUploadRepository;
import com.moovpark.moovparkbackend.services.portal.ContractPdfService;
import com.moovpark.moovparkbackend.services.portal.ContractTermsService;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

@RestController
@RequestMapping("/api/portal/contract")
@RequiredArgsConstructor
@Slf4j
public class PortalContractController {

    private final InvestmentRepository investmentRepository;
    private final InvestmentDocumentAcceptanceRepository documentAcceptanceRepository;
    private final InvestmentJourneyRepository journeyRepository;
    private final ContractNegotiationRequestRepository negotiationRequestRepository;
    private final PhysicalContractUploadRepository physicalUploadRepository;
    private final com.moovpark.moovparkbackend.services.FileService fileService;
    private final ApplicationEventPublisher eventPublisher;
    private final ContractPdfService contractPdfService;
    private final ContractTermsService contractTerms;
    private final ClientIpResolver ipResolver;
    private final SignedDocumentService signedDocuments;

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    @PostMapping("/sign")
    public ResponseEntity<?> signContract(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Investment investor = getCurrentInvestor();
        Integer investmentId = investor.getId();

        String signature = body.get("signature");
        if (signature == null || signature.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Signature is required"));
        }
        if (!SignedDocumentService.isDrawnImage(signature)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", "The signature must be a PNG or JPEG image"));
        }
        // Đã đối ứng thì nội dung, chữ ký và bằng chứng ký (thời điểm, IP) giữ nguyên.
        if (investor.getCountersignedAt() != null) {
            return ResponseEntity.status(409).body(Map.of(
                    "success", false, "message", "This contract has already been countersigned"));
        }

        // Thiếu thông tin thì dừng ở đây; đủ thì chốt nội dung cùng lúc với chữ ký.
        contractTerms.freeze(investor, body.get("locale"));
        investmentRepository.save(investor);

        String ip = ipResolver.resolve(request);
        String userAgent = ClientIpResolver.userAgent(request);

        InvestmentDocumentAcceptance contractDoc = documentAcceptanceRepository
                .findByInvestmentIdAndDocumentCodeIgnoreCase(investmentId, "CONTRACT")
                .orElse(null);

        if (contractDoc == null) {
            contractDoc = new InvestmentDocumentAcceptance();
            contractDoc.setInvestmentId(investmentId);
            contractDoc.setDocumentCode("CONTRACT");
            contractDoc.setViewed(true);
            contractDoc.setAccepted(true);
            contractDoc.setAcceptedAt(java.time.LocalDateTime.now());
            contractDoc.setSignatureImage(signature);
            contractDoc.setIpAddress(ip);
            contractDoc.setUserAgent(userAgent);
            documentAcceptanceRepository.save(contractDoc);
        } else {
            contractDoc.setAccepted(true);
            contractDoc.setAcceptedAt(java.time.LocalDateTime.now());
            contractDoc.setSignatureImage(signature);
            contractDoc.setIpAddress(ip);
            contractDoc.setUserAgent(userAgent);
            documentAcceptanceRepository.save(contractDoc);
        }
        
        // Investor da e-sign xong -> stage 5 la nguon chan ly de admin duoc countersign.
        // Phai set doc lap voi journey: neu investment chua co ban ghi InvestmentJourney,
        // investor van ky thanh cong nhung currentStage khong len 5 -> admin countersign
        // bi chan 409 "Investor chua ky hop dong dien tu".
        if (investor.getCurrentStage() < 5) {
            investor.setCurrentStage(5);
            investmentRepository.save(investor);
        }
        InvestmentJourney journey = journeyRepository.findByInvestmentId(investmentId).orElse(null);
        if (journey != null && journey.getCurrentStage() < 5) {
            journey.setCurrentStage(5);
            journeyRepository.save(journey);
        }

        signedDocuments.storeDrawn(investor, contractDoc, null);
        eventPublisher.publishEvent(new PortalNotificationEvent(investmentId, PortalNotificationType.CONTRACT_SIGNED));

        return ResponseEntity.ok(Map.of("success", true, "message", "Contract signed successfully"));
    }

    @PostMapping("/negotiate")
    public ResponseEntity<?> submitNegotiation(@jakarta.validation.Valid @RequestBody com.moovpark.moovparkbackend.dto.request.portal.NegotiationRequest request) {
        Investment investor = getCurrentInvestor();
        Integer investmentId = investor.getId();
        log.info("Negotiation request submitted by {}: {} - {}", investor.getEmail(), request.category(), request.title());
        
        ContractNegotiationRequest negotiation = new ContractNegotiationRequest();
        negotiation.setInvestmentId(investmentId);
        negotiation.setCategory(request.category());
        negotiation.setTitle(request.title());
        negotiation.setDetails(request.details());
        negotiation.setJustification(request.justification());
        negotiation.setPriority(request.priority());
        negotiation.setStatus("PENDING");
        negotiation.setCreatedAt(java.time.LocalDateTime.now());
        negotiationRequestRepository.save(negotiation);

        eventPublisher.publishEvent(new PortalNotificationEvent(
                investmentId, PortalNotificationType.CLAUSE_COMMENT_FROM_INVESTOR,
                Map.of("documentType", "contract",
                        "clauseRef", request.category() != null ? request.category() : "negotiation",
                        "body", request.title() + " — " + request.details())));

        return ResponseEntity.ok(Map.of("success", true, "message", "Negotiation request submitted successfully"));
    }

    @PostMapping("/physical-upload")
    public ResponseEntity<?> uploadPhysicalContract(@RequestParam("file") MultipartFile file) {
        Investment investor = getCurrentInvestor();
        Integer investmentId = investor.getId();
        log.info("Physical contract uploaded by {}", investor.getEmail());
        
        // Use real file service
        String realUrl = fileService.saveFile(file, "investor/contracts");
        String originalName = file.getOriginalFilename();
        String extension = "";
        if (originalName != null && originalName.contains(".")) {
            extension = originalName.substring(originalName.lastIndexOf("."));
        }
        String storedName = realUrl.contains("/") ? realUrl.substring(realUrl.lastIndexOf("/") + 1) : realUrl;
        
        PhysicalContractUpload upload = physicalUploadRepository.findByInvestmentId(investmentId).orElse(null);
        if (upload == null) {
            upload = new PhysicalContractUpload();
            upload.setInvestmentId(investmentId);
            upload.setCreatedAt(java.time.LocalDateTime.now());
        }
        
        upload.setFilePath(realUrl);
        upload.setOriginalFileName(originalName);
        upload.setStoredFileName(storedName);
        upload.setFileExtension(extension);
        upload.setContentType(file.getContentType());
        upload.setFileSize(file.getSize());
        upload.setUploadedAt(java.time.LocalDateTime.now());
        upload.setUpdatedAt(java.time.LocalDateTime.now());
        upload.setStatus("PENDING_REVIEW");
        physicalUploadRepository.save(upload);
        
        eventPublisher.publishEvent(new PortalNotificationEvent(investmentId, PortalNotificationType.PHYSICAL_CONTRACT_UPLOADED));

        return ResponseEntity.ok(Map.of("success", true, "message", "Physical contract uploaded successfully"));
    }

    /**
     * Trả "Chứng nhận chữ ký hợp đồng" (investor e-sign + MoovPark countersign, nếu đã có) —
     * KHÔNG phải văn bản hợp đồng gốc (văn bản gốc tải qua {@code /portal/documents}).
     * Sinh mới mỗi lần gọi nên luôn phản ánh trạng thái countersign mới nhất.
     */
    @GetMapping("/download")
    public ResponseEntity<byte[]> downloadContract(@RequestParam(defaultValue = "") String locale) {
        Investment investor = getCurrentInvestor();
        InvestmentDocumentAcceptance contractDoc = documentAcceptanceRepository
                .findByInvestmentIdAndDocumentCodeIgnoreCase(investor.getId(), "CONTRACT")
                .orElse(null);

        // Có bản hợp đồng đã ký thì trả bản đó; hồ sơ ký trước khi có lưu trữ chỉ có chứng nhận chữ ký.
        var signed = signedDocuments.latest(ContractKind.INVESTOR_CONTRACT, investor.getId());
        byte[] pdf = signed.orElseGet(() -> contractPdfService.renderSignatureCertificate(investor, contractDoc, locale));
        String fileName = (signed.isPresent() ? "MoovPark_Signed_Contract_" : "MoovPark_Signature_Certificate_")
                + investor.getId() + ".pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(pdf);
    }
}
