package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.SaveCertificateTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateResponse;

import java.util.List;

/**
 * CertificateTemplateService — CRUD mẫu chứng chỉ (root tenant scoped).
 *
 * <p>WHY giữ tham số tên {@code rootTenantId}: controller resolve từ JWT
 * (server-authoritative), không trust query param — giống ReportTemplate.</p>
 */
public interface CertificateTemplateService {

    /** status null/blank → tất cả (admin); "PUBLISHED" → chỉ mẫu đã phát hành. */
    List<CertificateTemplateResponse> getTemplates(Integer rootTenantId, String status);

    CertificateTemplateDetail getTemplateDetail(Integer id, Integer rootTenantId);

    CertificateTemplateDetail createTemplate(SaveCertificateTemplateRequest request, Integer rootTenantId);

    CertificateTemplateDetail updateTemplate(Integer id, SaveCertificateTemplateRequest request, Integer rootTenantId);

    void deleteTemplate(Integer id, Integer rootTenantId);
}
