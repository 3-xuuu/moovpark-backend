package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateResponse;

import java.util.List;

public interface ReportTemplateService {

    List<ReportTemplateResponse> getTemplates(Integer partnerId);

    List<ReportTemplateResponse> getTemplatesByCourse(Integer partnerId, Integer courseId);

    ReportTemplateResponse createTemplate(CreateReportTemplateRequest request, Integer partnerId);

    ReportTemplateResponse updateTemplate(Integer id, UpdateReportTemplateRequest request, Integer partnerId);

    void deleteTemplate(Integer id, Integer partnerId);
}
