package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.response.portal.DocumentStatusResponse;
import com.moovpark.moovparkbackend.dto.response.portal.JourneyDocumentsResponse;
import com.moovpark.moovparkbackend.dto.response.portal.JourneyStatusResponse;
import com.moovpark.moovparkbackend.dto.response.portal.JourneyStepResponse;
import com.moovpark.moovparkbackend.dto.response.portal.PhysicalContractUploadResponse;

import java.util.ArrayList;
import java.util.List;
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
                "127.0.0.1",
                investor.getProductLine(),
                buildSteps(investor.getProductLine(), currentStage, investor.getCountersignedAt() != null),
                investor.getCountersignedAt() != null ? investor.getCountersignedAt().toString() : null
        ));
    }

    /** Khoá bước cho từng nhánh — phải khớp config/portal-tracks.ts phía FE. */
    private static final String[] LICENSING_STEP_KEYS = {
            "profile_review", "financial_alignment", "contract_negotiation", "design_construction"
    };
    private static final String[] FRANCHISE_STEP_KEYS = {
            "capability_review", "signing", "training_handover", "data_website_setup", "go_live"
    };

    /**
     * currentStage (1..5, nội bộ gate NDA/contract/upload) → step hành trình cấp cao (4 hoặc 5 mốc,
     * hiển thị ở JourneyTracker/sidebar). Ánh xạ tỉ lệ v1 — sẽ tinh chỉnh khi có model dữ liệu
     * riêng cho "thống nhất tài chính"/"đào tạo" (GĐ3/4 kế hoạch portal).
     *
     * WHY countersigned làm mốc cuối "done" thay vì để nguyên "current": stage=5 là mốc cao
     * nhất hiện có (không thêm stage 6 — currentStage đang bị 5-6 chỗ so sánh `>= 5`, thêm
     * giá trị mới là tự rước regression), nên mốc cuối forever "current" kể cả sau khi
     * MoovPark đã ký/đóng dấu — investor nhìn thanh tiến trình y hệt lúc chưa ký dù mail đã
     * báo xong. Xem PORTAL_FLOW_HARDENING_PLAN.md mục P9.
     */
    private List<JourneyStepResponse> buildSteps(String productLine, int currentStage, boolean countersigned) {
        String[] keys = "MOOVOS_FRANCHISE".equals(productLine) ? FRANCHISE_STEP_KEYS : LICENSING_STEP_KEYS;
        int total = keys.length;
        int currentIndex = Math.min(total, Math.max(1, (int) Math.ceil(currentStage * total / 5.0)));

        List<JourneyStepResponse> steps = new ArrayList<>(total);
        for (int i = 1; i <= total; i++) {
            String status;
            if (i < currentIndex) status = "done";
            else if (i == currentIndex) status = (countersigned && i == total) ? "done" : "current";
            else status = "upcoming";
            steps.add(new JourneyStepResponse(i, keys[i - 1], status));
        }
        return steps;
    }
}
