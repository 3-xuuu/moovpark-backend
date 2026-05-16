package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportTemplateServiceImpl implements ReportTemplateService {

    private final ReportTemplateRepository templateRepository;

    // WHY giu ten `partnerId` trong signature: wire-compat caller controller.
    //   Value = rootTenantId sau V20260516. Doi ten service interface =
    //   breaking change cho moi caller (web + mobile).

    @Override
    @Transactional(readOnly = true)
    public List<ReportTemplateResponse> getTemplates(Integer partnerId) {
        return templateRepository.findByRootTenantId(partnerId).stream()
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
