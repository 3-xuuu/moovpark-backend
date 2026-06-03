package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SaveReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateResponse;

import java.util.List;

public interface ReportTemplateService {

    /**
     * @param status nếu non-blank → chỉ trả template đúng trạng thái
     *               (vd "PUBLISHED" cho teacher app); null/blank → trả tất cả
     *               (admin web thấy cả DRAFT).
     */
    List<ReportTemplateResponse> getTemplates(Integer partnerId, String status);

    List<ReportTemplateResponse> getTemplatesByCourse(Integer partnerId, Integer courseId);

    ReportTemplateResponse createTemplate(CreateReportTemplateRequest request, Integer partnerId);

    ReportTemplateResponse updateTemplate(Integer id, UpdateReportTemplateRequest request, Integer partnerId);

    void deleteTemplate(Integer id, Integer partnerId);

    // ===== Structured template (V20260602) =====

    /** Full detail (sections + criteria + branding) cho builder/PDF. */
    ReportTemplateDetail getTemplateDetail(Integer id, Integer partnerId);

    /** Tạo template có cấu trúc + branding. */
    ReportTemplateDetail createStructured(SaveReportTemplateRequest request, Integer partnerId);

    /** Cập nhật full snapshot (replace toàn bộ sections/criteria). */
    ReportTemplateDetail updateStructured(Integer id, SaveReportTemplateRequest request, Integer partnerId);
}
