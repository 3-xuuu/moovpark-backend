package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.SaveCertificateTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CertificateTemplate;
import com.moovpark.moovparkbackend.repositories.CertificateTemplateRepository;
import com.moovpark.moovparkbackend.services.CertificateTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CertificateTemplateServiceImpl implements CertificateTemplateService {

    private final CertificateTemplateRepository templateRepository;

    private static final Set<String> ORIENTATIONS = Set.of("PORTRAIT", "LANDSCAPE");
    private static final Set<String> PAGE_SIZES    = Set.of("A4", "LETTER");
    private static final Set<String> STATUSES      = Set.of("DRAFT", "PUBLISHED");
    private static final Set<String> BORDER_STYLES = Set.of("CLASSIC", "MODERN", "PLAIN");

    @Override
    @Transactional(readOnly = true)
    public List<CertificateTemplateResponse> getTemplates(Integer rootTenantId, String status) {
        List<CertificateTemplate> templates = (status == null || status.isBlank())
                ? templateRepository.findByRootTenantIdOrderByCreatedAtDesc(rootTenantId)
                : templateRepository.findByRootTenantIdAndStatusOrderByCreatedAtDesc(
                        rootTenantId, status.trim().toUpperCase());
        return templates.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CertificateTemplateDetail getTemplateDetail(Integer id, Integer rootTenantId) {
        return toDetail(findOrThrow(id, rootTenantId));
    }

    @Override
    @Transactional
    public CertificateTemplateDetail createTemplate(SaveCertificateTemplateRequest request, Integer rootTenantId) {
        CertificateTemplate template = CertificateTemplate.builder()
                .rootTenantId(rootTenantId)
                .name(request.name())
                .build();
        applyRequest(template, request);
        return toDetail(templateRepository.save(template));
    }

    @Override
    @Transactional
    public CertificateTemplateDetail updateTemplate(Integer id, SaveCertificateTemplateRequest request, Integer rootTenantId) {
        CertificateTemplate template = findOrThrow(id, rootTenantId);
        applyRequest(template, request);
        return toDetail(templateRepository.save(template));
    }

    @Override
    @Transactional
    public void deleteTemplate(Integer id, Integer rootTenantId) {
        templateRepository.delete(findOrThrow(id, rootTenantId));
    }

    // ──────────────────────── mapping ────────────────────────

    /**
     * Map request → entity. Field rỗng → giữ default của entity (không ghi đè
     * bằng null cho các field có @Builder.Default) để mẫu luôn có nội dung mẫu.
     */
    private void applyRequest(CertificateTemplate t, SaveCertificateTemplateRequest r) {
        t.setName(r.name());
        t.setStatus(normalize(r.status(), STATUSES, "DRAFT"));
        t.setOrientation(normalize(r.orientation(), ORIENTATIONS, "LANDSCAPE"));
        t.setPageSize(normalize(r.pageSize(), PAGE_SIZES, "A4"));
        t.setBorderStyle(normalize(r.borderStyle(), BORDER_STYLES, "CLASSIC"));
        if (notBlank(r.primaryColor())) t.setPrimaryColor(r.primaryColor());
        if (notBlank(r.accentColor()))  t.setAccentColor(r.accentColor());
        t.setBackgroundImageUrl(r.backgroundImageUrl());
        t.setLogoUrl(r.logoUrl());
        t.setSealImageUrl(r.sealImageUrl());
        if (notBlank(r.headingText()))    t.setHeadingText(r.headingText());
        if (notBlank(r.subheadingText())) t.setSubheadingText(r.subheadingText());
        t.setBodyText(r.bodyText());
        t.setFooterText(r.footerText());
        t.setSignature1Name(r.signature1Name());
        t.setSignature1Title(r.signature1Title());
        t.setSignature1ImageUrl(r.signature1ImageUrl());
        t.setSignature2Name(r.signature2Name());
        t.setSignature2Title(r.signature2Title());
        t.setSignature2ImageUrl(r.signature2ImageUrl());
    }

    /** Uppercase + whitelist; rơi về default nếu null/không hợp lệ (fail-safe). */
    private String normalize(String value, Set<String> allowed, String fallback) {
        if (value == null) return fallback;
        String up = value.trim().toUpperCase();
        return allowed.contains(up) ? up : fallback;
    }

    private CertificateTemplate findOrThrow(Integer id, Integer rootTenantId) {
        return templateRepository.findByIdAndRootTenantId(id, rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Certificate template not found for ID: " + id));
    }

    private CertificateTemplateResponse toResponse(CertificateTemplate t) {
        return new CertificateTemplateResponse(
                t.getId(), t.getName(), t.getStatus(), t.getOrientation(),
                t.getHeadingText(), t.getCreatedAt());
    }

    private CertificateTemplateDetail toDetail(CertificateTemplate t) {
        return new CertificateTemplateDetail(
                t.getId(), t.getName(), t.getStatus(),
                t.getOrientation(), t.getPageSize(),
                t.getPrimaryColor(), t.getAccentColor(), t.getBorderStyle(),
                t.getBackgroundImageUrl(), t.getLogoUrl(), t.getSealImageUrl(),
                t.getHeadingText(), t.getSubheadingText(), t.getBodyText(), t.getFooterText(),
                t.getSignature1Name(), t.getSignature1Title(), t.getSignature1ImageUrl(),
                t.getSignature2Name(), t.getSignature2Title(), t.getSignature2ImageUrl(),
                t.getCreatedAt(), t.getUpdatedAt());
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
