package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterRequest;
import com.moovpark.moovparkbackend.dto.request.admin.AdminReviewRequest;
import com.moovpark.moovparkbackend.dto.request.admin.InitializeCenterRequest;
import com.moovpark.moovparkbackend.dto.response.PartnerResponses.RegistrationResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentJourney;
import com.moovpark.moovparkbackend.models.InvestmentStageLog;
import com.moovpark.moovparkbackend.models.InvestmentTimelineMilestone;
import com.moovpark.moovparkbackend.models.PortalDocumentComment;
import com.moovpark.moovparkbackend.models.PortalDocumentVersion;
import com.moovpark.moovparkbackend.models.SuccessManager;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentStageLogRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentTimelineMilestoneRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentCommentRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentVersionRepository;
import com.moovpark.moovparkbackend.repositories.SuccessManagerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/investments")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN','SYSTEM_SALES')")
public class AdminInvestmentController {

    private final InvestmentRepository investmentRepository;
    private final InvestmentJourneyRepository journeyRepository;
    private final InvestmentStageLogRepository stageLogRepository;
    private final com.moovpark.moovparkbackend.repositories.ContractNegotiationRequestRepository negotiationRepository;
    private final com.moovpark.moovparkbackend.repositories.PhysicalContractUploadRepository physicalUploadRepository;
    private final InvestmentTimelineMilestoneRepository milestoneRepository;
    private final PortalDocumentCommentRepository commentRepository;
    private final PortalDocumentVersionRepository documentVersionRepository;
    private final SuccessManagerRepository successManagerRepository;
    private final UserRepository userRepository;
    private final PartnerService partnerService;
    private final FileService fileService;
    private final ApplicationEventPublisher eventPublisher;

    private static final Set<String> ALLOWED_DOC_TYPES = Set.of("nda", "terms", "contract");

    /**
     * SYSTEM_SALES chỉ thao tác investment mình được gán (Investment.assignedSalesId).
     * SYSTEM_ADMIN luôn full access. Chưa gán ai (assignedSalesId null) → SYSTEM_SALES
     * KHÔNG được coi là chủ — tránh 1 sales tự nhận deal chưa phân công qua việc gõ thẳng ID.
     *
     * WHY check ở TỪNG endpoint (không chỉ list()): filter list chỉ ẩn UI, gõ thẳng
     * GET/PATCH/POST theo id vẫn xuyên qua nếu không chặn ở đây — @PreAuthorize class-level
     * chỉ xác nhận "là SYSTEM_SALES", không biết deal nào của ai.
     */
    private boolean forbiddenForSales(Investment investment, User user) {
        if (user == null || user.getRoles().contains(UserRole.SYSTEM_ADMIN)) return false;
        if (!user.getRoles().contains(UserRole.SYSTEM_SALES)) return false;
        Long assignedId = investment.getAssignedSalesId();
        return assignedId == null || !assignedId.equals(Long.valueOf(user.getId()));
    }

    private ResponseEntity<Map<String, Object>> forbiddenResponse() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("success", false, "message", "Bạn không được phân công phụ trách đầu tư này."));
    }

    @GetMapping
    public ResponseEntity<?> listInvestments(@AuthenticationPrincipal User user) {
        List<Investment> all = investmentRepository.findAll();
        if (user != null && !user.getRoles().contains(UserRole.SYSTEM_ADMIN)
                && user.getRoles().contains(UserRole.SYSTEM_SALES)) {
            Long myId = Long.valueOf(user.getId());
            all = all.stream().filter(inv -> myId.equals(inv.getAssignedSalesId())).toList();
        }
        return ResponseEntity.ok(all);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getInvestment(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) {
            return ResponseEntity.notFound().build();
        }
        if (forbiddenForSales(investment, user)) return forbiddenResponse();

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
        if (forbiddenForSales(investment, user)) return forbiddenResponse();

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

        eventPublisher.publishEvent(new PortalNotificationEvent(investment.getId(), PortalNotificationType.PROFILE_APPROVED));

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
        if (forbiddenForSales(investment, user)) return forbiddenResponse();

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

        eventPublisher.publishEvent(new PortalNotificationEvent(
                investment.getId(), PortalNotificationType.PROFILE_REJECTED,
                Map.of("reason", request.reason() != null ? request.reason() : "")));

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Profile rejected",
                "status", investment.getStatus(),
                "currentStage", journey != null ? journey.getCurrentStage() : 2
        ));
    }

    // ──────────────────── "Khởi tạo trung tâm" (mục 7.2 kế hoạch portal) ────────────────────
    // WHY quản trị viên bấm tay, không tự động theo sự kiện ký số: khởi tạo tenant là hành
    // động KHÓ ĐẢO NGƯỢC (sinh subdomain, cấp gói, tạo tài khoản chủ sở hữu) — 1 click nhầm
    // của nhà đầu tư sẽ tạo tenant rác trong dữ liệu sản xuất.

    @PostMapping("/{id}/initialize-center")
    @Transactional
    public ResponseEntity<?> initializeCenter(@PathVariable Integer id, @Valid @RequestBody InitializeCenterRequest request, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) {
            return ResponseEntity.notFound().build();
        }
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        if (investment.getPartnerId() != null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Center already initialized for this investor."));
        }
        if (investment.getCurrentStage() < 5) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Contract must be signed (stage ≥ 5) before initializing a center."));
        }

        // WHY phân nhánh theo productLine: 2 dòng sản phẩm map sang 2 loại tenant KHÁC nhau.
        //   - MOOVPARK_LICENSING = park vật lý nhiều khu (Game/Edu/Dining) → COMPLEX (con = ZONE).
        //   - MOOVOS_FRANCHISE   = phần mềm cho 1 center → CENTER gói Hyper (con = PARTNER chi nhánh).
        // Trước đây ép "center" cho cả hai → nhánh Licensing (cũng là default + data backfill) bị
        // khởi tạo sai thành CENTER thay vì COMPLEX.
        boolean isFranchise = "MOOVOS_FRANCHISE".equals(investment.getProductLine());

        RegisterRequest registerRequest = new RegisterRequest(
                investment.getFullName(),
                investment.getEmail(),
                investment.getEmail(),
                investment.getPhone(),
                null, // password auto-generated → createUser
                isFranchise ? "center" : "complex",
                null,
                null, null, null, null, null,
                // complexModel chỉ có ý nghĩa cho COMPLEX (Licensing); null → register() default.
                isFranchise ? null : (request.complexModel() != null ? request.complexModel() : "STANDARD"),
                request.country()
        );

        RegistrationResult result;
        try {
            result = isFranchise
                    ? partnerService.createCenter(registerRequest)   // CENTER + Hyper License
                    : partnerService.createComplex(registerRequest); // COMPLEX + Enterprise
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }

        investment.setPartnerId(result.partnerId());
        investment.setInitializedAt(LocalDateTime.now());
        investmentRepository.save(investment);

        eventPublisher.publishEvent(new PortalNotificationEvent(
                investment.getId(), PortalNotificationType.TENANT_INITIALIZED,
                Map.of("tenantType", isFranchise ? "Center" : "Complex")));

        log.info("Tenant initialized from investment #{}: partner #{} (type={})",
                id, result.partnerId(), isFranchise ? "CENTER" : "COMPLEX");
        return ResponseEntity.ok(Map.of("success", true, "partnerId", result.partnerId()));
    }

    // ──────────────────── Gantt timeline (chỉ Licensing) ────────────────────

    @GetMapping("/{id}/timeline")
    public ResponseEntity<?> getTimeline(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(milestoneRepository.findByInvestmentIdOrderBySortOrder(id));
    }

    public record MilestoneUpdateRequest(String plannedStart, String plannedEnd, String status) {}

    @PatchMapping("/{id}/timeline/{milestoneKey}")
    public ResponseEntity<?> updateMilestone(
            @PathVariable Integer id,
            @PathVariable String milestoneKey,
            @RequestBody MilestoneUpdateRequest request,
            @AuthenticationPrincipal User user
    ) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();

        InvestmentTimelineMilestone milestone = milestoneRepository.findByInvestmentIdOrderBySortOrder(id).stream()
                .filter(m -> m.getMilestoneKey().equals(milestoneKey))
                .findFirst()
                .orElse(null);
        if (milestone == null) {
            return ResponseEntity.notFound().build();
        }
        if (request.plannedStart() != null) milestone.setPlannedStart(java.time.LocalDate.parse(request.plannedStart()));
        if (request.plannedEnd() != null) milestone.setPlannedEnd(java.time.LocalDate.parse(request.plannedEnd()));
        if (request.status() != null) milestone.setStatus(request.status());
        milestone.setUpdatedAt(LocalDateTime.now());
        milestoneRepository.save(milestone);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ──────────────────── Bình luận theo điều khoản — admin trả lời/resolve ────────────────────

    @GetMapping("/{id}/comments/{type}")
    public ResponseEntity<?> listComments(@PathVariable Integer id, @PathVariable String type, @AuthenticationPrincipal User user) {
        if (!ALLOWED_DOC_TYPES.contains(type)) return ResponseEntity.badRequest().build();
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(commentRepository.findByInvestmentIdAndDocumentTypeOrderByCreatedAtAsc(id, type));
    }

    public record CommentReplyRequest(String clauseRef, String body) {}

    @PostMapping("/{id}/comments/{type}/reply")
    public ResponseEntity<?> replyComment(@PathVariable Integer id, @PathVariable String type, @RequestBody CommentReplyRequest request, @AuthenticationPrincipal User user) {
        if (!ALLOWED_DOC_TYPES.contains(type)) return ResponseEntity.badRequest().build();
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        if (request.body() == null || request.body().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Body is required"));
        }
        PortalDocumentComment comment = PortalDocumentComment.builder()
                .investmentId(id)
                .documentType(type)
                .clauseRef(request.clauseRef())
                .body(request.body())
                .authorType("MOOV")
                .resolved(false)
                .createdAt(LocalDateTime.now())
                .build();
        commentRepository.save(comment);

        eventPublisher.publishEvent(new PortalNotificationEvent(
                id, PortalNotificationType.CLAUSE_REPLY_FROM_ADMIN,
                Map.of("documentType", type,
                        "clauseRef", request.clauseRef() != null ? request.clauseRef() : "",
                        "body", request.body() != null ? request.body() : "")));

        return ResponseEntity.ok(comment);
    }

    @PatchMapping("/comments/{commentId}/resolve")
    public ResponseEntity<?> resolveComment(@PathVariable Long commentId, @AuthenticationPrincipal User user) {
        PortalDocumentComment comment = commentRepository.findById(commentId).orElse(null);
        if (comment == null) return ResponseEntity.notFound().build();
        Investment investment = investmentRepository.findById(comment.getInvestmentId()).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        comment.setResolved(!comment.isResolved());
        commentRepository.save(comment);
        return ResponseEntity.ok(comment);
    }

    // ──────────────────── Đối tác thành công — gán CSM ────────────────────

    public record AssignSuccessManagerRequest(Long successManagerId) {}

    @PatchMapping("/{id}/success-manager")
    public ResponseEntity<?> assignSuccessManager(@PathVariable Integer id, @RequestBody AssignSuccessManagerRequest request, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        if (request.successManagerId() != null && !successManagerRepository.existsById(request.successManagerId())) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Success manager not found"));
        }
        investment.setSuccessManagerId(request.successManagerId());
        investmentRepository.save(investment);

        if (request.successManagerId() != null) {
            SuccessManager manager = successManagerRepository.findById(request.successManagerId()).orElse(null);
            if (manager != null) {
                eventPublisher.publishEvent(new PortalNotificationEvent(
                        id, PortalNotificationType.SUCCESS_MANAGER_ASSIGNED,
                        Map.of("managerName", manager.getName(),
                                "managerEmail", manager.getEmail(),
                                "managerPhone", manager.getPhone() != null ? manager.getPhone() : "")));
            }
        }

        return ResponseEntity.ok(Map.of("success", true));
    }

    // ──────────────────── Gán Sales phụ trách (Phase 2b) ────────────────────
    // WHY chỉ SYSTEM_ADMIN gán (method-level @PreAuthorize override class-level):
    //   nếu để SYSTEM_SALES tự gán, 1 sales có thể tự nhận hết deal của người khác.
    //   Phân công là quyền của admin gốc, giống lý do chỉ SYSTEM_ADMIN tạo được
    //   tài khoản sales mới (AdminSystemSalesController).

    public record AssignSalesRequest(Long salesUserId) {}

    @PatchMapping("/{id}/assigned-sales")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<?> assignSales(@PathVariable Integer id, @RequestBody AssignSalesRequest request) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();

        if (request.salesUserId() != null) {
            User salesUser = userRepository.findById(Math.toIntExact(request.salesUserId())).orElse(null);
            if (salesUser == null || !salesUser.getRoles().contains(UserRole.SYSTEM_SALES)) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Tài khoản này không phải sales hệ thống."));
            }
        }
        investment.setAssignedSalesId(request.salesUserId());
        investmentRepository.save(investment);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ──────────────────── Quản lý phiên bản hợp đồng ────────────────────

    @GetMapping("/{id}/documents/{type}/versions")
    public ResponseEntity<?> listVersions(@PathVariable Integer id, @PathVariable String type, @AuthenticationPrincipal User user) {
        if (!ALLOWED_DOC_TYPES.contains(type)) return ResponseEntity.badRequest().build();
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(documentVersionRepository.findByInvestmentIdAndDocumentTypeOrderByVersionNoDesc(id, type));
    }

    @PostMapping("/{id}/documents/{type}/versions")
    public ResponseEntity<?> uploadVersion(
            @PathVariable Integer id,
            @PathVariable String type,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "changeNote", required = false) String changeNote,
            @AuthenticationPrincipal User user
    ) {
        if (!ALLOWED_DOC_TYPES.contains(type)) return ResponseEntity.badRequest().build();
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();

        int nextVersion = documentVersionRepository
                .findTopByInvestmentIdAndDocumentTypeOrderByVersionNoDesc(id, type)
                .map(v -> v.getVersionNo() + 1)
                .orElse(1);

        String url = fileService.saveFile(file, "investor/contract-versions");

        PortalDocumentVersion version = PortalDocumentVersion.builder()
                .investmentId(id)
                .documentType(type)
                .versionNo(nextVersion)
                .fileUrl(url)
                .uploadedBy("MOOV")
                .changeNote(changeNote)
                .createdAt(LocalDateTime.now())
                .build();
        documentVersionRepository.save(version);

        eventPublisher.publishEvent(new PortalNotificationEvent(
                id, PortalNotificationType.DOCUMENT_VERSION_UPLOADED,
                Map.of("documentType", type,
                        "versionNo", String.valueOf(nextVersion),
                        "changeNote", changeNote != null ? changeNote : "")));

        return ResponseEntity.ok(version);
    }
}
