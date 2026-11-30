package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiHandoffRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadResponse;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.LogActivityRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.RouteRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.SetFollowUpRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.ActivityResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.IntakeTokenSecret;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.IntakeTokenStatus;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.StageEventResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.StaffWorkload;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.WorkloadResponse;
import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.ParentProfileResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.LeadActivity;
import com.moovpark.moovparkbackend.models.LeadStageEvent;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CallOutcome;
import com.moovpark.moovparkbackend.models.enums.LeadActivityType;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.LeadActivityRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.LeadParentProfileService;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class LeadServiceImpl implements LeadService {

    /** Sinh token webhook. Thread-safe; giữ một instance để không seed lại mỗi lần gọi. */
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final LeadRepository leadRepository;
    // Luật "trang public còn mở" — dùng chung với trang tenant và claim JWT hasWebsite,
    // không tự suy lại (bài học L13).
    private final com.moovpark.moovparkbackend.services.PublicWebsitePolicy publicWebsitePolicy;
    private final LeadStageEventRepository stageEventRepository;
    private final LeadActivityRepository activityRepository;
    private final com.moovpark.moovparkbackend.repositories.TrialBookingRepository trialBookingRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final ParentRepository parentRepository;
    private final CallerContextService callerContextService;
    private final StudentService studentService;
    private final LeadParentProfileService parentProfileService;
    private final com.moovpark.moovparkbackend.services.NotificationService notificationService;
    private final com.moovpark.moovparkbackend.services.RegistrationService registrationService;
    private final com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository registrationRequestRepository;
    private final UserRepository userRepository;
    private final com.moovpark.moovparkbackend.services.ParentProvisioningService parentProvisioningService;
    private final com.moovpark.moovparkbackend.services.OperatingUnitService operatingUnitService;
    private final com.moovpark.moovparkbackend.services.AiServiceClient aiServiceClient;

    // ─────────────────────────── Queries ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public com.fasterxml.jackson.databind.JsonNode draftSalesMessage(User user, Integer id, String rawChannel) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadWritable(ctx, id);
        if (lead.getSource() != LeadSource.AI_CHAT) throw new BusinessException("AI drafts are available only for AI chat leads.");
        if (lead.getStage() == LeadStage.WON || lead.getStage() == LeadStage.LOST) throw new BusinessException("Closed leads cannot generate outreach drafts.");
        String note = lead.getNote() == null ? "" : lead.getNote();
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\[AI\\s*·\\s*(HOT|WARM)]", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(note);
        if (!matcher.find()) throw new BusinessException("This lead is not scored HOT or WARM.");
        String intent = matcher.group(1).toUpperCase();
        String channel = rawChannel == null ? "ZALO" : rawChannel.trim().toUpperCase();
        if (!java.util.Set.of("ZALO", "SMS", "EMAIL").contains(channel)) throw new BusinessException("Unsupported outreach channel.");
        List<Map<String, String>> evidence = new ArrayList<>();
        evidence.add(Map.of("code", "SOURCE", "text", "Lead came from an AI consultation."));
        if (lead.getInterests() != null && !lead.getInterests().isBlank()) evidence.add(Map.of("code", "INTEREST", "text", lead.getInterests()));
        if (lead.getPreferredVisitDate() != null && !lead.getPreferredVisitDate().isBlank()) evidence.add(Map.of("code", "VISIT_DATE", "text", lead.getPreferredVisitDate()));
        Partner root = partnerRepository.findById(ctx.rootId()).orElse(null);
        String lang = root == null || root.getSourceLang() == null ? "en" : root.getSourceLang();
        if (!java.util.Set.of("vi", "en", "th", "id", "ms", "zh", "fr", "es").contains(lang)) lang = "en";
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("root_id", ctx.rootId()); request.put("partner_id", lead.getAssignedPartnerId()); request.put("lead_id", lead.getId());
        request.put("output_lang", lang); request.put("intent", intent); request.put("channel", channel); request.put("evidence", evidence);
        var result = aiServiceClient.salesMessageDraft(request);
        if (result instanceof com.fasterxml.jackson.databind.node.ObjectNode object) {
            object.put("message", result.path("message").asText().replace("{{parent}}", lead.getParentName()));
        }
        return result;
    }

    /**
     * Chủ sở hữu (trung tâm hoặc chi nhánh) thấy mọi lead trong phạm vi node mình.
     * SALES chỉ thấy lead được gán cho mình và pool CHƯA GÁN của đúng node mình.
     * Root pool và từng Partner pool tách biệt; root owner phải route lead xuống branch trước.
     */
    @Override
    @Transactional(readOnly = true)
    public List<LeadResponse> listLeads(User user, Integer branchId) {
        CallerContext ctx = callerContextService.resolve(user);

        List<Lead> leads;
        if (ctx.isOwner()) {
            leads = leadRepository.findAllByRootScope(ctx.partnerId());
        } else {
            leads = new java.util.ArrayList<>(
                    leadRepository.findAllByRootScopeAndStaff(ctx.partnerId(), ctx.staffId()));
            leads.addAll(leadRepository.findUnassignedByAssignedPartnerId(ctx.partnerId()));
        }

        return leads.stream()
                .filter(l -> branchId == null || branchId.equals(l.getAssignedPartnerId()))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadResponse> listUnassigned(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        List<Lead> leads = ctx.isOwner()
                ? leadRepository.findUnassignedByRootScope(ctx.partnerId())
                : leadRepository.findUnassignedByAssignedPartnerId(ctx.partnerId());
        return leads
                .stream().map(this::toResponse).toList();
    }

    /**
     * Lead của một staff cụ thể — công cụ giám sát của chủ trường, không phải cách
     * staff xem lead của đồng nghiệp. Hai cửa: phải là chủ sở hữu, và staff phải
     * thuộc phạm vi tenant mình.
     */
    @Override
    @Transactional(readOnly = true)
    public List<LeadResponse> listLeadsOfStaff(User user, Integer staffId) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can view another staff member's leads.");
        }
        if (!callerContextService.staffInScope(ctx, staffId)) {
            throw new ForbiddenException("Staff is not a member of your school.");
        }
        return leadRepository.findAllByRootScopeAndStaff(ctx.partnerId(), staffId)
                .stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public LeadDetailResponse getLead(User user, Integer id) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadAccessible(ctx, id);
        return buildDetail(lead);
    }

    private LeadDetailResponse buildDetail(Lead lead) {
        List<StageEventResponse> timeline = stageEventRepository
                .findByLeadIdOrderByCreatedAtAsc(lead.getId())
                .stream()
                .map(e -> StageEventResponse.builder()
                        .id(e.getId())
                        .fromStage(e.getFromStage() != null ? e.getFromStage().name() : null)
                        .toStage(e.getToStage().name())
                        .actorStaffId(e.getActorStaffId())
                        .createdAt(fmt(e.getCreatedAt()))
                        .build())
                .toList();

        List<ActivityResponse> activities = activityRepository
                .findByLeadIdOrderByOccurredAtDesc(lead.getId())
                .stream()
                .map(a -> ActivityResponse.builder()
                        .id(a.getId())
                        .type(a.getType().name())
                        .outcome(a.getOutcome() != null ? a.getOutcome().name() : null)
                        .content(a.getContent())
                        .durationSeconds(a.getDurationSeconds())
                        .actorStaffId(a.getActorStaffId())
                        .actorStaffName(staffName(a.getActorStaffId()))
                        .occurredAt(fmt(a.getOccurredAt()))
                        .createdAt(fmt(a.getCreatedAt()))
                        .build())
                .toList();

        return LeadDetailResponse.builder()
                .lead(toResponse(lead))
                .timeline(timeline)
                .activities(activities)
                .build();
    }

    // ─────────────────────────── Mutations ───────────────────────────

    @Override
    @Transactional
    public LeadResponse create(User user, CreateLeadRequest request) {
        CallerContext ctx = callerContextService.resolve(user);

        // Node sở hữu: mặc định node của người tạo. Người ở root có thể tạo hộ một
        // chi nhánh con — validate để không ghi lead sang tenant khác.
        Integer ownerPartnerId = request.ownerPartnerId() != null
                ? request.ownerPartnerId()
                : ctx.partnerId();
        if (!callerContextService.ownsNode(ctx, ownerPartnerId)) {
            throw new ForbiddenException("Branch does not belong to your school.");
        }

        // SALES tạo lead không gán → tự gán mình; role khác để trống chờ gán/claim.
        Integer assignee = request.assignedStaffId();
        if (assignee == null && ctx.isSales()) {
            assignee = ctx.staffId();
        }
        // A1-01/Q20: phụ huynh đã có lead mở (hoặc LOST) trong chuỗi thì không tạo lead thứ hai — ghi nhận lần liên hệ
        // này vào lead cũ và trả lead cũ.
        Lead returning = reuseExistingLead(ownerPartnerId, request.parentEmail(), request.parentPhone(),
                "MANUAL", leadContactSummary(request.note(), request.interests()), ctx.staffId());
        if (returning != null) return toResponse(returning);

        Staff assigneeStaff = assignee != null ? requireSalesInScope(ctx, assignee) : null;
        Integer assignedPartnerId = assigneeStaff != null ? assigneeStaff.getPartnerId() : ownerPartnerId;

        Lead lead = Lead.builder()
                .partnerId(ownerPartnerId)
                .sourcePartnerId(ownerPartnerId)
                .assignedPartnerId(assignedPartnerId)
                .assignedStaffId(assignee)
                .parentName(request.parentName())
                .parentPhone(request.parentPhone())
                .parentEmail(request.parentEmail())
                .childName(request.childName())
                .source(parseSource(request.source(), LeadSource.MANUAL))
                .stage(LeadStage.NEW)
                .expectedValue(request.expectedValue() != null ? request.expectedValue() : BigDecimal.ZERO)
                .note(request.note())
                .interests(request.interests())
                .preferredVisitDate(request.checkInDate())
                .build();
        leadRepository.save(lead);
        recordEvent(lead, null, LeadStage.NEW, ctx.staffId());
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse updateStage(User user, Integer id, UpdateStageRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadWritable(ctx, id);
        LeadStage target = parseStage(request.stage());
        LeadStage from = lead.getStage();
        if (target == from) return toResponse(lead);

        // SALES không được chốt WON bằng đổi-stage trơn: WON của sale BẮT BUỘC đi qua
        // convert (đính học viên + lớp → sinh đơn PENDING cho lễ tân/kế toán thu tiền).
        // Nếu không, sale bấm WON ở đây là tạo một deal tàng hình, không ai đi thu.
        // Chủ trường/admin vẫn đổi WON tự do (họ quản đơn đăng ký trực tiếp).
        if (target == LeadStage.WON && ctx.isSales()) {
            throw new BusinessException(
                    "Mark a lead won through the convert flow (attach a student and class), not a plain stage change.");
        }

        lead.setStage(target);
        leadRepository.save(lead);
        recordEvent(lead, from, target, ctx.staffId());
        return toResponse(lead);
    }

    /**
     * Gán / gỡ gán SALES. Chỉ chủ sở hữu — chủ trung tâm gán được cho staff bất kỳ
     * trong cây, chủ chi nhánh chỉ trong chi nhánh mình (cùng một phép kiểm scope).
     */
    @Override
    @Transactional
    public LeadResponse assign(User user, Integer id, AssignRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can reassign leads.");
        }
        Lead lead = loadWritable(ctx, id);

        Staff assignee = request.staffId() != null ? requireSalesInScope(ctx, request.staffId()) : null;
        if (assignee != null) {
            // Assignment to a person also moves operational ownership to that person's branch.
            lead.setAssignedPartnerId(assignee.getPartnerId());
        }

        lead.setAssignedStaffId(request.staffId());
        leadRepository.save(lead);
        notifyAssignee(lead, request.staffId());
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse route(User user, Integer id, RouteRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isRootOwner()) {
            throw new ForbiddenException("Only the root owner can route leads between branches.");
        }
        if (!callerContextService.ownsNode(ctx, request.partnerId())) {
            throw new ForbiddenException("Target branch does not belong to your school.");
        }

        Lead lead = loadWritable(ctx, id);
        lead.setAssignedPartnerId(request.partnerId());
        lead.setAssignedStaffId(null);
        leadRepository.save(lead);
        notifyUnassignedAtNode(lead);
        return toResponse(lead);
    }

    /**
     * Báo cho người vừa được giao lead. Nhắm đích một người: "lead giao cho bạn" phát
     * ra cả phòng thì vừa ồn vừa vô nghĩa với những người còn lại.
     *
     * <p>Chủ trường tự gán cho chính mình thì không tự báo mình — họ vừa bấm nút.</p>
     */
    private void notifyAssignee(Lead lead, Integer staffId) {
        if (staffId == null) return;
        staffRepository.findById(staffId)
                .map(s -> s.getUserId())
                .filter(Objects::nonNull)
                .ifPresent(assigneeUserId -> notificationService.notifyStaffUser(
                        rootOf(lead.getAssignedPartnerId()),
                        assigneeUserId,
                        StaffNotice.LEAD_ASSIGNED,
                        lead.getParentName(),
                        "/leads/" + lead.getId()));
    }

    /** Root của node sở hữu lead — khoá audience/topic của notification. */
    private Integer rootOf(Integer nodeId) {
        if (nodeId == null) return null;
        return partnerRepository.findById(nodeId)
                .map(p -> p.getParentId() != null ? p.getParentId() : p.getId())
                .orElse(nodeId);
    }

    /** Notify only the SALES and owner of the operational node; sibling branches stay isolated. */
    private void notifyUnassignedAtNode(Lead lead) {
        Integer nodeId = lead.getAssignedPartnerId();
        Integer rootId = rootOf(nodeId);

        staffRepository.findActiveWithUserByPartnerId(nodeId).stream()
                .filter(s -> s.getRole() == StaffRole.SALES && s.getUserId() != null)
                .map(Staff::getUserId)
                .distinct()
                .forEach(userId -> notificationService.notifyStaffUser(
                        rootId, userId, StaffNotice.LEAD_UNCLAIMED, lead.getParentName(), "/pipeline"));

        partnerRepository.findById(nodeId)
                .map(Partner::getUserId)
                .filter(Objects::nonNull)
                .ifPresent(userId -> notificationService.notifyStaffUser(
                        rootId, userId, StaffNotice.LEAD_UNCLAIMED, lead.getParentName(), "/pipeline"));
    }

    /**
     * Tải lead hiện tại của từng SALES + pool chưa gán. Chỉ chủ sở hữu.
     *
     * <p>Số đo là lead CÒN SỐNG đang ôm, KHÁC {@code totalLeads} của bảng xếp hạng
     * (cohort tháng): người tháng trước chốt hết vẫn "rảnh tay" tháng này. Fetch lead
     * một lần rồi gom theo người phụ trách — không quét lại cho từng SALES.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public WorkloadResponse workload(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can view lead workload.");
        }

        // Roster gồm cả SALES 0 lead — chủ trường cần thấy chỗ trống để chia bớt sang.
        List<Staff> salesStaff = staffRepository.findWithUserByPartnerIdAndRole(ctx.partnerId(), StaffRole.SALES);

        // WON/LOST đã rời tay người phụ trách nên không tính vào "tải".
        List<Lead> active = leadRepository.findAllByRootScope(ctx.partnerId()).stream()
                .filter(l -> l.getStage() != LeadStage.WON && l.getStage() != LeadStage.LOST)
                .toList();

        Map<Integer, List<Lead>> byStaff = new LinkedHashMap<>();
        int unassigned = 0;
        for (Lead l : active) {
            Integer sid = l.getAssignedStaffId();
            if (sid == null) {
                unassigned++;
            } else {
                byStaff.computeIfAbsent(sid, k -> new ArrayList<>()).add(l);
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<StaffWorkload> rows = salesStaff.stream()
                .map(s -> buildWorkload(s, byStaff.getOrDefault(s.getId(), List.of()), now))
                .sorted(java.util.Comparator.comparingInt(StaffWorkload::activeLeads).reversed())
                .toList();

        return WorkloadResponse.builder().rows(rows).unassigned(unassigned).build();
    }

    private StaffWorkload buildWorkload(Staff staff, List<Lead> leads, LocalDateTime now) {
        int newUnhandled = 0, overdue = 0;
        BigDecimal openValue = BigDecimal.ZERO;
        for (Lead l : leads) {
            if (l.getStage() == LeadStage.NEW) newUnhandled++;
            if (l.getNextFollowUpAt() != null && l.getNextFollowUpAt().isBefore(now)) overdue++;
            if (l.getExpectedValue() != null) openValue = openValue.add(l.getExpectedValue());
        }
        return StaffWorkload.builder()
                .staffId(staff.getId())
                .staffName(staff.getUser() != null ? staff.getUser().getFullName() : "—")
                .partnerId(staff.getPartnerId())
                .partnerName(staff.getPartner() != null ? staff.getPartner().getName() : null)
                .activeLeads(leads.size())
                .newUnhandled(newUnhandled)
                .overdueFollowUps(overdue)
                .openValue(openValue)
                .build();
    }

    /**
     * Dời nhiều lead sang một SALES (hoặc trả về pool) trong một lượt. Chỉ chủ sở hữu.
     *
     * <p>Atomic: một lead ngoài phạm vi làm cả lượt rollback — thà báo lỗi còn hơn
     * dời được nửa rồi để chủ trường đoán cái nào trượt. Notify GỘP một lần cho người
     * nhận: dời 30 lead không nên nổ 30 chuông.</p>
     */
    @Override
    @Transactional
    public List<LeadResponse> bulkAssign(User user, BulkAssignRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can reassign leads.");
        }
        Integer toStaffId = request.toStaffId();
        Staff targetStaff = toStaffId != null ? requireSalesInScope(ctx, toStaffId) : null;

        // Bỏ trùng nhưng giữ thứ tự client gửi — id lặp không được ghi hai lần.
        List<Integer> ids = request.leadIds().stream().filter(Objects::nonNull).distinct().toList();
        // Nạp trước cả lô lead + partner liên quan → findById trong loadWritable/toResponse trúng
        // cache cấp 1 (trước: vài câu mỗi lead). Luật kiểm quyền từng lead giữ nguyên.
        List<Lead> prefetched = leadRepository.findAllById(ids);
        partnerRepository.findAllById(prefetched.stream()
                .flatMap(l -> java.util.stream.Stream.of(l.getAssignedPartnerId(), l.getSourcePartnerId()))
                .filter(Objects::nonNull).distinct().toList());

        List<LeadResponse> changed = new ArrayList<>(ids.size());
        Lead sample = null;
        for (Integer id : ids) {
            Lead lead = loadWritable(ctx, id); // enforce scope từng lead
            if (targetStaff != null) {
                lead.setAssignedPartnerId(targetStaff.getPartnerId());
            }
            lead.setAssignedStaffId(toStaffId);
            leadRepository.save(lead);
            changed.add(toResponse(lead));
            sample = lead;
        }

        if (toStaffId != null && sample != null) {
            notifyBulkAssignee(toStaffId, ids.size(), sample);
        }
        return changed;
    }

    /** Một thông báo gộp cho người vừa được giao nhiều lead — link về phễu để xem hết. */
    private void notifyBulkAssignee(Integer staffId, int count, Lead sample) {
        staffRepository.findById(staffId)
                .map(Staff::getUserId)
                .filter(Objects::nonNull)
                .ifPresent(assigneeUserId -> notificationService.notifyStaffUser(
                        rootOf(sample.getAssignedPartnerId()),
                        assigneeUserId,
                        StaffNotice.LEAD_ASSIGNED,
                        count > 1 ? sample.getParentName() + " +" + (count - 1) : sample.getParentName(),
                        "/pipeline"));
    }

    /**
     * SALES tự nhận một lead CHƯA GÁN trong pool của đúng Partner mình.
     *
     * <p>WHY: intake public tạo lead với {@code assignedStaffId = null}. Nếu chỉ chủ
     * sở hữu mới gán được thì mọi lead từ form/fanpage đều nghẽn ở một người.</p>
     */
    @Override
    @Transactional
    public LeadResponse claim(User user, Integer id) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isSales() || ctx.staffId() == null) {
            throw new ForbiddenException("Only sales staff can claim a lead.");
        }
        Lead lead = leadRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + id));
        if (!ctx.partnerId().equals(lead.getAssignedPartnerId())) {
            throw new ForbiddenException("Lead is assigned to another branch.");
        }
        // Phép kiểm sớm để trả lỗi tử tế trong trường hợp thường gặp: lead đã có người
        // phụ trách từ lâu. Nó KHÔNG phải thứ chống cuộc đua — chuyện đó ở câu UPDATE.
        if (lead.getAssignedStaffId() != null) {
            throw new BusinessException("This lead is already assigned.");
        }

        // Người thua cuộc đua nhận đúng thông báo này, thay vì âm thầm tin lead là của
        // mình rồi gọi cho một phụ huynh mà đồng nghiệp vừa gọi xong.
        if (leadRepository.claimIfUnassigned(id, ctx.staffId(), ctx.partnerId()) == 0) {
            throw new BusinessException("Someone just claimed this lead.");
        }

        // `@Modifying` đi thẳng xuống DB, không qua persistence context, nên thực thể
        // `lead` đang cầm vẫn mang giá trị cũ. Đọc lại để trả về đúng trạng thái.
        Lead claimed = leadRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + id));
        return toResponse(claimed);
    }

    /**
     * Chốt WON. Nếu yêu cầu, tạo luôn học viên từ dữ liệu lead.
     *
     * <p>Tạo học viên đi qua {@link StudentService#createStudent} chứ không save
     * thẳng entity: ở đó mới có gate quota {@code plan_limits}, {@code resolveScope}
     * (học viên luôn neo pool ở root) và validate chi nhánh. Bỏ qua nó là tạo được
     * học viên vượt trần gói.</p>
     */
    @Override
    @Transactional
    public LeadResponse convert(User user, Integer id, ConvertRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadWritable(ctx, id);
        LeadStage from = lead.getStage();

        if (lead.getConvertedStudentId() != null) {
            // Đã WON + có học viên. Không link/tạo lại được, NHƯNG cho ghi danh bổ sung
            // vào lớp (idempotent — enrollFromConvert dedupe đơn trùng). Ngoài classId ra
            // thì convert lại chỉ là no-op → giữ báo lỗi như cũ.
            if (request.classId() != null) {
                enrollFromConvert(lead, request.classId());
                return toResponse(lead);
            }
            throw new BusinessException("This lead is already linked to a student.");
        }

        // Chốt WON = phải có người học THẬT và biết vào lớp nào. Ép cả hai để không đẻ ra
        // WON tàng hình (không học viên → chỉ là số pipeline ảo; không lớp → không sinh
        // được đơn PENDING nên bên thu tiền không bao giờ thấy). Chưa biết lớp thì lead
        // hãy còn ở TRIAL/CONSULTED, chưa phải WON.
        boolean willAttachStudent =
                request.studentId() != null || Boolean.TRUE.equals(request.createStudent());
        if (!willAttachStudent) {
            throw new BusinessException(
                    "A student is required to mark this lead won — link an existing one or create from the lead.");
        }
        if (request.classId() == null) {
            throw new BusinessException("A class is required to mark this lead won.");
        }

        // Chống WON rác (bơm tỉ lệ chuyển đổi): SALES không được chốt một lead chưa từng
        // liên hệ. Phải có ≥1 nhật ký chăm sóc (gọi/nhắn/gặp/ghi chú) mới cho WON. Chủ
        // trường không bị chặn — họ chốt walk-in tại quầy, không phải nguồn gaming.
        if (ctx.isSales() && !activityRepository.existsByLeadId(id)) {
            throw new BusinessException(
                    "Log at least one contact activity before marking this lead won.");
        }

        // Bổ khuyết thông tin phụ huynh còn thiếu (lead fanpage/hotline có mỗi SĐT) — ghi
        // đè vào lead để vừa hoàn thiện hồ sơ vừa để createStudentFromLead đọc ra giá trị mới.
        applyParentOverrides(lead, request);

        if (request.expectedValue() != null) {
            lead.setExpectedValue(request.expectedValue());
        }

        if (request.studentId() != null) {
            lead.setConvertedStudentId(request.studentId());
        } else if (Boolean.TRUE.equals(request.createStudent())) {
            lead.setConvertedStudentId(createStudentFromLead(ctx, lead, request));
        }

        lead.setStage(LeadStage.WON);
        leadRepository.save(lead);
        linkTrialBookingsToStudent(lead);
        if (from != LeadStage.WON) {
            recordEvent(lead, from, LeadStage.WON, ctx.staffId());
        }

        // Cầu nối sang luồng ghi danh: chốt WON không phải là doanh thu. Nếu SALES đã
        // biết lớp, sinh một RegistrationRequest PENDING để lễ tân/kế toán xác nhận
        // THANH TOÁN THẬT (proof + bank) ở web quản trị — nơi mới cấp MoovPass, xuất
        // hoá đơn và ghi revenue_ledger. expectedValue ở đây chỉ là số của SALES (KPI),
        // KHÔNG chạm sổ doanh thu để tránh đếm trùng deal chưa trả tiền.
        if (request.classId() != null) {
            enrollFromConvert(lead, request.classId());
        }
        return toResponse(lead);
    }

    /**
     * Gắn các lượt học thử của lead vào học viên vừa chuyển để hồ sơ học viên giữ lịch sử học thử. Lượt đã đến học thử
     * (ATTENDED) thành CONVERTED = "ở lại học sau buổi thử này"; lượt đã huỷ, vắng hoặc chưa diễn ra chỉ được gắn học viên.
     */
    private void linkTrialBookingsToStudent(Lead lead) {
        if (lead.getConvertedStudentId() == null) return;
        for (var booking : trialBookingRepository.findByLeadIdOrderByIdDesc(lead.getId())) {
            if (booking.getStatus() == com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.CANCELLED) continue;
            booking.setStudentId(lead.getConvertedStudentId());
            if (booking.getStatus() == com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.ATTENDED) {
                booking.setStatus(com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.CONVERTED);
            }
            trialBookingRepository.save(booking);
        }
    }

    /**
     * Sinh đơn ghi danh PENDING từ lead vừa WON.
     *
     * <p>Tái dụng {@link RegistrationService#registerClass} để đi qua đúng validate
     * (học viên đang học, lớp còn mở, khớp partner) và notify chủ trường — không dựng
     * entity tay. Đơn trùng (đã có ghi danh cùng lớp) được bỏ qua êm: chốt WON không
     * nên vỡ chỉ vì SALES bấm lại lớp đã ghi danh. Các lỗi khác (lớp đóng, HV nghỉ) vẫn
     * ném ra cho SALES thấy.</p>
     */
    /** Ghi đè field phụ huynh trên lead bằng giá trị nhập tay lúc chốt; chỉ khi có (non-blank). */
    private void applyParentOverrides(Lead lead, ConvertRequest request) {
        if (request.parentFullName() != null && !request.parentFullName().isBlank()) {
            lead.setParentName(request.parentFullName().trim());
        }
        if (request.parentEmail() != null && !request.parentEmail().isBlank()) {
            lead.setParentEmail(request.parentEmail().trim());
        }
        if (request.parentPhone() != null && !request.parentPhone().isBlank()) {
            lead.setParentPhone(request.parentPhone().trim());
        }
    }

    private void enrollFromConvert(Lead lead, Integer classId) {
        Integer studentId = lead.getConvertedStudentId();
        if (studentId == null) {
            throw new BusinessException("A student is required to enroll into a class on convert.");
        }
        // Đơn cũ đã từ chối / huỷ không chặn: chốt lead lại cùng lớp phải sinh được đơn mới.
        if (registrationRequestRepository.existsByStudentIdAndClassIdAndStatusNotIn(
                studentId, classId, com.moovpark.moovparkbackend.models.enums.RegistrationStatus.WITHOUT_SEAT)) {
            return;
        }
        Integer parentId = studentRepository.findById(studentId)
                .map(s -> s.getParentId())
                .orElse(null);
        RegistrationRequest reg = registrationService.registerClass(studentId, classId, parentId);
        // Neo về lead nguồn → lúc CONFIRMED quy được hoa hồng cho SALES sở hữu lead
        // (lead.assignedStaffId) và đối chiếu expectedValue vs tiền thu thật.
        reg.setLeadId(lead.getId());
        registrationRequestRepository.save(reg);
    }

    private Integer createStudentFromLead(CallerContext ctx, Lead lead, ConvertRequest request) {
        String studentName = request.studentFullName() != null && !request.studentFullName().isBlank()
                ? request.studentFullName()
                : lead.getChildName();
        if (studentName == null || studentName.isBlank()) {
            throw new BusinessException("Student name is required to convert this lead.");
        }

        // Học viên thuộc node đang xử lý lead, không phải node nguồn marketing.
        // Lead ở pool trụ sở của chuỗi nhiều chi nhánh chưa có chi nhánh nhà: người chốt chọn ngay lúc convert (UAT 11.3),
        // thay vì bị StudentService từ chối "Choose the student's home branch" rồi phải nhờ chủ trường phân lead trước.
        Integer branchId = ctx.rootId().equals(lead.getAssignedPartnerId())
                ? request.branchId()
                : lead.getAssignedPartnerId();

        Integer parentId = resolveParentForLead(ctx, lead, request.parentId());

        // Sẽ tạo phụ huynh mới (parentId null): username = email, hoặc SĐT E.164 khi lead không
        // có email. Username đã thuộc tài khoản KHÁC → StudentService sẽ ném lỗi kỹ thuật và
        // rollback CẢ cụm convert. Bắt sớm ở đây, báo rõ ràng để SALES sửa hoặc gắn PH có sẵn.
        String country = null;
        if (parentId == null) {
            country = partnerRepository.findById(ctx.rootId()).map(Partner::getCountry).orElse(null);
            String username = parentProvisioningService.usernameFor(
                    lead.getParentEmail(), lead.getParentPhone(), country);
            if (userRepository.existsByUsername(username)) {
                throw new BusinessException(
                        "'%s' is already registered to another account. Use a different email/phone or link the existing student."
                                .formatted(username));
            }
        }

        StudentCreateRequest req = new StudentCreateRequest(
                studentName,
                request.gender(),
                request.dateOfBirth(),
                // Chưa trả tiền vào lớp thì chưa phải "đang học" (không ăn quota); thu đủ tiền mới chuyển (B11).
                StudentStatus.PENDING_ENROLLMENT,
                parentId,
                // New-parent mode chỉ dùng khi parentId null (xem resolveParentForLead).
                lead.getParentName(),
                lead.getParentPhone(),
                lead.getParentEmail(),
                null,
                // userName/password null → StudentServiceImpl tạo tài khoản CHƯA kích hoạt + mã kích hoạt
                // (không còn mật khẩu mặc định chung).
                null,
                null,
                branchId,
                List.of(),
                null);

        return studentService.createStudent(
                req,
                new StudentAccessContext(ctx.partnerId(), ctx.isBranchOwner()));
    }

    /**
     * Phụ huynh: ưu tiên id truyền vào, rồi dedupe theo EMAIL, cuối cùng mới tạo mới.
     *
     * <p>Dedupe theo email (không theo tên) khớp luồng import Excel — username của
     * phụ huynh CHÍNH LÀ email và unique toàn hệ thống. Không dedupe thì convert
     * hai lead cùng một phụ huynh sẽ đẻ ra hai User trùng email và vỡ ở tầng DB.</p>
     *
     * @return id phụ huynh có sẵn, hoặc null để {@code createStudent} tự tạo.
     */
    private Integer resolveParentForLead(CallerContext ctx, Lead lead, Integer requestedParentId) {
        if (requestedParentId != null) {
            return requestedParentId;
        }
        String email = lead.getParentEmail();
        String phone = lead.getParentPhone();
        boolean hasEmail = email != null && !email.isBlank();
        boolean hasPhone = phone != null && !phone.isBlank();
        if (!hasEmail && !hasPhone) {
            throw new BusinessException(
                    "Parent phone or email is required to create a student from this lead.");
        }
        // 1) SĐT là khoá chính (đa số lead VN chỉ có SĐT) — so theo E.164 để "+84" và "0"
        //    ra cùng một PH. Quét PH của tenant: convert lead là thao tác lẻ, chấp nhận O(n).
        if (hasPhone) {
            String country = partnerRepository.findById(ctx.rootId()).map(Partner::getCountry).orElse(null);
            Optional<String> e164 = PhoneCanonicalizer.toE164(phone, country);
            if (e164.isPresent()) {
                for (Parent p : parentRepository.findByPartnerId(ctx.rootId())) {
                    if (PhoneCanonicalizer.toE164(p.getPhone(), country).filter(e164.get()::equals).isPresent()) {
                        return p.getId();
                    }
                }
            }
        }
        if (!hasEmail) return null;
        // 2) Email. Phụ huynh neo ở root; chấp nhận cả legacy neo ở chi nhánh con.
        return parentRepository.findByEmail(email)
                .filter(p -> p.getPartnerId() == ctx.rootId()
                        || (p.getPartner() != null
                            && ctx.rootId().equals(p.getPartner().getParentId())))
                .map(p -> p.getId())
                .orElse(null);
    }

    /**
     * Intake public. {@code slug} định danh tenant; {@code branchId} (tuỳ chọn) cho
     * phép form/fanpage của một chi nhánh đẩy lead thẳng về chi nhánh đó.
     */
    @Override
    @Transactional
    public void submitPublic(String slug, PublicLeadRequest request) {
        submitPublicLead(slug, request);
    }

    @Override
    @Transactional(readOnly = true)
    public Lead writableLead(User user, Integer id) {
        return loadWritable(callerContextService.resolve(user), id);
    }

    @Override
    @Transactional
    public Integer submitPublicLead(String slug, PublicLeadRequest request) {
        // Form này SỐNG TRÊN website của tenant → website tạm ngưng thì form cũng không
        // nhận nữa. Webhook fanpage/Zalo (submitFromWebhook) CỐ Ý không đi qua luật này:
        // nó không nằm trên website, xác thực bằng intake_token riêng của tenant, và là
        // đường vào CRM của chính họ — chặn nó là làm mất lead không liên quan add-on.
        return createWebLead(publicWebsitePolicy.requireOpenPublicSite(slug), request);
    }

    @Override
    @Transactional
    public void submitFromWebhook(String slug, PublicLeadRequest request) {
        createWebLead(publicWebsitePolicy.requireTenantRoot(slug), request);
    }

    private Integer createWebLead(Partner partner, PublicLeadRequest request) {
        Integer ownerPartnerId = partner.getId();
        if (request.branchId() != null && !request.branchId().equals(partner.getId())) {
            Partner branch = partnerRepository.findById(request.branchId())
                    .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
            if (!partner.getId().equals(branch.getParentId())) {
                throw new BusinessException("Branch does not belong to this school.");
            }
            ownerPartnerId = branch.getId();
        }

        LeadSource webSource = parseSource(request.source(), LeadSource.WEB_FORM);
        Lead returning = reuseExistingLead(ownerPartnerId, request.parentEmail(), request.parentPhone(),
                webSource.name(), leadContactSummary(request.note(), request.interests()), null);
        if (returning != null) {
            if (returning.getChildName() == null || returning.getChildName().isBlank()) {
                returning.setChildName(request.childName());
                leadRepository.save(returning);
            }
            return returning.getId();
        }

        Lead lead = Lead.builder()
                .partnerId(ownerPartnerId)
                .sourcePartnerId(ownerPartnerId)
                .assignedPartnerId(ownerPartnerId)
                .parentName(request.parentName())
                .parentPhone(request.parentPhone())
                .parentEmail(request.parentEmail())
                .childName(request.childName())
                .source(parseSource(request.source(), LeadSource.WEB_FORM))
                .stage(LeadStage.NEW)
                .note(request.note())
                .interests(request.interests())
                .preferredVisitDate(request.checkInDate())
                .build();
        leadRepository.save(lead);
        recordEvent(lead, null, LeadStage.NEW, null);

        notifyUnassignedAtNode(lead);
        return lead.getId();
    }

    @Override
    @Transactional
    public Integer submitGrowthProfileConsultation(Integer ownerPartnerId, String parentName, String parentPhone,
                                                    String parentEmail, String childName, String courseTitle,
                                                    Integer profileId) {
        if (!partnerRepository.existsById(ownerPartnerId)) {
            throw new ResourceNotFoundException("Partner not found: " + ownerPartnerId);
        }
        Lead returning = reuseExistingLead(ownerPartnerId, parentEmail, parentPhone, LeadSource.WEB_FORM.name(),
                "[GROWTH_PROFILE] Approved profile #" + profileId + " · Course consultation: " + courseTitle, null);
        if (returning != null) return returning.getId();
        Lead lead = Lead.builder()
                .partnerId(ownerPartnerId)
                .sourcePartnerId(ownerPartnerId)
                .assignedPartnerId(ownerPartnerId)
                .parentName(parentName)
                .parentPhone(parentPhone)
                .parentEmail(parentEmail)
                .childName(childName)
                .source(LeadSource.WEB_FORM)
                .stage(LeadStage.NEW)
                .note("[GROWTH_PROFILE] Approved profile #" + profileId)
                .interests("Course consultation: " + courseTitle)
                .build();
        leadRepository.save(lead);
        recordEvent(lead, null, LeadStage.NEW, null);
        notifyUnassignedAtNode(lead);
        return lead.getId();
    }

    // ─────────────────────── AI intake (moovpark-ai-service) ───────────────────────

    /** Trùng SĐT hoặc email trong cửa sổ này = cùng phụ huynh đang chat lại → gộp. */
    private static final int AI_DEDUPE_DAYS = 7;

    /** Tên tạm khi khách đưa SĐT mà chưa xưng tên (AI hỏi tên ở lượt sau → cập nhật). */
    private static final String AI_PLACEHOLDER_NAME_VI = "Khách chat AI";
    private static final String AI_PLACEHOLDER_NAME_EN = "AI chat visitor";

    private static boolean isAiPlaceholderName(String name) {
        return name == null || name.isBlank()
                || AI_PLACEHOLDER_NAME_VI.equalsIgnoreCase(name.trim())
                || AI_PLACEHOLDER_NAME_EN.equalsIgnoreCase(name.trim());
    }

    @Override
    @Transactional
    public AiLeadResponse submitFromAi(AiLeadRequest request) {
        Partner partner = partnerRepository.findById(request.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + request.partnerId()));
        Integer nodeId = partner.getId();

        String intent = request.intent() == null || request.intent().isBlank() ? "WARM" : request.intent().trim().toUpperCase();
        StringBuilder note = new StringBuilder("[AI · ").append(intent).append("] ").append(request.summary().trim());
        if (request.children() != null && !request.children().isEmpty()) {
            note.append("\nChildren:");
            request.children().stream().filter(c -> c != null && c.age() != null).forEach(c -> {
                note.append("\n- ").append(c.age()).append(" years old");
                if (c.interest() != null && !c.interest().isBlank()) note.append(" · ").append(c.interest().trim());
            });
        } else if (request.childAge() != null) note.append("\nChild age: ").append(request.childAge());
        if (request.area() != null && !request.area().isBlank()) note.append("\nArea: ").append(request.area().trim());
        note.append("\nChat: ").append(request.chatId());

        String phone = request.parentPhone() == null || request.parentPhone().isBlank() ? null : request.parentPhone().trim();
        String email = request.parentEmail() == null || request.parentEmail().isBlank() ? null : request.parentEmail().trim().toLowerCase();

        // Dedupe theo SĐT hoặc email (blind index) tại node, cửa sổ 7 ngày.
        LocalDateTime since = LocalDateTime.now().minusDays(AI_DEDUPE_DAYS);
        // leadId chỉ hợp lệ khi lead do CHÍNH chat này tạo (note luôn có dòng "Chat: <chatId>"): chặn
        // nhiều lớp với ai-service — lead_id lạ (prompt injection, bug) không được ghi vào lead khách khác
        // cùng node (review AI 2026-09-25 P0-6). Không khớp → rơi xuống dedupe theo SĐT/email như lead mới.
        String chatMarker = "Chat: " + request.chatId();
        Lead existing = request.leadId() == null ? null : leadRepository.findById(request.leadId())
                .filter(l -> l.getSource() == LeadSource.AI_CHAT && l.getSourcePartnerId().equals(nodeId))
                .filter(l -> l.getNote() != null && l.getNote().lines().anyMatch(chatMarker::equals))
                .orElse(null);
        if (existing == null) existing = leadRepository.findSiblingLeadsAtNode(nodeId, -1, email, phone).stream()
                .filter(l -> l.getCreatedAt() != null && l.getCreatedAt().isAfter(since))
                .findFirst()
                .orElse(null);
        if (existing != null) {
            existing.setNote(existing.getNote() == null || existing.getNote().isBlank()
                    ? note.toString()
                    : existing.getNote() + "\n---\n" + note);
            // Khách xưng tên SAU khi đã đưa SĐT (ai-service gọi lại create_lead) → thay tên tạm.
            // Chỉ ghi đè tên tạm/rỗng — không đè tên nhân viên đã sửa tay.
            if (request.parentName() != null && !request.parentName().isBlank()
                    && isAiPlaceholderName(existing.getParentName())) {
                existing.setParentName(request.parentName().trim());
            }
            if ((existing.getParentPhone() == null || existing.getParentPhone().isBlank()) && phone != null) {
                existing.setParentPhone(phone);
            }
            if ((existing.getParentEmail() == null || existing.getParentEmail().isBlank()) && email != null) {
                existing.setParentEmail(email);
            }
            if (existing.getInterests() == null || existing.getInterests().isBlank()) {
                existing.setInterests(request.interests());
            }
            if (existing.getPreferredVisitDate() == null && request.preferredVisitDate() != null) {
                existing.setPreferredVisitDate(request.preferredVisitDate());
            }
            existing.setLastActivityAt(LocalDateTime.now());
            leadRepository.save(existing);
            activityRepository.save(LeadActivity.builder()
                    .leadId(existing.getId())
                    .type(LeadActivityType.NOTE)
                    .content("AI chat (" + intent + "): " + request.summary().trim())
                    .occurredAt(LocalDateTime.now())
                    .build());
            return new AiLeadResponse(existing.getId(), true);
        }

        String parentName = request.parentName() == null || request.parentName().isBlank()
                ? ("vi".equalsIgnoreCase(partner.getSourceLang()) ? AI_PLACEHOLDER_NAME_VI : AI_PLACEHOLDER_NAME_EN)
                : request.parentName().trim();
        Lead lead = Lead.builder()
                .partnerId(nodeId)
                .sourcePartnerId(nodeId)
                .assignedPartnerId(nodeId)
                .parentName(parentName)
                .parentPhone(phone)
                .parentEmail(email)
                .source(LeadSource.AI_CHAT)
                .stage(LeadStage.NEW)
                .note(note.toString())
                .interests(request.interests())
                .preferredVisitDate(request.preferredVisitDate())
                .lastActivityAt(LocalDateTime.now())
                .build();
        leadRepository.save(lead);
        recordEvent(lead, null, LeadStage.NEW, null);
        notifyUnassignedAtNode(lead);
        return new AiLeadResponse(lead.getId(), false);
    }

    @Override
    @Transactional(readOnly = true)
    public void requestAiHandoff(AiHandoffRequest request) {
        Partner partner = partnerRepository.findById(request.partnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + request.partnerId()));
        Integer nodeId = partner.getId();
        Integer rootId = rootOf(nodeId);
        String subject = request.reason().trim();

        staffRepository.findActiveWithUserByPartnerId(nodeId).stream()
                .filter(st -> st.getRole() == StaffRole.SALES && st.getUserId() != null)
                .map(Staff::getUserId)
                .distinct()
                .forEach(userId -> notificationService.notifyStaffUser(
                        rootId, userId, StaffNotice.AI_HANDOFF, subject, "/pipeline"));
        if (partner.getUserId() != null) {
            notificationService.notifyStaffUser(rootId, partner.getUserId(), StaffNotice.AI_HANDOFF, subject, "/pipeline");
        }
    }

    // ─────────────────────── Webhook intake (fanpage / Zalo) ───────────────────────

    /**
     * Chỉ chủ TRUNG TÂM đụng được token, giống SLA: webhook gắn với slug của root,
     * nên một chi nhánh xoay token sẽ làm chết webhook của cả trường.
     */
    private Partner rootPartnerFor(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isRootOwner()) {
            throw new ForbiddenException("Only the head-office owner can manage the intake webhook.");
        }
        return partnerRepository.findById(ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + ctx.rootId()));
    }

    /** Đường dẫn TUYỆT ĐỐI tính từ gốc host (kèm {@code /api}) — client chỉ việc nối base URL. */
    private static String webhookPathFor(Partner root) {
        return "/api/public/tenants/" + root.getSlug() + "/leads/webhook";
    }

    @Override
    @Transactional(readOnly = true)
    public IntakeTokenStatus getIntakeToken(User user) {
        Partner root = rootPartnerFor(user);
        String token = root.getIntakeToken();
        return IntakeTokenStatus.builder()
                .enabled(token != null && !token.isBlank())
                .webhookPath(webhookPathFor(root))
                .signatureHeader(SIGNATURE_HEADER)
                .build();
    }

    /**
     * 32 byte ngẫu nhiên → 64 ký tự hex, vừa khít {@code partners.intake_token}.
     * {@link SecureRandom} chứ không phải {@code Math.random()}: token này là khoá ký
     * HMAC, đoán được nó nghĩa là giả mạo được lead từ fanpage.
     */
    @Override
    @Transactional
    public IntakeTokenSecret rotateIntakeToken(User user) {
        Partner root = rootPartnerFor(user);

        byte[] raw = new byte[32];
        SECURE_RANDOM.nextBytes(raw);
        String token = HexFormat.of().formatHex(raw);

        root.setIntakeToken(token);
        partnerRepository.save(root);

        // Lần duy nhất token rời khỏi server. Không có endpoint đọc lại — mất thì xoay.
        return IntakeTokenSecret.builder()
                .token(token)
                .webhookPath(webhookPathFor(root))
                .signatureHeader(SIGNATURE_HEADER)
                .build();
    }

    @Override
    @Transactional
    public void revokeIntakeToken(User user) {
        Partner root = rootPartnerFor(user);
        root.setIntakeToken(null);
        partnerRepository.save(root);
    }

    // ─────────────────────────── Nhật ký chăm sóc ───────────────────────────

    /**
     * Ghi một việc đã làm với lead, và (tuỳ chọn) đặt luôn hẹn liên hệ lại.
     *
     * <p>Hai tác dụng phụ có chủ đích:</p>
     * <ol>
     *   <li><b>Tự đẩy NEW → CONTACTED</b> khi việc vừa ghi là một lần CHẠM thật
     *       (gọi/Zalo/email/gặp). WHY: response-time KPI đo khoảng NEW→liên hệ đầu.
     *       Nếu chờ SALES nhớ kéo thẻ thì con số đó đo trí nhớ, không đo tốc độ
     *       phản hồi. Ghi chú nội bộ (NOTE) không đẩy — nó không chạm phụ huynh.</li>
     *   <li><b>Cập nhật {@code lastActivityAt}</b> để kanban biết thẻ nào đang nguội
     *       mà không phải quét bảng nhật ký cho từng thẻ.</li>
     * </ol>
     */
    @Override
    @Transactional
    public LeadDetailResponse logActivity(User user, Integer id, LogActivityRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadWritable(ctx, id);

        LeadActivityType type = parseActivityType(request.type());
        LocalDateTime occurredAt = request.occurredAt() != null ? request.occurredAt() : LocalDateTime.now();
        if (occurredAt.isAfter(LocalDateTime.now().plusMinutes(5))) {
            // Cho lệch 5 phút vì đồng hồ máy client, nhưng ghi việc ở tương lai thì
            // response-time và activityCount của tháng đó đều sai.
            throw new BusinessException("Activity cannot be logged in the future.");
        }

        activityRepository.save(LeadActivity.builder()
                .leadId(lead.getId())
                .actorStaffId(ctx.staffId())
                .type(type)
                .outcome(parseOutcome(request.outcome()))
                .content(request.content())
                .durationSeconds(request.durationSeconds())
                .occurredAt(occurredAt)
                .build());

        // Mốc chăm sóc gần nhất chỉ tiến, không lùi — ghi bù một cuộc gọi cũ không
        // được làm lead trông "vừa mới đụng tới".
        if (lead.getLastActivityAt() == null || occurredAt.isAfter(lead.getLastActivityAt())) {
            lead.setLastActivityAt(occurredAt);
        }

        if (request.nextFollowUpAt() != null) {
            lead.setNextFollowUpAt(request.nextFollowUpAt());
        }

        if (type.isContact() && lead.getStage() == LeadStage.NEW) {
            lead.setStage(LeadStage.CONTACTED);
            leadRepository.save(lead);
            recordEvent(lead, LeadStage.NEW, LeadStage.CONTACTED, ctx.staffId());
        } else {
            leadRepository.save(lead);
        }

        return buildDetail(lead);
    }

    /** Đặt / xoá hẹn liên hệ lại. {@code at} null = xoá. */
    @Override
    @Transactional
    public LeadResponse setFollowUp(User user, Integer id, SetFollowUpRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadWritable(ctx, id);
        lead.setNextFollowUpAt(request.at());
        leadRepository.save(lead);
        return toResponse(lead);
    }

    /**
     * Việc cần làm hôm nay. Staff thấy lead của mình; chủ sở hữu thấy cả phạm vi
     * (để biết chi nhánh nào đang bỏ rơi phụ huynh).
     */
    @Override
    @Transactional(readOnly = true)
    public List<LeadResponse> listFollowUps(User user, int days) {
        CallerContext ctx = callerContextService.resolve(user);
        // Chặn quét vô hạn; 0 ngày = chỉ quá hạn + hết hôm nay.
        int span = Math.min(Math.max(days, 0), 90);
        LocalDateTime until = LocalDateTime.now().toLocalDate().plusDays(span).atTime(23, 59, 59);

        List<Lead> due = ctx.isOwner()
                ? leadRepository.findDueFollowUps(ctx.partnerId(), until)
                : leadRepository.findDueFollowUpsForStaff(ctx.partnerId(), ctx.staffId(), until);

        return due.stream().map(this::toResponse).toList();
    }

    /**
     * Lead nguội — không ai hẹn, không ai đụng tới quá {@code days} ngày.
     *
     * <p>Chốt chặn ngưỡng ≥ 1 ngày: {@code days = 0} sẽ gọi mọi lead vừa tạo sáng nay
     * là "nguội", biến cảnh báo thành tiếng ồn và người dùng sẽ học cách phớt lờ nó.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public List<LeadResponse> listStaleLeads(User user, int days) {
        CallerContext ctx = callerContextService.resolve(user);
        int span = Math.min(Math.max(days, 1), 90);
        LocalDateTime since = LocalDateTime.now().minusDays(span);

        List<Lead> stale = ctx.isOwner()
                ? leadRepository.findStaleLeads(ctx.partnerId(), since)
                : leadRepository.findStaleLeadsForStaff(ctx.partnerId(), ctx.staffId(), since);

        return stale.stream().map(this::toResponse).toList();
    }

    /**
     * Hồ sơ 360°. Phạm vi kiểm ở đây (một chỗ duy nhất), lắp dữ liệu giao cho
     * {@link LeadParentProfileService} — nó cần bảy repository và không nên sống ở đây.
     */
    @Override
    @Transactional(readOnly = true)
    public ParentProfileResponse parentProfile(User user, Integer id) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadAccessible(ctx, id);
        return parentProfileService.build(lead, ctx);
    }

    // ─────────────────────────── Helpers ───────────────────────────

    /** Load lead + enforce scope (tenant + gán cho SALES). */
    private Lead loadAccessible(CallerContext ctx, Integer id) {
        Lead lead = leadRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + id));
        if (!inScope(ctx, lead)) {
            throw new ForbiddenException("Lead does not belong to your school.");
        }
        // Staff chỉ thao tác lead của mình. Lead chưa gán thì phải claim trước.
        if (!ctx.isOwner() && !Objects.equals(lead.getAssignedStaffId(), ctx.staffId())) {
            throw new ForbiddenException("This lead is not assigned to you.");
        }
        return lead;
    }

    /**
     * GHI lead: như {@link #loadAccessible}, cộng luật P4.3 (§11.3 luật 3) — lead đã giao cho đơn vị
     * do công ty khác vận hành là khách của họ: người ở trụ sở chỉ XEM (pipeline root "chỉ xem lead
     * của đơn vị đối tác", §11.5). Giao lead MỚI cho đối tác (tạo/route tới) vẫn được — đó là phân
     * lead, không phải xử lý hộ.
     */
    private Lead loadWritable(CallerContext ctx, Integer id) {
        Lead lead = loadAccessible(ctx, id);
        operatingUnitService.assertRootMayOperate(ctx.isRootNode() && ctx.persona().isTenant(),
                lead.getAssignedPartnerId());
        return lead;
    }

    /**
     * assignedPartnerId là boundary vận hành: root owner phủ cả cây, branch owner/staff chỉ
     * phủ đúng node mình. Staff còn bị lọc tiếp theo assignedStaffId trong loadAccessible.
     */
    private boolean inScope(CallerContext ctx, Lead lead) {
        if (ctx.partnerId().equals(lead.getAssignedPartnerId())) return true;
        if (!ctx.isOwner()) return false;
        return partnerRepository.findById(lead.getAssignedPartnerId())
                .map(Partner::getParentId)
                .map(ctx.partnerId()::equals)
                .orElse(false);
    }

    private static String leadContactSummary(String note, String interests) {
        String n = note == null ? "" : note.trim();
        String i = interests == null || interests.isBlank() ? "" : "Interests: " + interests.trim();
        return (n + (n.isEmpty() || i.isEmpty() ? "" : "\n") + i).trim();
    }

    /**
     * Chống trùng lead trong cả chuỗi (A1-01/Q20). Tìm lead của cùng phụ huynh (SĐT hoặc email) ở bất kỳ chi nhánh nào của
     * trung tâm: ưu tiên lead còn mở, sau đó lead LOST (mở lại); lead đã WON bỏ qua vì đã thành học viên, lần hỏi này là nhu
     * cầu mới. Có thì ghi hoạt động "quay lại qua kênh X", giữ người phụ trách nếu còn làm việc, báo họ.
     *
     * @return lead đã dùng lại, hoặc null nếu cần tạo lead mới
     */
    private Lead reuseExistingLead(Integer nodeId, String rawEmail, String rawPhone, String via, String detail,
                                   Integer actorStaffId) {
        String email = rawEmail == null || rawEmail.isBlank() ? null : rawEmail.trim().toLowerCase();
        String phone = rawPhone == null || rawPhone.isBlank() ? null : rawPhone.trim();
        if (email == null && phone == null) return null;
        Integer rootId = rootOf(nodeId);
        List<Lead> candidates = leadRepository.findSiblingLeads(rootId, -1, email, phone).stream()
                .filter(l -> l.getStage() != LeadStage.WON).toList();
        Lead existing = candidates.stream().filter(l -> l.getStage() != LeadStage.LOST).findFirst()
                .or(() -> candidates.stream().findFirst()).orElse(null);
        if (existing == null) return null;

        LocalDateTime now = LocalDateTime.now();
        activityRepository.save(LeadActivity.builder()
                .leadId(existing.getId())
                .actorStaffId(actorStaffId)
                .type(LeadActivityType.NOTE)
                .content("Returned via " + via + (detail == null || detail.isBlank() ? "" : ": " + detail))
                .occurredAt(now)
                .build());
        existing.setLastActivityAt(now);
        if (existing.getStage() == LeadStage.LOST) {
            // Mở lại; giữ người phụ trách nếu còn làm việc, nếu không trả về hàng chờ chưa gán.
            LeadStage from = existing.getStage();
            existing.setStage(LeadStage.NEW);
            boolean ownerStillActive = existing.getAssignedStaffId() != null
                    && staffRepository.findById(existing.getAssignedStaffId()).map(Staff::isActive).orElse(false);
            if (!ownerStillActive) existing.setAssignedStaffId(null);
            recordEvent(existing, from, LeadStage.NEW, actorStaffId);
        }
        leadRepository.save(existing);

        Integer assignee = existing.getAssignedStaffId();
        if (assignee != null) {
            staffRepository.findById(assignee).map(Staff::getUserId).filter(Objects::nonNull)
                    .ifPresent(userId -> notificationService.notifyStaffUser(rootId, userId, StaffNotice.LEAD_RETURNED,
                            existing.getParentName(), "/pipeline"));
        } else {
            notifyUnassignedAtNode(existing);
        }
        return existing;
    }

    private void recordEvent(Lead lead, LeadStage from, LeadStage to, Integer actorStaffId) {
        stageEventRepository.save(LeadStageEvent.builder()
                .leadId(lead.getId())
                .fromStage(from)
                .toStage(to)
                .actorStaffId(actorStaffId)
                .build());
    }

    /** Tên staff theo id. Null-safe cả hai đầu (staff hệ thống / staff đã xoá). */
    private String staffName(Integer staffId) {
        if (staffId == null) return null;
        return staffRepository.findById(staffId)
                .map(s -> s.getUser() != null ? s.getUser().getFullName() : null)
                .orElse(null);
    }

    private Staff requireSalesInScope(CallerContext ctx, Integer staffId) {
        if (!ctx.isOwner() && !Objects.equals(ctx.staffId(), staffId)) {
            throw new ForbiddenException("Staff cannot assign a lead to another salesperson.");
        }
        Staff staff = staffRepository.findByIdAndRootScopeWithUser(staffId, ctx.partnerId())
                .orElseThrow(() -> new ForbiddenException("Assignee is not a staff member of your school."));
        if (staff.getRole() != StaffRole.SALES) {
            throw new BusinessException("Leads can only be assigned to sales staff.");
        }
        return staff;
    }

    private LeadResponse toResponse(Lead l) {
        String staffName = staffName(l.getAssignedStaffId());
        String sourcePartnerName = partnerRepository.findById(l.getSourcePartnerId())
                .map(Partner::getName)
                .orElse(null);
        Partner assignedNode = partnerRepository.findById(l.getAssignedPartnerId()).orElse(null);
        String assignedPartnerName = assignedNode != null ? assignedNode.getName() : null;
        boolean partnerRun = assignedNode != null && assignedNode.getParentId() != null
                && assignedNode.getOperatedBy() == com.moovpark.moovparkbackend.models.enums.OperatedBy.THIRD_PARTY;

        return LeadResponse.builder()
                .id(l.getId())
                .partnerId(l.getAssignedPartnerId())
                .partnerName(assignedPartnerName)
                .sourcePartnerId(l.getSourcePartnerId())
                .sourcePartnerName(sourcePartnerName)
                .assignedPartnerId(l.getAssignedPartnerId())
                .assignedPartnerName(assignedPartnerName)
                .partnerRun(partnerRun)
                .assignedStaffId(l.getAssignedStaffId())
                .assignedStaffName(staffName)
                .parentName(l.getParentName())
                .parentPhone(l.getParentPhone())
                .parentEmail(l.getParentEmail())
                .childName(l.getChildName())
                .source(l.getSource() != null ? l.getSource().name() : null)
                .stage(l.getStage().name())
                .expectedValue(l.getExpectedValue())
                .note(l.getNote())
                .interests(l.getInterests())
                .preferredVisitDate(l.getPreferredVisitDate())
                .convertedStudentId(l.getConvertedStudentId())
                .nextFollowUpAt(fmt(l.getNextFollowUpAt()))
                .lastActivityAt(fmt(l.getLastActivityAt()))
                .createdAt(fmt(l.getCreatedAt()))
                .updatedAt(fmt(l.getUpdatedAt()))
                .build();
    }

    private static String fmt(LocalDateTime t) {
        return t != null ? t.toString() : null;
    }

    private static LeadStage parseStage(String raw) {
        try {
            return LeadStage.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException("Invalid lead stage: " + raw);
        }
    }

    private static LeadSource parseSource(String raw, LeadSource fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return LeadSource.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static LeadActivityType parseActivityType(String raw) {
        try {
            return LeadActivityType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException("Invalid activity type: " + raw);
        }
    }

    /**
     * Kết quả liên hệ. Rỗng = không ghi nhận (hợp lệ với ZALO/EMAIL/NOTE). Sai giá
     * trị thì ném lỗi thay vì nuốt — khác {@code parseSource}, vì ở đây không có
     * mặc định nào đúng và một outcome sai âm thầm sẽ bóp méo báo cáo cuộc gọi.
     */
    private static CallOutcome parseOutcome(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return CallOutcome.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid call outcome: " + raw);
        }
    }
}
