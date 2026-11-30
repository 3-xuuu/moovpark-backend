package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterRequest;
import com.moovpark.moovparkbackend.dto.request.admin.AdminReviewRequest;
import com.moovpark.moovparkbackend.dto.request.admin.InitializeCenterRequest;
import com.moovpark.moovparkbackend.dto.response.PartnerResponses.RegistrationResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentJourney;
import com.moovpark.moovparkbackend.models.InvestmentStageLog;
import com.moovpark.moovparkbackend.models.InvestmentTimelineMilestone;
import com.moovpark.moovparkbackend.models.MeetingBooking;
import com.moovpark.moovparkbackend.models.PortalDocumentComment;
import com.moovpark.moovparkbackend.models.PortalDocumentVersion;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvestmentJourneyRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentStageLogRepository;
import com.moovpark.moovparkbackend.repositories.InvestmentTimelineMilestoneRepository;
import com.moovpark.moovparkbackend.repositories.MeetingBookingRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentCommentRepository;
import com.moovpark.moovparkbackend.repositories.PortalDocumentVersionRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.MeetingBookingService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.portal.InvestmentAccessGuard;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationEvent;
import com.moovpark.moovparkbackend.services.portal.PortalNotificationType;
import com.moovpark.moovparkbackend.services.portal.SalesAssignmentService;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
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
    private final UserRepository userRepository;
    private final PartnerService partnerService;
    private final AffiliateService affiliateService;
    private final AffiliateReferralRepository affiliateReferralRepository;
    private final FileService fileService;
    private final ApplicationEventPublisher eventPublisher;
    private final InvestmentAccessGuard accessGuard;
    private final SalesAssignmentService salesAssignmentService;
    private final MeetingBookingService meetingBookingService;
    private final MeetingBookingRepository meetingBookingRepository;

    private static final Set<String> ALLOWED_DOC_TYPES = Set.of("nda", "terms", "contract");

    private boolean forbiddenForSales(Investment investment, User user) {
        return accessGuard.forbidden(investment, user);
    }

    private ResponseEntity<Map<String, Object>> forbiddenResponse() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("success", false, "message", "You are not assigned to this investment."));
    }

    // WHY approve/reject/initialize-center chỉ SYSTEM_ADMIN (siết từ ADMIN+SALES):
    // sales trong lãnh thổ trước đây tự duyệt được deal mình chốt — xung đột lợi ích,
    // và hoa hồng tính trên chính deal đó. Sales giữ đàm phán/comment/upload version/
    // timeline/gán CSM. Xem PORTAL_FLOW_HARDENING_PLAN.md mục P4.

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<?> approveProfile(@PathVariable Integer id, @RequestBody(required = false) AdminReviewRequest request, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Investment not found"));
        }
        if (forbiddenForSales(investment, user)) return forbiddenResponse();

        if (!"SUBMITTED".equalsIgnoreCase(investment.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Profile is not in Submitted status"));
        }
        if (!"APPROVED".equalsIgnoreCase(investment.getFinanceStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false,
                    "message", "The profile has not been financially approved by accounting yet."));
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
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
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
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Transactional
    public ResponseEntity<?> initializeCenter(@PathVariable Integer id, @Valid @RequestBody InitializeCenterRequest request, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) {
            return ResponseEntity.notFound().build();
        }
        if (investment.getPartnerId() != null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Center already initialized for this investor."));
        }
        if (investment.getCurrentStage() < 5) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Contract must be signed (stage ≥ 5) before initializing a center."));
        }
        // WHY: stage≥5 chỉ chứng minh INVESTOR đã ký. Tạo tenant thật (subdomain, gói,
        // tài khoản chủ) trước khi MoovPark countersign = hành động khó đảo ngược trên
        // hợp đồng mới có 1 chữ ký — rủi ro pháp lý. Xem PORTAL_FLOW_HARDENING_PLAN.md mục P5.
        if (investment.getCountersignedAt() == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false, "message", "The contract has not been signed by both parties — MoovPark has not signed/stamped it yet."));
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
                request.country(),
                // referralCode: BỎ QUA ở register() — attribute() Luồng 2 gọi RIÊNG ngay dưới
                // với đúng partnerId mới, vì đây là initializeCenter (COMPLEX/Hyper-CENTER),
                // KHÔNG phải path register() công khai (chỉ CENTER Trial mới auto-attribute ở đó).
                null, null, null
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

        // Mượn lại source/landingPage của referral INVESTMENT gốc (nếu có) — đây là
        // nơi DUY NHẤT biết khách đến qua link hay được nhập tay lúc submit form
        // portal; sắp bị xoá ngay dưới nên phải đọc TRƯỚC KHI xoá.
        var originalReferral = affiliateReferralRepository.findByReferredTypeAndReferredRefId(
                AffiliateReferredType.INVESTMENT, investment.getId());
        AffiliateAttributionSource source = originalReferral
                .map(AffiliateReferral::getSource).orElse(AffiliateAttributionSource.MANUAL);
        String landingPage = originalReferral.map(AffiliateReferral::getLandingPage).orElse(null);

        // Affiliate Luồng 2: gắn referral THẬT lên Partner vừa tạo — royalty_periods
        // key theo partnerId, không phải investmentId. Đúng cho CẢ 2 nhánh (COMPLEX
        // Licensing lẫn CENTER Hyper Franchise) — cả hai đều chargesPlatformFee.
        affiliateService.attribute(AffiliateReferredType.PARTNER, result.partnerId(),
                investment.getReferralCode(), source,
                investment.getEmail(), investment.getPhone(), landingPage, null);

        // Xoá referral "lead" tạm (INVESTMENT) tạo lúc submit form — nếu không xoá,
        // 1 người bị đếm 2 lần trong dashboard đối tác. CHỈ xoá khi referral PARTNER
        // ở trên THẬT SỰ được tạo (kiểm tra lại, không tin attribute() luôn thành
        // công). attribute() no-op im lặng nếu affiliate bị SUSPENDED giữa lúc — có
        // thể vài THÁNG từ lúc submit form tới lúc initializeCenter (ký hợp đồng,
        // countersign). Xoá vô điều kiện trong trường hợp đó = mất referral duy
        // nhất còn lại, khách biến mất khỏi dashboard KOL vĩnh viễn không cách nào
        // khôi phục. Referral INVESTMENT chưa từng sinh commission (accrueSaas/
        // accrueRoyalty chỉ tra theo PARTNER) nên GIỮ LẠI nó vẫn an toàn tuyệt đối.
        boolean partnerReferralCreated = affiliateReferralRepository
                .existsByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, result.partnerId());
        if (partnerReferralCreated) {
            affiliateReferralRepository.deleteByReferredTypeAndReferredRefId(
                    AffiliateReferredType.INVESTMENT, investment.getId());
        } else if (originalReferral.isPresent()) {
            log.warn("initializeCenter: giữ lại referral INVESTMENT tạm — attribute(PARTNER) không tạo được "
                    + "referral (affiliate suspended/mã hỏng?) investmentId={}, partnerId={}",
                    investment.getId(), result.partnerId());
        }

        eventPublisher.publishEvent(new PortalNotificationEvent(
                investment.getId(), PortalNotificationType.TENANT_INITIALIZED,
                Map.of("tenantType", isFranchise ? "Center" : "Complex")));

        log.info("Tenant initialized from investment #{}: partner #{} (type={})",
                id, result.partnerId(), isFranchise ? "CENTER" : "COMPLEX");
        return ResponseEntity.ok(Map.of("success", true, "partnerId", result.partnerId()));
    }

    /**
     * Mốc cuối "Sẵn sàng vận hành" (FRANCHISE) — không có tín hiệu tự động nào đo được
     * "đào tạo xong + data/website đã setup", nên admin/sales TỰ xác nhận sau khi hoàn
     * tất onboarding thủ công. Xem PortalJourneyController.buildFranchiseSteps.
     */
    @PostMapping("/{id}/journey/go-live")
    public ResponseEntity<?> markGoLive(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        if (investment.getPartnerId() == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "success", false, "message", "The tenant has not been initialized — cannot mark as go-live."));
        }

        investment.setJourneyCompleted(true);
        investmentRepository.save(investment);

        InvestmentJourney journey = journeyRepository.findByInvestmentId(id).orElse(null);
        if (journey != null) {
            journey.setCompleted(true);
            journeyRepository.save(journey);
        }

        return ResponseEntity.ok(Map.of("success", true));
    }

    // ──────────────────── Gantt timeline (chỉ Licensing) ────────────────────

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

    // ──────────────────── Yêu cầu đàm phán hợp đồng — admin trả lời ────────────────────

    public record NegotiationReplyRequest(String status, String adminResponse) {}

    private static final Set<String> ALLOWED_NEGOTIATION_STATUSES =
            Set.of("under_review", "approved", "rejected");

    @PostMapping("/{id}/negotiations/{negotiationId}/respond")
    public ResponseEntity<?> respondNegotiation(@PathVariable Integer id, @PathVariable Integer negotiationId,
                                                 @RequestBody NegotiationReplyRequest request,
                                                 @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();

        if (request.status() == null || !ALLOWED_NEGOTIATION_STATUSES.contains(request.status())) {
            return ResponseEntity.badRequest().body(Map.of("success", false,
                    "message", "status must be under_review, approved or rejected"));
        }
        if (request.adminResponse() == null || request.adminResponse().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "adminResponse is required"));
        }

        var negotiation = negotiationRepository.findById(negotiationId).orElse(null);
        if (negotiation == null || negotiation.getInvestmentId() != id) return ResponseEntity.notFound().build();

        negotiation.setStatus(request.status());
        negotiation.setAdminResponse(request.adminResponse());
        negotiation.setReviewedByUserId(user != null ? user.getId() : null);
        negotiation.setReviewedAt(LocalDateTime.now());
        negotiationRepository.save(negotiation);

        eventPublisher.publishEvent(new PortalNotificationEvent(
                id, PortalNotificationType.NEGOTIATION_REPLY_FROM_ADMIN,
                Map.of("title", negotiation.getTitle(),
                        "category", negotiation.getCategory(),
                        "status", request.status(),
                        "adminResponse", request.adminResponse())));

        return ResponseEntity.ok(negotiation);
    }

    // ──────────────────── Bình luận theo điều khoản — admin trả lời/resolve ────────────────────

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

    // WHY endpoint "gán CSM" (PATCH /{id}/success-manager) đã BỎ: CSM gộp vào sales
    // (PORTAL_SALES_TERRITORY_PLAN.md mục B2) — "người đồng hành" giờ gán qua
    // assignSales bên dưới. Không còn đường tạo SuccessManager mới
    // (AdminSuccessManagerController đã xoá) nên endpoint này chỉ còn set giá trị null
    // mãi mãi — dead code. successManagerId/SuccessManagerRepository GIỮ LẠI vì
    // PortalSuccessManagerController vẫn cần đọc (hồ sơ cũ chưa mất danh thiếp).

    // ──────────────────── Gán Sales phụ trách (Phase 2b) ────────────────────
    // WHY chỉ SYSTEM_ADMIN gán (method-level @PreAuthorize override class-level):
    //   nếu để SYSTEM_SALES tự gán, 1 sales có thể tự nhận hết deal của người khác.
    //   Phân công là quyền của admin gốc, giống lý do chỉ SYSTEM_ADMIN tạo được
    //   tài khoản sales mới (AdminSystemSalesController).

    public record AssignSalesRequest(Long salesUserId) {}

    @PatchMapping("/{id}/assigned-sales")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<?> assignSales(@PathVariable Integer id, @RequestBody AssignSalesRequest request, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();

        User salesUser = null;
        if (request.salesUserId() != null) {
            salesUser = userRepository.findById(Math.toIntExact(request.salesUserId())).orElse(null);
            if (salesUser == null || !salesUser.getRoles().contains(UserRole.SYSTEM_SALES)) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "This account is not a system sales account."));
            }
        }
        Long previousSalesId = investment.getAssignedSalesId();
        investment.setAssignedSalesId(request.salesUserId());
        investmentRepository.save(investment);

        // Vết audit đổi người phụ trách — không thì tranh chấp hoa hồng sau này không
        // truy được ai chuyển deal, lúc nào. Xem PORTAL_FLOW_HARDENING_PLAN.md mục P7.
        InvestmentJourney assignJourney = journeyRepository.findByInvestmentId(id).orElse(null);
        if (assignJourney != null) {
            InvestmentStageLog assignLog = InvestmentStageLog.builder()
                    .investmentJourneyId(assignJourney.getId())
                    .stage(assignJourney.getCurrentStage())
                    .action("SALES_ASSIGNED")
                    .performedBy(user != null ? user.getUsername() : "Admin")
                    .ipAddress("127.0.0.1")
                    .userAgent("System")
                    .createdAt(LocalDateTime.now())
                    .build();
            stageLogRepository.save(assignLog);
        }
        log.info("Investment #{} assigned sales changed: {} -> {}", id, previousSalesId, request.salesUserId());

        // Gán sales = gán luôn "người đồng hành" (CSM gộp vào sales — mục B kế hoạch).
        if (salesUser != null) {
            eventPublisher.publishEvent(new PortalNotificationEvent(
                    id, PortalNotificationType.SUCCESS_MANAGER_ASSIGNED,
                    Map.of("managerName", salesUser.getFullName() != null ? salesUser.getFullName() : salesUser.getEmail(),
                            "managerEmail", salesUser.getEmail() != null ? salesUser.getEmail() : "",
                            "managerPhone", salesUser.getPhoneNumber() != null ? salesUser.getPhoneNumber() : "")));
        }

        return ResponseEntity.ok(Map.of("success", true));
    }

    // ──────────────────── Gán lại hàng loạt hồ sơ chưa có sales (P8) ────────────────────
    // WHY: tuyển sales mới cho 1 nước → hồ sơ nước đó đang assigned_sales_id=null vẫn
    // null mãi mãi (auto-gán chỉ chạy lúc đăng ký). Nút này chạy lại assignFor() cho
    // TỪNG hồ sơ chưa có người phụ trách, KHÔNG đụng hồ sơ đã có người — đó là hành
    // động khác (assignSales từng cái).

    public record ReassignUnassignedRequest(String country) {}

    @PostMapping("/reassign-unassigned")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<?> reassignUnassigned(@RequestBody(required = false) ReassignUnassignedRequest request) {
        String country = request != null && request.country() != null && !request.country().isBlank()
                ? request.country().trim().toUpperCase() : null;

        var candidates = investmentRepository.findAll().stream()
                .filter(inv -> inv.getAssignedSalesId() == null)
                .filter(inv -> !"REJECTED".equalsIgnoreCase(inv.getStatus()))
                .filter(inv -> country == null || country.equalsIgnoreCase(inv.getCountry()))
                .toList();

        int assigned = 0;
        int skipped = 0;
        for (Investment inv : candidates) {
            Long newSalesId = salesAssignmentService.assignFor(inv.getCountry());
            if (newSalesId == null) {
                skipped++;
                continue;
            }
            inv.setAssignedSalesId(newSalesId);
            investmentRepository.save(inv);
            assigned++;
        }

        return ResponseEntity.ok(Map.of("success", true, "assigned", assigned, "skipped", skipped));
    }

    // ──────────────────── Sửa quốc gia hồ sơ (P3) ────────────────────
    // WHY chỉ SYSTEM_ADMIN: country lái cả phân quyền (InvestmentAccessGuard) lẫn
    // auto-gán sales — sửa nhầm/sửa tuỳ tiện làm lộ hồ sơ sang sales nước khác.

    public record UpdateCountryRequest(@jakarta.validation.constraints.NotBlank String country, boolean reassignSales) {}

    @PatchMapping("/{id}/country")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<?> updateCountry(@PathVariable Integer id, @jakarta.validation.Valid @RequestBody UpdateCountryRequest request,
                                            @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();

        String newCountry = request.country().trim().toUpperCase();
        if (!LanguageResolver.isSupported(newCountry)) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "This country is not supported by the system."));
        }

        String oldCountry = investment.getCountry();
        investment.setCountry(newCountry);
        if (request.reassignSales()) {
            investment.setAssignedSalesId(salesAssignmentService.assignFor(newCountry));
        }
        investmentRepository.save(investment);

        InvestmentJourney journey = journeyRepository.findByInvestmentId(id).orElse(null);
        if (journey != null) {
            InvestmentStageLog countryLog = InvestmentStageLog.builder()
                    .investmentJourneyId(journey.getId())
                    .stage(journey.getCurrentStage())
                    .action("COUNTRY_CHANGED")
                    .performedBy(user != null ? user.getUsername() : "Admin")
                    .ipAddress("127.0.0.1")
                    .userAgent("System")
                    .createdAt(LocalDateTime.now())
                    .build();
            stageLogRepository.save(countryLog);
        }
        log.info("Investment #{} country changed: {} -> {} (reassignSales={})", id, oldCountry, newCountry, request.reassignSales());

        // Map.of từ chối null: hồ sơ chưa gán sales (assignedSalesId null) sẽ NPE → 500 (TC-J-059).
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("success", true);
        result.put("country", newCountry);
        result.put("assignedSalesId", investment.getAssignedSalesId());
        return ResponseEntity.ok(result);
    }

    // ──────────────────── Lịch hẹn của hồ sơ (UAT 10.5.2) ────────────────────
    // WHY endpoint riêng thay vì mở /api/admin/bookings cho SALES: màn đó chỉ SYSTEM_ADMIN
    // (host phòng, xem mọi booking). Sales chỉ cần đặt/đổi trạng thái lịch của hồ sơ mình phụ
    // trách — accessGuard giữ đúng phạm vi vùng/gán như các thao tác khác trên hồ sơ.

    public record MeetingCreateRequest(String scheduledAt, Integer durationMinutes, String note) {}

    public record MeetingStatusRequest(String status) {}

    /** Không lộ mã phòng HybeLive và trường nội bộ của entity cho sales (quy tắc DTO của backend). */
    public record MeetingView(Integer id, String scheduledAt, Integer durationMinutes, String note, String status,
                              String createdAt) {
        static MeetingView of(MeetingBooking b) {
            return new MeetingView(b.getId(), utc(b.getScheduledAt()), b.getDurationMinutes(), b.getNote(), b.getStatus(),
                    utc(b.getCreatedAt()));
        }

        /** Cột lưu giờ UTC không kèm múi giờ; trả ISO có "Z" để trình duyệt đổi đúng sang giờ địa phương. */
        private static String utc(LocalDateTime t) {
            return t == null ? null : t.toInstant(java.time.ZoneOffset.UTC).toString();
        }
    }

    /** Sales chỉ đi tới: PENDING→CONFIRMED|COMPLETED|CANCELLED, CONFIRMED→COMPLETED|CANCELLED. LIVE/COMPLETED/CANCELLED là của admin hoặc đã đóng. */
    private static final Map<String, Set<String>> SALES_MEETING_TRANSITIONS = Map.of(
            "PENDING", Set.of("CONFIRMED", "COMPLETED", "CANCELLED"),
            "CONFIRMED", Set.of("COMPLETED", "CANCELLED"));

    @GetMapping("/{id}/meetings")
    public ResponseEntity<?> listMeetings(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        return ResponseEntity.ok(meetingBookingRepository.findByInvestmentIdOrderByScheduledAtDesc(id).stream()
                .map(MeetingView::of).toList());
    }

    @PostMapping("/{id}/meetings")
    public ResponseEntity<?> createMeeting(@PathVariable Integer id,
                                           @RequestBody MeetingCreateRequest request,
                                           @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        if (request == null || request.scheduledAt() == null || request.scheduledAt().isBlank()) {
            throw new BusinessException("MEETING_TIME_REQUIRED", "Chọn ngày giờ hẹn");
        }
        // Giờ hẹn là một thời điểm tuyệt đối: bắt buộc kèm múi giờ (web gửi Date.toISOString(), UTC), lưu UTC như đặt lịch từ
        // portal, để người ở múi giờ khác không đặt lệch giờ (UAT 10.5.2).
        LocalDateTime when;
        try {
            when = java.time.OffsetDateTime.parse(request.scheduledAt().trim())
                    .withOffsetSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime();
        } catch (java.time.format.DateTimeParseException ex) {
            throw new BusinessException("MEETING_TIME_INVALID",
                    "Ngày giờ hẹn không hợp lệ: cần định dạng ISO-8601 kèm múi giờ, ví dụ 2026-12-01T03:00:00Z");
        }
        // Cho lệch đồng hồ máy khách 15 phút như đặt lịch ở portal.
        if (when.isBefore(LocalDateTime.now(java.time.ZoneOffset.UTC).minusMinutes(15))) {
            throw new BusinessException("MEETING_TIME_PAST", "Giờ hẹn phải ở tương lai");
        }
        int duration = request.durationMinutes() == null ? 30 : request.durationMinutes();
        if (duration < 15 || duration > 240) {
            throw new BusinessException("MEETING_DURATION_INVALID", "Thời lượng từ 15 đến 240 phút");
        }
        String note = request.note() == null || request.note().isBlank() ? null : request.note().trim();
        if (note != null && note.length() > 1000) {
            throw new BusinessException("MEETING_NOTE_TOO_LONG", "Nội dung hẹn tối đa 1000 ký tự");
        }
        MeetingBooking booking = meetingBookingService.createBooking(investment.getId(), investment.getFullName(),
                investment.getEmail(), investment.getPhone(), when, duration, note);
        return ResponseEntity.ok(MeetingView.of(booking));
    }

    @PatchMapping("/{id}/meetings/{bookingId}/status")
    public ResponseEntity<?> updateMeetingStatus(@PathVariable Integer id,
                                                 @PathVariable Integer bookingId,
                                                 @RequestBody MeetingStatusRequest request,
                                                 @AuthenticationPrincipal User user) {
        Investment investment = investmentRepository.findById(id).orElse(null);
        if (investment == null) return ResponseEntity.notFound().build();
        if (forbiddenForSales(investment, user)) return forbiddenResponse();
        String status = request == null || request.status() == null ? "" : request.status().trim().toUpperCase(java.util.Locale.ROOT);
        MeetingBooking booking = meetingBookingRepository.findById(bookingId).orElse(null);
        // Lịch phải thuộc đúng hồ sơ trên URL — không để sales đổi booking của hồ sơ khác qua id đoán.
        if (booking == null || !id.equals(booking.getInvestmentId())) return ResponseEntity.notFound().build();
        if (!SALES_MEETING_TRANSITIONS.getOrDefault(booking.getStatus(), Set.of()).contains(status)) {
            throw new BusinessException("MEETING_STATUS_INVALID",
                    "Không chuyển được lịch hẹn từ trạng thái " + booking.getStatus() + " sang " + status);
        }
        MeetingBooking updated = meetingBookingService.updateStatus(bookingId, status);
        // updateStatus trả null nếu booking vừa bị xoá giữa hai bước — không trả 200 với body rỗng.
        if (updated == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(MeetingView.of(updated));
    }

    // ──────────────────── Quản lý phiên bản hợp đồng ────────────────────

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
