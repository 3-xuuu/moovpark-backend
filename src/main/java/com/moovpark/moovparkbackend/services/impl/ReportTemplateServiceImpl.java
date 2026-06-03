package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.CriterionInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SaveReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.CriterionResponse;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateResponse;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.SectionResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ReportTemplateServiceImpl implements ReportTemplateService {

    private final ReportTemplateRepository templateRepository;

    // WHY giu ten `partnerId` trong signature: wire-compat caller controller.
    //   Value = rootTenantId sau V20260516. Doi ten service interface =
    //   breaking change cho moi caller (web + mobile).

    @Override
    @Transactional(readOnly = true)
    public List<ReportTemplateResponse> getTemplates(Integer partnerId, String status) {
        // status non-blank → lọc DB (teacher chỉ thấy PUBLISHED). Blank → tất cả
        // (admin). Uppercase để khớp giá trị chuẩn hoá lúc lưu (normalize()).
        List<ReportTemplate> templates = (status == null || status.isBlank())
                ? templateRepository.findByRootTenantId(partnerId)
                : templateRepository.findByRootTenantIdAndStatus(partnerId, status.trim().toUpperCase());
        return templates.stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportTemplateResponse> getTemplatesByCourse(Integer partnerId, Integer courseId) {
        return templateRepository.findByRootTenantIdAndCourseId(partnerId, courseId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ReportTemplateResponse createTemplate(CreateReportTemplateRequest request, Integer partnerId) {
        ReportTemplate template = ReportTemplate.builder()
                .rootTenantId(partnerId)
                .courseId(request.courseId())
                .title(request.title())
                .description(request.description())
                .build();
        return toResponse(templateRepository.save(template));
    }

    @Override
    @Transactional
    public ReportTemplateResponse updateTemplate(Integer id, UpdateReportTemplateRequest request, Integer partnerId) {
        ReportTemplate template = findOrThrow(id, partnerId);
        template.setTitle(request.title());
        template.setDescription(request.description());
        return toResponse(templateRepository.save(template));
    }

    @Override
    @Transactional
    public void deleteTemplate(Integer id, Integer partnerId) {
        ReportTemplate template = findOrThrow(id, partnerId);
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
    public ReportTemplateDetail createStructured(SaveReportTemplateRequest request, Integer partnerId) {
        ReportTemplate template = ReportTemplate.builder()
                .rootTenantId(partnerId)
                .build();
        applyRequest(template, request);
        return toDetail(templateRepository.save(template));
    }

    @Override
    @Transactional
    public ReportTemplateDetail updateStructured(Integer id, SaveReportTemplateRequest request, Integer partnerId) {
        ReportTemplate template = templateRepository.findWithSectionsByIdAndRootTenantId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Report template not found for ID: " + id));
        // WHY clear() rồi rebuild: builder gửi full snapshot. orphanRemoval=true
        // sẽ DELETE section/criteria cũ không còn trong list mới → tránh rác.
        template.getSections().clear();
        applyRequest(template, request);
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
                        s.getId(), s.getHeading(), s.getSortOrder(),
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

    private ReportTemplate findOrThrow(Integer id, Integer partnerId) {
        return templateRepository.findByIdAndRootTenantId(id, partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Report template not found for ID: " + id));
    }

    private ReportTemplateResponse toResponse(ReportTemplate t) {
        String courseName = t.getCourse() != null ? t.getCourse().getTitle() : null;
        return new ReportTemplateResponse(
                t.getId(), t.getTitle(), t.getDescription(),
                t.getCourseId(), courseName, t.getCreatedAt()
        );
    }
}
