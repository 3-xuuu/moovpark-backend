package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.response.portal.DocumentStatusResponse;
import com.moovpark.moovparkbackend.dto.response.portal.JourneyDocumentsResponse;
import com.moovpark.moovparkbackend.dto.response.portal.JourneyStatusResponse;
import com.moovpark.moovparkbackend.dto.response.portal.PhysicalContractUploadResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentJourney;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.models.PhysicalContractUpload;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.PhysicalContractUploadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/portal/journey")
@RequiredArgsConstructor
public class PortalJourneyController {

    private final InvestmentRepository investmentRepository;
    private final InvestmentJourneyRepository journeyRepository;
    private final InvestmentDocumentAcceptanceRepository documentAcceptanceRepository;
    private final PhysicalContractUploadRepository physicalUploadRepository;

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    @GetMapping("/status")
    public ResponseEntity<JourneyStatusResponse> getJourneyStatus() {
        Investment investor = getCurrentInvestor();
        Integer investmentId = investor.getId();
        
        InvestmentJourney journey = journeyRepository.findByInvestmentId(investmentId).orElse(null);
        int currentStage = journey != null ? journey.getCurrentStage() : 1;
        boolean isCompleted = journey != null && journey.isCompleted();
        
        var documents = documentAcceptanceRepository.findByInvestmentId(investmentId);
        
        var ndaDoc = documents.stream().filter(x -> "nda".equalsIgnoreCase(x.getDocumentCode())).findFirst().orElse(null);
        var termsDoc = documents.stream().filter(x -> "terms".equalsIgnoreCase(x.getDocumentCode())).findFirst().orElse(null);
        var contractDoc = documents.stream().filter(x -> "contract".equalsIgnoreCase(x.getDocumentCode())).findFirst().orElse(null);
        
        PhysicalContractUpload physicalUpload = physicalUploadRepository.findByInvestmentId(investmentId).orElse(null);
        
        boolean allAccepted = (ndaDoc != null && ndaDoc.isAccepted()) && (termsDoc != null && termsDoc.isAccepted());
        
        DocumentStatusResponse nda = new DocumentStatusResponse(
                ndaDoc != null && ndaDoc.isViewed(),
                ndaDoc != null && ndaDoc.isAccepted(),
                ndaDoc != null && ndaDoc.getViewedAt() != null ? ndaDoc.getViewedAt().toString() : null,
                ndaDoc != null && ndaDoc.getAcceptedAt() != null ? ndaDoc.getAcceptedAt().toString() : null
        );
        
        DocumentStatusResponse terms = new DocumentStatusResponse(
                termsDoc != null && termsDoc.isViewed(),
                termsDoc != null && termsDoc.isAccepted(),
                termsDoc != null && termsDoc.getViewedAt() != null ? termsDoc.getViewedAt().toString() : null,
                termsDoc != null && termsDoc.getAcceptedAt() != null ? termsDoc.getAcceptedAt().toString() : null
        );
        
        DocumentStatusResponse contract = new DocumentStatusResponse(
                contractDoc != null && contractDoc.isViewed(),
                contractDoc != null && contractDoc.isAccepted(),
                contractDoc != null && contractDoc.getViewedAt() != null ? contractDoc.getViewedAt().toString() : null,
                contractDoc != null && contractDoc.getAcceptedAt() != null ? contractDoc.getAcceptedAt().toString() : null
        );
        
        JourneyDocumentsResponse docs = new JourneyDocumentsResponse(nda, terms, contract);
        
        PhysicalContractUploadResponse physicalRes = null;
        if (physicalUpload != null) {
            physicalRes = new PhysicalContractUploadResponse(
                    true,
                    physicalUpload.getOriginalFileName(),
                    String.valueOf(physicalUpload.getFileSize()),
                    physicalUpload.getUploadedAt() != null ? physicalUpload.getUploadedAt().toString() : null
            );
        } else if (currentStage >= 5) {
             physicalRes = new PhysicalContractUploadResponse(false, null, null, null);
        }

        return ResponseEntity.ok(new JourneyStatusResponse(
                currentStage,
                allAccepted,
                docs,
                physicalRes,
                "127.0.0.1"
        ));
    }
}
