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
                    physicalUpload.getUploadedAt() != null ? physicalUpload.getUploadedAt().toString() : null,
                    physicalUpload.getFilePath()
            );
        } else if (currentStage >= 5) {
             physicalRes = new PhysicalContractUploadResponse(false, null, null, null, null);
        }

        return ResponseEntity.ok(new JourneyStatusResponse(
                currentStage,
                allAccepted,
                docs,
                physicalRes,
                "127.0.0.1",
                investor.getProductLine(),
                buildSteps(investor.getProductLine(), currentStage,
                        investor.getCountersignedAt() != null, investor.getPartnerId() != null,
                        investor.isJourneyCompleted()),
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
     * currentStage (1..5, nội bộ gate NDA/contract/upload) → step hành trình cấp cao.
     *
     * <p>FRANCHISE dùng mốc DỮ LIỆU THẬT thay vì ánh xạ tỉ lệ tuyến tính (bug cũ: stage 4 =
     * ĐANG KÝ hợp đồng nhưng công thức {@code ceil(stage*5/5)=4} lại tô sáng bước 4
     * "Thiết lập dữ liệu & website" — investor thấy mình đang setup web trong khi thực ra
     * mới đang ký). Bốn tín hiệu rời rạc mình chắc chắn có:</p>
     * <ul>
     *   <li>{@code stage>=4} — đã vào màn ký hợp đồng (ContractSection).</li>
     *   <li>{@code countersigned} — MoovPark đã ký/đóng dấu → hợp đồng đủ 2 chữ ký.</li>
     *   <li>{@code hasTenant} (partnerId != null) — đã khởi tạo tenant → bắt đầu thiết lập
     *       dữ liệu/website.</li>
     * </ul>
     * <p>Ba mốc cuối vòng đời (đào tạo, data/web, go-live) CHƯA có model dữ liệu đo "đã xong"
     * ngoài {@code hasTenant} — nên "Sẵn sàng vận hành" cố tình để {@code upcoming} cho tới
     * khi có tín hiệu vận hành thật, thà trung thực còn hơn fake "done".</p>
     *
     * <p>LICENSING giữ ánh xạ tỉ lệ cũ (4 mốc, chưa có complaint + thiếu tín hiệu tài
     * chính/thi công riêng để map chính xác) — xem PORTAL_FLOW_HARDENING_PLAN.md mục P9.</p>
     */
    private List<JourneyStepResponse> buildSteps(String productLine, int currentStage,
                                                 boolean countersigned, boolean hasTenant, boolean journeyCompleted) {
        boolean isFranchise = "MOOVOS_FRANCHISE".equals(productLine);
        if (isFranchise) {
            return buildFranchiseSteps(currentStage, countersigned, hasTenant, journeyCompleted);
        }

        String[] keys = LICENSING_STEP_KEYS;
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

    /**
     * 5 mốc franchise ↔ "phase" tính từ mốc thật:
     *   phase 0 = tiền hợp đồng (đọc NDA/Terms, demo)     → bước 1 current
     *   phase 1 = đang ký hợp đồng                          → bước 2 current
     *   phase 2 = đã ký 2 bên, chưa có tenant                → bước 3 current
     *   phase 3 = đã có tenant (đang thiết lập data/web)     → bước 4 current
     *   phase 4 = admin đã xác nhận go-live (POST .../journey/go-live) → bước 5 done
     *
     * WHY go-live cần admin xác nhận tay: không có tín hiệu tự động nào đo được "đào tạo
     * xong + website/data đã setup xong" — 2 việc đó xảy ra ngoài hệ thống portal (buổi
     * đào tạo trực tiếp, cấu hình tenant thủ công). Fake "done" theo suy đoán còn tệ hơn
     * để admin tự bấm khi thực sự xong.
     */
    private List<JourneyStepResponse> buildFranchiseSteps(int currentStage, boolean countersigned,
                                                           boolean hasTenant, boolean journeyCompleted) {
        int phase;
        if (journeyCompleted) phase = 4;
        else if (hasTenant) phase = 3;
        else if (countersigned) phase = 2;
        else if (currentStage >= 4) phase = 1;
        else phase = 0;

        List<JourneyStepResponse> steps = new ArrayList<>(FRANCHISE_STEP_KEYS.length);
        for (int i = 1; i <= FRANCHISE_STEP_KEYS.length; i++) {
            String status;
            if (i - 1 < phase) status = "done";
            else if (i - 1 == phase) status = (journeyCompleted && i == FRANCHISE_STEP_KEYS.length) ? "done" : "current";
            else status = "upcoming";
            steps.add(new JourneyStepResponse(i, FRANCHISE_STEP_KEYS[i - 1], status));
        }
        return steps;
    }
}
