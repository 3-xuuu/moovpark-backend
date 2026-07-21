package com.moovpark.moovparkbackend.controllers.portal;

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
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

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

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    @PostMapping("/sign")
    public ResponseEntity<?> signContract(@RequestBody Map<String, String> body) {
        Investment investor = getCurrentInvestor();
        Integer investmentId = investor.getId();
        
        String signature = body.get("signature");
        if (signature == null || signature.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Signature is required"));
        }
        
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
            documentAcceptanceRepository.save(contractDoc);
        } else {
            contractDoc.setAccepted(true);
            contractDoc.setAcceptedAt(java.time.LocalDateTime.now());
            documentAcceptanceRepository.save(contractDoc);
        }
        
        InvestmentJourney journey = journeyRepository.findByInvestmentId(investmentId).orElse(null);
        if (journey != null && journey.getCurrentStage() < 5) {
            journey.setCurrentStage(5);
            journeyRepository.save(journey);
            investor.setCurrentStage(5);
            investmentRepository.save(investor);
        }

        eventPublisher.publishEvent(new PortalNotificationEvent(investmentId, PortalNotificationType.CONTRACT_SIGNED));

        return ResponseEntity.ok(Map.of("success", true, "message", "Contract signed successfully"));
    }

    @PostMapping("/negotiate")
    public ResponseEntity<?> submitNegotiation(@RequestBody com.moovpark.moovparkbackend.dto.request.portal.NegotiationRequest request) {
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
        
        InvestmentJourney journey = journeyRepository.findByInvestmentId(investmentId).orElse(null);
        if (journey != null && journey.getCurrentStage() == 5) {
            journey.setCurrentStage(6);
            journey.setCompleted(true);
            journeyRepository.save(journey);
            
            investor.setCurrentStage(6);
            investor.setJourneyCompleted(true);
            investmentRepository.save(investor);
        }

        eventPublisher.publishEvent(new PortalNotificationEvent(investmentId, PortalNotificationType.PHYSICAL_CONTRACT_UPLOADED));

        return ResponseEntity.ok(Map.of("success", true, "message", "Physical contract uploaded successfully"));
    }

    @GetMapping("/download")
    public ResponseEntity<?> downloadContract() {
        // In a real system, we would fetch the signed URL or file stream from S3
        // For now, we return a success message with a redirect or direct download path
        // For this demo, let's assume the template is in /docs/Franchise_Agreement_Template.pdf
        return ResponseEntity.ok(Map.of(
            "success", true, 
            "url", "/documents/Master_Licensing_Agreement.pdf",
            "fileName", "MoovPark_Franchise_Agreement.pdf"
        ));
    }
}
