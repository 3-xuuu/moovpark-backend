package com.moovpark.moovparkbackend.controllers.portal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.portal.UpdateProfileRequest;
import com.moovpark.moovparkbackend.dto.response.portal.InvestorProfileFullResponse;
import com.moovpark.moovparkbackend.dto.response.portal.ProfileStatusResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/portal/profile")
@RequiredArgsConstructor
public class PortalProfileController {

    private final InvestmentRepository investmentRepository;
    private final com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository journeyRepository;
    private final com.moovpark.moovparkbackend.repositories.InvestmentStageLogRepository stageLogRepository;
    private final com.moovpark.moovparkbackend.services.FileService fileService;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    /** Hồ sơ gửi duyệt phải đủ dữ liệu chung và dữ liệu riêng của từng product line. */
    private static final Set<String> CAPITAL_SOURCES = Set.of("self", "loan", "mixed", "investor");

    private List<String> requiredFieldsMissing(Investment investor) {
        List<String> missing = new ArrayList<>();

        requireText(missing, "fullName", investor.getFullName());
        String phone = normalized(investor.getPhone());
        if (phone == null || !phone.replaceAll("[\\s().-]", "").matches("^\\+?[0-9]{8,15}$")) {
            missing.add("phone");
        }
        requireText(missing, "proposedLocation", investor.getProposedLocation());
        requireText(missing, "legalEntityName", investor.getLegalEntityName());
        requireText(missing, "taxCode", investor.getTaxCode());
        requireText(missing, "legalRepresentative", investor.getLegalRepresentative());
        requireText(missing, "availableCapital", investor.getAvailableCapital());

        String capitalSource = normalized(investor.getCapitalSource());
        if (capitalSource == null || !CAPITAL_SOURCES.contains(capitalSource.toLowerCase())) {
            missing.add("capitalSource");
        }

        if ("MOOVOS_FRANCHISE".equalsIgnoreCase(investor.getProductLine())) {
            requireText(missing, "businessLicenseNo", investor.getBusinessLicenseNo());
            requireText(missing, "bankAccountInfo", investor.getBankAccountInfo());
            if (investor.getActiveBranchCount() == null || investor.getActiveBranchCount() < 0) {
                missing.add("activeBranchCount");
            }
            requireList(missing, "trainingPrograms", investor.getTrainingPrograms());
            requireList(missing, "expansionRoadmap", investor.getExpansionRoadmap());
        } else {
            String premisesStatus = normalized(investor.getPremisesStatus());
            if (!"HAS_SITE".equalsIgnoreCase(premisesStatus) && !"SEEKING_SITE".equalsIgnoreCase(premisesStatus)) {
                missing.add("premisesStatus");
            } else if ("HAS_SITE".equalsIgnoreCase(premisesStatus)) {
                requireText(missing, "floorArea", investor.getFloorArea());
                requireText(missing, "address", investor.getAddress());
                requireList(missing, "premisesImages", investor.getPremisesImages());
            } else {
                requireList(missing, "desiredAreas", investor.getDesiredAreas());
            }
        }
        return missing;
    }

    private void requireText(List<String> missing, String field, String value) {
        if (normalized(value) == null) missing.add(field);
    }

    private void requireList(List<String> missing, String field, String value) {
        String normalized = normalized(value);
        if (normalized == null || !hasListItems(normalized)) {
            missing.add(field);
        }
    }

    private boolean hasListItems(String value) {
        if (!value.startsWith("[")) {
            return java.util.Arrays.stream(value.split(",")).anyMatch(item -> !item.isBlank());
        }
        try {
            JsonNode node = objectMapper.readTree(value);
            return node.isArray() && !node.isEmpty();
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Registration seeds TBD placeholders; they are not valid review data. */
    private String normalized(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() || "TBD".equalsIgnoreCase(trimmed) ? null : trimmed;
    }

    @GetMapping
    public ResponseEntity<InvestorProfileFullResponse> getProfile() {
        Investment investor = getCurrentInvestor();
        boolean canEdit = "DRAFT".equalsIgnoreCase(investor.getStatus()) || "REJECTED".equalsIgnoreCase(investor.getStatus());

        return ResponseEntity.ok(new InvestorProfileFullResponse(
                investor.getId(),
                investor.getEmail(),
                investor.getFullName(),
                investor.getPhone(),
                investor.getProposedLocation(),
                investor.getLegalEntityName(),
                investor.getTaxCode(),
                investor.getLegalRepresentative(),
                investor.getAvailableCapital(),
                investor.getCapitalSource(),
                investor.getBankConfirmationFiles(),
                investor.getFloorArea(),
                investor.getAddress(),
                investor.getPremisesImages(),
                investor.getDesiredAreas(),
                investor.getSpecialRequirements(),
                investor.getStatus(),
                investor.getCurrentStage(),
                canEdit,
                investor.getProductLine(),
                investor.getPremisesStatus(),
                investor.getBusinessLicenseNo(),
                investor.getBankAccountInfo(),
                investor.getActiveBranchCount(),
                investor.getTrainingPrograms(),
                investor.getExpansionRoadmap()
        ));
    }

    @GetMapping("/status")
    public ResponseEntity<ProfileStatusResponse> getStatus() {
        Investment investor = getCurrentInvestor();
        boolean canEdit = "DRAFT".equalsIgnoreCase(investor.getStatus()) || "REJECTED".equalsIgnoreCase(investor.getStatus());
        return ResponseEntity.ok(new ProfileStatusResponse(
                investor.getStatus(),
                investor.getCurrentStage(),
                canEdit
        ));
    }

    @PutMapping
    public ResponseEntity<?> updateProfile(@RequestBody UpdateProfileRequest request) {
        Investment investor = getCurrentInvestor();
        boolean canEdit = "DRAFT".equalsIgnoreCase(investor.getStatus()) || "REJECTED".equalsIgnoreCase(investor.getStatus());
        if (!canEdit) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Cannot edit profile in current status"));
        }

        if (request.fullName() != null) investor.setFullName(request.fullName());
        if (request.phone() != null) investor.setPhone(request.phone());
        if (request.proposedLocation() != null) investor.setProposedLocation(request.proposedLocation());
        if (request.legalEntityName() != null) investor.setLegalEntityName(request.legalEntityName());
        if (request.taxCode() != null) investor.setTaxCode(request.taxCode());
        if (request.legalRepresentative() != null) investor.setLegalRepresentative(request.legalRepresentative());
        if (request.availableCapital() != null) investor.setAvailableCapital(request.availableCapital());
        if (request.capitalSource() != null) investor.setCapitalSource(request.capitalSource());
        if (request.bankConfirmationFiles() != null) investor.setBankConfirmationFiles(request.bankConfirmationFiles());
        if (request.floorArea() != null) investor.setFloorArea(request.floorArea());
        if (request.address() != null) investor.setAddress(request.address());
        if (request.premisesImages() != null) investor.setPremisesImages(request.premisesImages());
        if (request.desiredAreas() != null) investor.setDesiredAreas(request.desiredAreas());
        if (request.specialRequirements() != null) investor.setSpecialRequirements(request.specialRequirements());
        if (request.premisesStatus() != null) investor.setPremisesStatus(request.premisesStatus());
        if (request.businessLicenseNo() != null) investor.setBusinessLicenseNo(request.businessLicenseNo());
        if (request.bankAccountInfo() != null) investor.setBankAccountInfo(request.bankAccountInfo());
        if (request.activeBranchCount() != null) investor.setActiveBranchCount(request.activeBranchCount());
        if (request.trainingPrograms() != null) investor.setTrainingPrograms(request.trainingPrograms());
        if (request.expansionRoadmap() != null) investor.setExpansionRoadmap(request.expansionRoadmap());

        investmentRepository.save(investor);
        return ResponseEntity.ok(Map.of("success", true, "message", "Profile updated successfully"));
    }

    @PostMapping("/submit-review")
    public ResponseEntity<?> submitForReview() {
        Investment investor = getCurrentInvestor();
        boolean canEdit = "DRAFT".equalsIgnoreCase(investor.getStatus()) || "REJECTED".equalsIgnoreCase(investor.getStatus());
        if (!canEdit) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Profile is already submitted"));
        }

        List<String> missingFields = requiredFieldsMissing(investor);
        if (!missingFields.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "message", "Please fill in all required fields before submitting",
                    "missingFields", missingFields
            ));
        }

        LocalDateTime now = LocalDateTime.now();
        String previousStatus = investor.getStatus();
        
        investor.setStatus("SUBMITTED");
        investor.setSubmittedAt(now);
        investor.setCurrentStage(2);
        // Resubmit (VERIFIED/REJECTED → SUBMITTED lại) PHẢI reset về PENDING — nếu không,
        // duyệt tài chính lần 1 sẽ "thông" luôn cho hồ sơ đã sửa lần 2 (bug dễ lọt nhất
        // của luồng này, xem PORTAL_SALES_TERRITORY_PLAN.md mục C2).
        investor.setFinanceStatus("PENDING");
        investor.setFinanceReviewedBy(null);
        investor.setFinanceReviewedAt(null);
        investor.setFinanceReviewNote(null);
        investmentRepository.save(investor);

        var journey = journeyRepository.findByInvestmentId(investor.getId()).orElse(null);
        if (journey == null) {
            journey = com.moovpark.moovparkbackend.models.InvestmentJourney.builder()
                    .investmentId(investor.getId())
                    .currentStage(2)
                    .createdAt(now)
                    .updatedAt(now)
                    .stageUpdatedAt(now)
                    .build();
            journeyRepository.save(journey);
        } else {
            journey.setCurrentStage(2);
            journey.setUpdatedAt(now);
            journey.setStageUpdatedAt(now);
            journeyRepository.save(journey);
        }

        com.moovpark.moovparkbackend.models.InvestmentStageLog logEntry = com.moovpark.moovparkbackend.models.InvestmentStageLog.builder()
                .investmentJourneyId(journey.getId())
                .stage(2)
                .action("PROFILE_SUBMITTED")
                .performedBy("Investor")
                .createdAt(now)
                .build();
        stageLogRepository.save(logEntry);

        eventPublisher.publishEvent(new PortalNotificationEvent(investor.getId(), PortalNotificationType.PROFILE_SUBMITTED));

        if ("VERIFIED".equalsIgnoreCase(previousStatus) || "REJECTED".equalsIgnoreCase(previousStatus)) {
            com.moovpark.moovparkbackend.models.InvestmentStageLog resubmitLog = com.moovpark.moovparkbackend.models.InvestmentStageLog.builder()
                    .investmentJourneyId(journey.getId())
                    .stage(journey.getCurrentStage())
                    .action("PROFILE_RESUBMITTED")
                    .performedBy("Investor")
                    .createdAt(now)
                    .build();
            stageLogRepository.save(resubmitLog);
        }

        return ResponseEntity.ok(Map.of("success", true, "message", "Profile submitted for review", "currentStage", 2));
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file, @RequestParam("type") String type) {
        String url;
        if ("premises".equalsIgnoreCase(type)) {
            // Validate max 10MB for premises images
            url = fileService.saveImageFile(file, "investor/premises", 10 * 1024 * 1024L);
        } else {
            url = fileService.saveFile(file, "investor/" + type);
        }
        return ResponseEntity.ok(Map.of("success", true, "url", url));
    }

    @DeleteMapping("/file")
    public ResponseEntity<?> removeFile(@RequestParam("url") String url, @RequestParam("type") String type) {
        fileService.deleteFile(url);
        return ResponseEntity.ok(Map.of("success", true, "message", "File removed successfully"));
    }
}
