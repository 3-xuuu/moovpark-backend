package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.models.InvestmentJourney;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/portal/document")
@RequiredArgsConstructor
public class PortalDocumentController {

    private final InvestmentRepository investmentRepository;
    private final InvestmentDocumentAcceptanceRepository documentAcceptanceRepository;
    private final InvestmentJourneyRepository journeyRepository;
    private final ClientIpResolver ipResolver;

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    @PostMapping("/{type}/view")
    public ResponseEntity<?> markDocumentViewed(@PathVariable String type) {
        Investment investor = getCurrentInvestor();
        Integer investmentId = investor.getId();
        
        String documentCode = type.toUpperCase();
        if (!documentCode.equals("NDA") && !documentCode.equals("TERMS") && !documentCode.equals("CONTRACT")) {
             return ResponseEntity.badRequest().body(Map.of("error", "Invalid document code"));
        }

        InvestmentDocumentAcceptance doc = documentAcceptanceRepository
                .findByInvestmentIdAndDocumentCodeIgnoreCase(investmentId, documentCode)
                .orElse(null);

        if (doc == null) {
            doc = new InvestmentDocumentAcceptance();
            doc.setInvestmentId(investmentId);
            doc.setDocumentCode(documentCode);
            doc.setViewed(true);
            doc.setAccepted(false);
            doc.setViewedAt(java.time.LocalDateTime.now());
            documentAcceptanceRepository.save(doc);
        } else if (!doc.isViewed()) {
            doc.setViewed(true);
            doc.setViewedAt(java.time.LocalDateTime.now());
            documentAcceptanceRepository.save(doc);
        }

        return ResponseEntity.ok(Map.of("success", true, "message", "Document " + type + " marked as viewed"));
    }

    @PostMapping("/accept")
    public ResponseEntity<?> acceptDocuments(HttpServletRequest http) {
        Investment investor = getCurrentInvestor();
        Integer investmentId = investor.getId();
        
        var documents = documentAcceptanceRepository.findByInvestmentId(investmentId);
        var ndaDoc = documents.stream().filter(x -> "NDA".equalsIgnoreCase(x.getDocumentCode())).findFirst().orElse(null);
        var termsDoc = documents.stream().filter(x -> "TERMS".equalsIgnoreCase(x.getDocumentCode())).findFirst().orElse(null);
        
        if (ndaDoc == null || !ndaDoc.isViewed() || 
            termsDoc == null || !termsDoc.isViewed()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please view all documents before confirming"));
        }
        
        if (ndaDoc.isAccepted() && termsDoc.isAccepted()) {
             return ResponseEntity.ok(Map.of("success", true, "message", "Agreement already confirmed"));
        }
        
        // Màn hình cam kết ghi lại thời gian và địa chỉ IP của lần đồng ý này, nên phải lưu cả hai.
        // ClientIpResolver chỉ tin X-Forwarded-For khi request đến từ proxy của mình: khách tự gửi header không đổi được IP.
        String ip = ipResolver.resolve(http);
        // Cột chỉ chứa 255 ký tự; User-Agent dài hơn (trình duyệt trong app) không được làm hỏng việc đồng ý.
        String userAgent = http.getHeader("User-Agent");
        if (userAgent != null && userAgent.length() > 255) userAgent = userAgent.substring(0, 255);
        var acceptedAt = java.time.LocalDateTime.now();
        for (var doc : java.util.List.of(ndaDoc, termsDoc)) {
            doc.setAccepted(true);
            doc.setAcceptedAt(acceptedAt);
            doc.setIpAddress(ip);
            doc.setUserAgent(userAgent);
        }
        documentAcceptanceRepository.saveAll(java.util.List.of(ndaDoc, termsDoc));
        
        InvestmentJourney journey = journeyRepository.findByInvestmentId(investmentId).orElse(null);
        if (journey != null && journey.getCurrentStage() == 3) {
            journey.setCurrentStage(4);
            journeyRepository.save(journey);
            
            investor.setCurrentStage(4);
            investmentRepository.save(investor);
        }

        return ResponseEntity.ok(Map.of("success", true, "message", "Documents accepted successfully"));
    }
}
