package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.StageEventResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.LeadStageEvent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.StudentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class LeadServiceImpl implements LeadService {

    /**
     * Mật khẩu mặc định cho tài khoản phụ huynh sinh ra từ convert — khớp luồng
     * import Excel. Phụ huynh đổi qua "quên mật khẩu".
     */
    private static final String DEFAULT_PARENT_PASSWORD = "Moovpark@123";

    private final LeadRepository leadRepository;
    private final LeadStageEventRepository stageEventRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final ParentRepository parentRepository;
    private final CallerContextService callerContextService;
    private final StudentService studentService;

    // ─────────────────────────── Queries ───────────────────────────

    /**
     * Chủ sở hữu (trung tâm hoặc chi nhánh) thấy mọi lead trong phạm vi node mình.
     * Staff chỉ thấy lead được gán cho mình — cộng thêm lead CHƯA GÁN trong phạm vi,
     * để lead từ intake public không nằm chết chờ chủ trường gán tay.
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
            leads.addAll(leadRepository.findUnassignedByRootScope(ctx.partnerId()));
        }

        return leads.stream()
                .filter(l -> branchId == null || branchId.equals(l.getPartnerId()))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadResponse> listUnassigned(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return leadRepository.findUnassignedByRootScope(ctx.partnerId())
                .stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public LeadDetailResponse getLead(User user, Integer id) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadAccessible(ctx, id);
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
        return LeadDetailResponse.builder().lead(toResponse(lead)).timeline(timeline).build();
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
        if (!callerContextService.staffInScope(ctx, assignee)) {
            throw new ForbiddenException("Assignee is not a staff member of your school.");
        }

        Lead lead = Lead.builder()
                .partnerId(ownerPartnerId)
                .assignedStaffId(assignee)
                .parentName(request.parentName())
                .parentPhone(request.parentPhone())
                .parentEmail(request.parentEmail())
                .childName(request.childName())
                .source(parseSource(request.source(), LeadSource.MANUAL))
                .stage(LeadStage.NEW)
                .expectedValue(request.expectedValue() != null ? request.expectedValue() : BigDecimal.ZERO)
                .note(request.note())
                .build();
        leadRepository.save(lead);
        recordEvent(lead, null, LeadStage.NEW, ctx.staffId());
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse updateStage(User user, Integer id, UpdateStageRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        Lead lead = loadAccessible(ctx, id);
        LeadStage target = parseStage(request.stage());
        LeadStage from = lead.getStage();
        if (target == from) return toResponse(lead);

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
        Lead lead = loadAccessible(ctx, id);

        // Không validate ở đây thì lead bị gán cho staff ngoài phạm vi → không SALES
        // nào query ra được nữa, KPI cũng không đếm. Lead thành mồ côi.
        if (!callerContextService.staffInScope(ctx, request.staffId())) {
            throw new ForbiddenException("Assignee is not a staff member of your school.");
        }

        lead.setAssignedStaffId(request.staffId());
        leadRepository.save(lead);
        return toResponse(lead);
    }

    /**
     * SALES tự nhận một lead CHƯA GÁN trong phạm vi mình.
     *
     * <p>WHY: intake public tạo lead với {@code assignedStaffId = null}. Nếu chỉ chủ
     * sở hữu mới gán được thì mọi lead từ form/fanpage đều nghẽn ở một người.</p>
     */
    @Override
    @Transactional
    public LeadResponse claim(User user, Integer id) {
        CallerContext ctx = callerContextService.resolve(user);
        if (ctx.staffId() == null) {
            throw new ForbiddenException("Only staff can claim a lead.");
        }
        Lead lead = leadRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + id));
        if (!inScope(ctx, lead)) {
            throw new ForbiddenException("Lead does not belong to your school.");
        }
        if (lead.getAssignedStaffId() != null) {
            throw new BusinessException("This lead is already assigned.");
        }
        lead.setAssignedStaffId(ctx.staffId());
        leadRepository.save(lead);
        return toResponse(lead);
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
        Lead lead = loadAccessible(ctx, id);
        LeadStage from = lead.getStage();

        if (lead.getConvertedStudentId() != null) {
            throw new BusinessException("This lead is already linked to a student.");
        }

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
        if (from != LeadStage.WON) {
            recordEvent(lead, from, LeadStage.WON, ctx.staffId());
        }
        return toResponse(lead);
    }

    private Integer createStudentFromLead(CallerContext ctx, Lead lead, ConvertRequest request) {
        String studentName = request.studentFullName() != null && !request.studentFullName().isBlank()
                ? request.studentFullName()
                : lead.getChildName();
        if (studentName == null || studentName.isBlank()) {
            throw new BusinessException("Student name is required to convert this lead.");
        }

        // Nhà của học viên = node sở hữu lead. Lead của root → học viên cấp chuỗi (branch null).
        Integer branchId = ctx.rootId().equals(lead.getPartnerId()) ? null : lead.getPartnerId();

        Integer parentId = resolveParentForLead(ctx, lead, request.parentId());

        StudentCreateRequest req = new StudentCreateRequest(
                studentName,
                request.gender(),
                request.dateOfBirth(),
                StudentStatus.CURRENTLY_STUDYING,
                parentId,
                // New-parent mode chỉ dùng khi parentId null (xem resolveParentForLead).
                lead.getParentName(),
                lead.getParentPhone(),
                lead.getParentEmail(),
                null,
                parentId == null ? lead.getParentEmail() : null,
                parentId == null ? DEFAULT_PARENT_PASSWORD : null,
                branchId,
                List.of());

        return studentService.createStudent(req, ctx.partnerId());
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
        if (email == null || email.isBlank()) {
            throw new BusinessException(
                    "Parent email is required to create a student from this lead.");
        }
        // Phụ huynh neo ở root; chấp nhận cả legacy neo ở chi nhánh con.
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
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found with slug " + slug));

        Integer ownerPartnerId = partner.getId();
        if (request.branchId() != null && !request.branchId().equals(partner.getId())) {
            Partner branch = partnerRepository.findById(request.branchId())
                    .orElseThrow(() -> new ResourceNotFoundException("Branch not found"));
            if (!partner.getId().equals(branch.getParentId())) {
                throw new BusinessException("Branch does not belong to this school.");
            }
            ownerPartnerId = branch.getId();
        }

        Lead lead = Lead.builder()
                .partnerId(ownerPartnerId)
                .parentName(request.parentName())
                .parentPhone(request.parentPhone())
                .parentEmail(request.parentEmail())
                .childName(request.childName())
                .source(parseSource(request.source(), LeadSource.WEB_FORM))
                .stage(LeadStage.NEW)
                .note(request.note())
                .build();
        leadRepository.save(lead);
        recordEvent(lead, null, LeadStage.NEW, null);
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

    /** Lead thuộc node của caller, hoặc một chi nhánh con của node đó. */
    private boolean inScope(CallerContext ctx, Lead lead) {
        if (ctx.partnerId().equals(lead.getPartnerId())) return true;
        return partnerRepository.findById(lead.getPartnerId())
                .map(Partner::getParentId)
                .map(ctx.partnerId()::equals)
                .orElse(false);
    }

    private void recordEvent(Lead lead, LeadStage from, LeadStage to, Integer actorStaffId) {
        stageEventRepository.save(LeadStageEvent.builder()
                .leadId(lead.getId())
                .fromStage(from)
                .toStage(to)
                .actorStaffId(actorStaffId)
                .build());
    }

    private LeadResponse toResponse(Lead l) {
        String staffName = null;
        if (l.getAssignedStaffId() != null) {
            staffName = staffRepository.findById(l.getAssignedStaffId())
                    .map(s -> s.getUser() != null ? s.getUser().getFullName() : null)
                    .orElse(null);
        }
        String partnerName = partnerRepository.findById(l.getPartnerId())
                .map(Partner::getName)
                .orElse(null);

        return LeadResponse.builder()
                .id(l.getId())
                .partnerId(l.getPartnerId())
                .partnerName(partnerName)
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
                .convertedStudentId(l.getConvertedStudentId())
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
}
