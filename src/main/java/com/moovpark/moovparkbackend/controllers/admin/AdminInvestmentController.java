package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.admin.AdminReviewRequest;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentJourney;
import com.moovpark.moovparkbackend.models.InvestmentStageLog;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentStageLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/investments")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminInvestmentController {

    private final InvestmentRepository investmentRepository;
    private final InvestmentJourneyRepository journeyRepository;
    private final InvestmentStageLogRepository stageLogRepository;
    private final com.moovpark.moovparkbackend.repositories.ContractNegotiationRequestRepository negotiationRepository;
    private final com.moovpark.moovparkbackend.repositories.PhysicalContractUploadRepository physicalUploadRepository;

    @GetMapping
    public ResponseEntity<?> listInvestments() {
        return ResponseEntity.ok(investmentRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getInvestment(@PathVariable Integer id) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) {
            return ResponseEntity.notFound().build();
        }
        var negotiations = negotiationRepository.findByInvestmentId(id);
        var physicalUpload = physicalUploadRepository.findByInvestmentId(id).orElse(null);
        
        return ResponseEntity.ok(Map.of(
            "investment", investment,
            "negotiations", negotiations,
            "physicalUpload", physicalUpload != null ? physicalUpload : Map.of()
        ));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<?> approveProfile(@PathVariable Integer id, @RequestBody(required = false) AdminReviewRequest request, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Investment not found"));
        }

        if (!"SUBMITTED".equalsIgnoreCase(investment.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Profile is not in Submitted status"));
        }

        LocalDateTime now = LocalDateTime.now();
        investment.setStatus("VERIFIED");
        investment.setVerifiedAt(now);

        InvestmentJourney journey = journeyRepository.findByInvestmentId(id).orElse(null);
        if (journey != null) {
            if (journey.getCurrentStage() == 2) {
                journey.setCurrentStage(3);
                journey.setStageUpdatedAt(now);
                investment.setCurrentStage(3);

                InvestmentStageLog advanceLog = new InvestmentStageLog();
                advanceLog.setInvestmentJourneyId(journey.getId());
                advanceLog.setStage(3);
                advanceLog.setAction("STAGE_ADVANCED");
                advanceLog.setPerformedBy(user != null ? user.getUsername() : "Admin");
                advanceLog.setIpAddress("127.0.0.1"); // TODO: get from request
                advanceLog.setUserAgent("System");
                advanceLog.setCreatedAt(now);
                stageLogRepository.save(advanceLog);
            }

            InvestmentStageLog approveLog = new InvestmentStageLog();
            approveLog.setInvestmentJourneyId(journey.getId());
            approveLog.setStage(journey.getCurrentStage());
            approveLog.setAction("PROFILE_APPROVED");
            approveLog.setPerformedBy(user != null ? user.getUsername() : "Admin");
            approveLog.setIpAddress("127.0.0.1");
            approveLog.setUserAgent("System");
            approveLog.setCreatedAt(now);
            stageLogRepository.save(approveLog);

            journey.setUpdatedAt(now);
            journeyRepository.save(journey);
        }

        investmentRepository.save(investment);

        // TODO: Send email notification to investor

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Profile approved successfully",
                "status", investment.getStatus(),
                "currentStage", journey != null ? journey.getCurrentStage() : 3
        ));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<?> rejectProfile(@PathVariable Integer id, @RequestBody AdminReviewRequest request, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Investment not found"));
        }

        if (!"SUBMITTED".equalsIgnoreCase(investment.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Profile is not in Submitted status"));
        }

        LocalDateTime now = LocalDateTime.now();
        investment.setStatus("REJECTED");

        InvestmentJourney journey = journeyRepository.findByInvestmentId(id).orElse(null);
        if (journey != null) {
            InvestmentStageLog rejectLog = new InvestmentStageLog();
            rejectLog.setInvestmentJourneyId(journey.getId());
            rejectLog.setStage(journey.getCurrentStage());
            rejectLog.setAction("PROFILE_REJECTED");
            rejectLog.setPerformedBy(user != null ? user.getUsername() : "Admin");
            rejectLog.setIpAddress("127.0.0.1");
            rejectLog.setUserAgent("System");
            rejectLog.setCreatedAt(now);
            stageLogRepository.save(rejectLog);

            journey.setUpdatedAt(now);
            journeyRepository.save(journey);
        }

        investmentRepository.save(investment);

        // TODO: Send email notification to investor with rejection reason

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Profile rejected",
                "status", investment.getStatus(),
                "currentStage", journey != null ? journey.getCurrentStage() : 2
        ));
    }
}
