package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.CriterionInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SaveReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionSkillMappingInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateSectionSkillMappingsRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.CriterionResponse;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateResponse;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.SectionResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ReportTemplateServiceImpl implements ReportTemplateService {

    private final ReportTemplateRepository templateRepository;
    private final DelegationGuard delegationGuard;
    private final PlanQuotaValidator quotaValidator;
    private final SkillDimensionService skillDimensionService;
    private final ReportTemplateUsageChecker usageChecker;

    // WHY giu ten `partnerId` trong signature: wire-compat caller controller.
    //   Value = rootTenantId sau V20260516. Doi ten service interface =
    //   breaking change cho moi caller (web + mobile).

    @Override
    @Transactional(readOnly = true)
    public List<ReportTemplateResponse> getTemplates(Integer rootTenantId, Integer branchId, boolean allBranches,
                                                     List<Integer> branchIds, String status) {
        // 3 chế độ scope (xem TemplateScopeResolver.Scope):
        //   branchIds != null (teacher) → mẫu trung tâm + mẫu các zone được phân công.
        //   allBranches (staff root)    → mọi mẫu trong pool.
        //   else (root/zone partner)    → scope branch đơn (zone: zone+root; root: trung tâm).
        String normStatus = (status == null || status.isBlank()) ? null : status.trim().toUpperCase();
        List<ReportTemplate> templates;
        if (branchIds != null) {
            // branchIds rỗng (teacher chưa gán zone) → tránh `IN ()`: tái dùng
            // findInScope(branchId=null) = chỉ mẫu trung tâm (branch_id IS NULL).
            if (branchIds.isEmpty()) {
                templates = normStatus == null
                        ? templateRepository.findInScope(rootTenantId, null)
                        : templateRepository.findInScopeByStatus(rootTenantId, null, normStatus);
            } else {
                templates = normStatus == null
                        ? templateRepository.findInBranches(rootTenantId, branchIds)
                        : templateRepository.findInBranchesByStatus(rootTenantId, branchIds, normStatus);
            }
        } else if (allBranches) {
            templates = normStatus == null
                    ? templateRepository.findByRootTenantId(rootTenantId)
                    : templateRepository.findByRootTenantIdAndStatus(rootTenantId, normStatus);
        } else {
            templates = normStatus == null
                    ? templateRepository.findInScope(rootTenantId, branchId)
                    : templateRepository.findInScopeByStatus(rootTenantId, branchId, normStatus);
        }
        return templates.stream()
                .map(t -> toResponse(t, branchId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportTemplateResponse> getTemplatesByCourse(Integer rootTenantId, Integer branchId, boolean allBranches,
                                                             List<Integer> branchIds, Integer courseId) {
        List<ReportTemplate> templates;
        if (branchIds != null) {
            templates = branchIds.isEmpty()
                    ? templateRepository.findInScopeByCourse(rootTenantId, null, courseId)
                    : templateRepository.findInBranchesByCourse(rootTenantId, branchIds, courseId);
        } else if (allBranches) {
            templates = templateRepository.findByRootTenantIdAndCourseId(rootTenantId, courseId);
        } else {
            templates = templateRepository.findInScopeByCourse(rootTenantId, branchId, courseId);
        }
        return templates.stream()
                .map(t -> toResponse(t, branchId))
                .toList();
    }

    @Override
    @Transactional
    public ReportTemplateResponse createTemplate(CreateReportTemplateRequest request, Integer rootTenantId, Integer branchId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.ADVANCED_REPORTS, rootTenantId);
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_REPORTS);
        ReportTemplate template = ReportTemplate.builder()
                .rootTenantId(rootTenantId)
                .branchId(branchId)
                .courseId(request.courseId())
                .title(request.title())
                .description(request.description())
                .build();
        return toResponse(templateRepository.save(template), branchId);
    }

    @Override
    @Transactional
    public ReportTemplateResponse updateTemplate(Integer id, UpdateReportTemplateRequest request, Integer rootTenantId, Integer branchId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.ADVANCED_REPORTS, rootTenantId);
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_REPORTS);
        ReportTemplate template = findOwnedOrThrow(id, rootTenantId, branchId);
        template.setTitle(request.title());
        template.setDescription(request.description());
        return toResponse(templateRepository.save(template), branchId);
    }

    @Override
    @Transactional
    public void deleteTemplate(Integer id, Integer rootTenantId, Integer branchId) {
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_REPORTS);
        ReportTemplate template = findOwnedOrThrow(id, rootTenantId, branchId);
        templateRepository.delete(template);
    }

    // ════════════════════════════════════════════════════════════════
    //                  Structured template (V20260602)
    // ════════════════════════════════════════════════════════════════

    private static final Set<String> ORIENTATIONS = Set.of("PORTRAIT", "LANDSCAPE");
    private static final Set<String> PAGE_SIZES    = Set.of("A4", "LETTER");
    private static final Set<String> STATUSES      = Set.of("DRAFT", "PUBLISHED");
    private static final Set<String> RATING_TYPES  = Set.of("CHECK", "STARS", "SCALE_1_5", "TEXT");

    @Override
    @Transactional(readOnly = true)
    public ReportTemplateDetail getTemplateDetail(Integer id, Integer partnerId) {
        ReportTemplate t = templateRepository.findWithSectionsByIdAndRootTenantId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Report template not found for ID: " + id));
        return toDetail(t);
    }

    @Override
    @Transactional
    public ReportTemplateDetail createStructured(SaveReportTemplateRequest request, Integer rootTenantId, Integer branchId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.ADVANCED_REPORTS, rootTenantId);
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_REPORTS);
        ReportTemplate template = ReportTemplate.builder()
                .rootTenantId(rootTenantId)
                .branchId(branchId)
                .build();
        applyRequest(template, request);
        return toDetail(templateRepository.save(template));
    }

    @Override
    @Transactional
    public ReportTemplateDetail updateStructured(Integer id, SaveReportTemplateRequest request, Integer rootTenantId, Integer branchId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.ADVANCED_REPORTS, rootTenantId);
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_REPORTS);
        // OWN scope: chặn zone sửa mẫu trung tâm (inherited) / mẫu zone anh em.
        ReportTemplate template = templateRepository.findWithSectionsByIdAndOwnScope(id, rootTenantId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Report template not found or not editable: " + id));
        // L1: mẫu đã có phiếu dùng thì không đổi cấu trúc (id mục sẽ đổi → phiếu cũ mất kết quả).
        if (usageChecker.isUsed(id)) {
            throw new IllegalStateException(
                    "This template is already used by report cards and can no longer be edited. Duplicate it and edit the copy.");
        }
        // WHY clear() rồi rebuild: builder gửi full snapshot. orphanRemoval=true
        // sẽ DELETE section/criteria cũ không còn trong list mới → tránh rác.
        template.getSections().clear();
        applyRequest(template, request);
        return toDetail(templateRepository.save(template));
    }

    @Override
    @Transactional
    public ReportTemplateDetail updateSkillMappings(Integer id, UpdateSectionSkillMappingsRequest request,
                                                    Integer rootTenantId, Integer branchId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.ADVANCED_REPORTS, rootTenantId);
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_REPORTS);
        ReportTemplate template = templateRepository.findWithSectionsByIdAndOwnScope(id, rootTenantId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Report template not found or not editable: " + id));

        Map<Integer, ReportTemplateSection> sectionsById = new HashMap<>();
        template.getSections().forEach(section -> sectionsById.put(section.getId(), section));
        Set<Integer> seen = new HashSet<>();
        Map<Integer, String> validated = new HashMap<>();
        for (SectionSkillMappingInput mapping : request.mappings()) {
            if (!seen.add(mapping.sectionId())) {
                throw new BusinessException("Duplicate section mapping: " + mapping.sectionId());
            }
            if (!sectionsById.containsKey(mapping.sectionId())) {
                throw new BusinessException("Section does not belong to report template: " + mapping.sectionId());
            }
            validated.put(mapping.sectionId(),
                    skillDimensionService.validateOptionalCanonicalKey(mapping.skillKey()));
        }
        // Chỉ mutate sau khi toàn bộ batch hợp lệ để request lỗi không để aggregate nửa vời.
        validated.forEach((sectionId, skillKey) -> sectionsById.get(sectionId).setSkillKey(skillKey));
        return toDetail(templateRepository.save(template));
    }

    /** Map request → entity (dùng chung create/update). Validate enum-like fields. */
    private void applyRequest(ReportTemplate t, SaveReportTemplateRequest r) {
        t.setTitle(r.title());
        t.setDescription(r.description());
        t.setCourseId(r.courseId());
        t.setProgramId(r.programId());
        t.setLevel(r.level());
        t.setTerm(r.term());
        t.setIntroText(r.introText());
        t.setLevelIntroText(r.levelIntroText());
        if (r.trainerNotesLabel() != null && !r.trainerNotesLabel().isBlank()) {
            t.setTrainerNotesLabel(r.trainerNotesLabel());
        }
        t.setStatus(normalize(r.status(), STATUSES, "DRAFT"));
        // branding
        t.setLogoUrl(r.logoUrl());
        t.setOrientation(normalize(r.orientation(), ORIENTATIONS, "PORTRAIT"));
        t.setPageSize(normalize(r.pageSize(), PAGE_SIZES, "A4"));
        if (r.primaryColor() != null && !r.primaryColor().isBlank()) {
            t.setPrimaryColor(r.primaryColor());
        }
        t.setHeaderText(r.headerText());
        t.setFooterText(r.footerText());
        // branding extras (V20260603)
        t.setFooterLogoUrl(r.footerLogoUrl());
        t.setWebsiteUrl(r.websiteUrl());
        t.setFacebookUrl(r.facebookUrl());
        t.setInstagramUrl(r.instagramUrl());
        t.setIllustration1Url(r.illustration1Url());
        t.setIllustration2Url(r.illustration2Url());

        // rebuild sections/criteria, sort_order theo thứ tự gửi lên nếu thiếu.
        List<SectionInput> sections = Optional.ofNullable(r.sections()).orElseGet(List::of);
        for (int si = 0; si < sections.size(); si++) {
            SectionInput sIn = sections.get(si);
            ReportTemplateSection section = ReportTemplateSection.builder()
                    .heading(sIn.heading())
                    .skillKey(skillDimensionService.validateOptionalCanonicalKey(sIn.skillKey()))
                    .sortOrder(sIn.sortOrder() != null ? sIn.sortOrder() : si)
                    .criteria(new ArrayList<>())
                    .build();

            List<CriterionInput> criteria = Optional.ofNullable(sIn.criteria()).orElseGet(List::of);
            for (int ci = 0; ci < criteria.size(); ci++) {
                CriterionInput cIn = criteria.get(ci);
                section.getCriteria().add(ReportTemplateCriterion.builder()
                        .label(cIn.label())
                        .ratingType(normalize(cIn.ratingType(), RATING_TYPES, "CHECK"))
                        .sortOrder(cIn.sortOrder() != null ? cIn.sortOrder() : ci)
                        .build());
            }
            t.getSections().add(section);
        }
    }

    /** Uppercase + whitelist; rơi về default nếu null/không hợp lệ (fail-safe). */
    private String normalize(String value, Set<String> allowed, String fallback) {
        if (value == null) return fallback;
        String up = value.trim().toUpperCase();
        return allowed.contains(up) ? up : fallback;
    }

    private ReportTemplateDetail toDetail(ReportTemplate t) {
        List<SectionResponse> sections = t.getSections().stream()
                .map(s -> new SectionResponse(
                        s.getId(), s.getHeading(), s.getSkillKey(), s.getSortOrder(),
                        s.getCriteria().stream()
                                .map(c -> new CriterionResponse(
                                        c.getId(), c.getLabel(), c.getRatingType(), c.getSortOrder()))
                                .toList()))
                .toList();
        String courseName = t.getCourse() != null ? t.getCourse().getTitle() : null;
        return new ReportTemplateDetail(
                t.getId(), t.getTitle(), t.getDescription(),
                t.getCourseId(), courseName,
                t.getProgramId(), t.getLevel(), t.getTerm(),
                t.getIntroText(), t.getLevelIntroText(), t.getTrainerNotesLabel(),
                t.getStatus(),
                t.getLogoUrl(), t.getOrientation(), t.getPageSize(),
                t.getPrimaryColor(), t.getHeaderText(), t.getFooterText(),
                t.getFooterLogoUrl(), t.getWebsiteUrl(), t.getFacebookUrl(), t.getInstagramUrl(),
                t.getIllustration1Url(), t.getIllustration2Url(),
                sections,
                t.getCreatedAt(), t.getUpdatedAt()
        );
    }

    /** OWN scope (update/delete): chặn zone sửa mẫu trung tâm / mẫu zone anh em. */
    private ReportTemplate findOwnedOrThrow(Integer id, Integer rootTenantId, Integer branchId) {
        return templateRepository.findByIdAndOwnScope(id, rootTenantId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Report template not found or not editable: " + id));
    }

    private ReportTemplateResponse toResponse(ReportTemplate t, Integer callerBranchId) {
        String courseName = t.getCourse() != null ? t.getCourse().getTitle() : null;
        // editable: caller sở hữu mẫu (cùng branchId). Mẫu trung tâm với zone -> inherited.
        boolean editable = Objects.equals(callerBranchId, t.getBranchId());
        return new ReportTemplateResponse(
                t.getId(), t.getTitle(), t.getDescription(),
                t.getCourseId(), courseName, editable, t.getCreatedAt()
        );
    }
}
