package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.StageEventResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.LeadStageEvent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadSource;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.PartnerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeadServiceImpl implements LeadService {

    private final LeadRepository leadRepository;
    private final LeadStageEventRepository stageEventRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final PartnerService partnerService;

    /**
     * Caller context. Owner (Partner owner) sees the whole tenant; a staff
     * member (resolved via the Staff row) sees only leads assigned to them.
     */
    private record CallerCtx(Integer partnerId, Integer staffId, StaffRole role, boolean isOwner) {}

    private CallerCtx resolveCaller(User user) {
        Staff staff = staffRepository.findByUserId(user.getId()).orElse(null);
        if (staff != null) {
            return new CallerCtx(staff.getPartnerId(), staff.getId(), staff.getRole(), false);
        }
        // Not a staff row → treat as Partner owner.
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return new CallerCtx(partnerId, null, null, true);
    }

    // ─────────────────────────── Queries ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<LeadResponse> listLeads(User user) {
        CallerCtx ctx = resolveCaller(user);
        List<Lead> leads = ctx.isOwner()
                ? leadRepository.findAllByRootScope(ctx.partnerId())
                : leadRepository.findAllByRootScopeAndStaff(ctx.partnerId(), ctx.staffId());
        return leads.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public LeadDetailResponse getLead(User user, Integer id) {
        CallerCtx ctx = resolveCaller(user);
        Lead lead = loadAccessible(ctx, id);
        List<StageEventResponse> timeline = stageEventRepository
                .findByLeadIdOrderByCreatedAtAsc(lead.getId())
                .stream()
                .map(e -> StageEventResponse.builder()
                        .id(e.getId())
                        .fromStage(e.getFromStage() != null ? e.getFromStage().name() : null)
                        .toStage(e.getToStage().name())
                        .actorStaffId(e.getActorStaffId())
                        .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                        .build())
                .toList();
        return LeadDetailResponse.builder().lead(toResponse(lead)).timeline(timeline).build();
    }

    // ─────────────────────────── Mutations ───────────────────────────

    @Override
    @Transactional
    public LeadResponse create(User user, CreateLeadRequest request) {
        CallerCtx ctx = resolveCaller(user);

        // SALES tạo lead không gán → tự gán mình; các role khác để trống chờ chủ trường gán.
        Integer assignee = request.assignedStaffId();
        if (assignee == null && ctx.role() == StaffRole.SALES) {
            assignee = ctx.staffId();
        }

        Lead lead = Lead.builder()
                .partnerId(ctx.partnerId())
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
        CallerCtx ctx = resolveCaller(user);
        Lead lead = loadAccessible(ctx, id);
        LeadStage target = parseStage(request.stage());
        LeadStage from = lead.getStage();
        if (target == from) return toResponse(lead);

        lead.setStage(target);
        leadRepository.save(lead);
        recordEvent(lead, from, target, ctx.staffId());
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse assign(User user, Integer id, AssignRequest request) {
        CallerCtx ctx = resolveCaller(user);
        if (!ctx.isOwner()) {
            throw new BusinessException("Only the school owner can reassign leads.");
        }
        Lead lead = loadAccessible(ctx, id);
        lead.setAssignedStaffId(request.staffId());
        leadRepository.save(lead);
        return toResponse(lead);
    }

    @Override
    @Transactional
    public LeadResponse convert(User user, Integer id, ConvertRequest request) {
        CallerCtx ctx = resolveCaller(user);
        Lead lead = loadAccessible(ctx, id);
        LeadStage from = lead.getStage();

        if (request.expectedValue() != null) {
            lead.setExpectedValue(request.expectedValue());
        }
        if (request.studentId() != null) {
            lead.setConvertedStudentId(request.studentId());
        }
        lead.setStage(LeadStage.WON);
        leadRepository.save(lead);
        if (from != LeadStage.WON) {
            recordEvent(lead, from, LeadStage.WON, ctx.staffId());
        }
        return toResponse(lead);
    }

    @Override
    @Transactional
    public void submitPublic(String slug, PublicLeadRequest request) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found with slug " + slug));

        Lead lead = Lead.builder()
                .partnerId(partner.getId())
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

    /** Load a lead and enforce caller scope (tenant + SALES assignment). */
    private Lead loadAccessible(CallerCtx ctx, Integer id) {
        Lead lead = leadRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + id));
        if (!inRootScope(ctx.partnerId(), lead.getPartnerId())) {
            throw new BusinessException("Lead does not belong to your school.");
        }
        if (!ctx.isOwner() && (lead.getAssignedStaffId() == null
                || !lead.getAssignedStaffId().equals(ctx.staffId()))) {
            throw new BusinessException("This lead is not assigned to you.");
        }
        return lead;
    }

    /** leadPartnerId is the tenant root itself or one of its zones. */
    private boolean inRootScope(Integer rootPartnerId, Integer leadPartnerId) {
        if (rootPartnerId.equals(leadPartnerId)) return true;
        return partnerRepository.findById(leadPartnerId)
                .map(Partner::getParentId)
                .map(rootPartnerId::equals)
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
        return LeadResponse.builder()
                .id(l.getId())
                .partnerId(l.getPartnerId())
                .branchId(l.getBranchId())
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
