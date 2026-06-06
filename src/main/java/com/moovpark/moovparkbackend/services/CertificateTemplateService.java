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

    /**
     * status null/blank → tất cả (admin); "PUBLISHED" → chỉ mẫu đã phát hành.
     * branchId: null = root caller (mẫu trung tâm); zoneId = zone caller (mẫu zone + fallback root).
     */
    List<CertificateTemplateResponse> getTemplates(Integer rootTenantId, Integer branchId, String status);

    /** READ theo rootTenantId — thấy cả mẫu branch lẫn root (dùng cho issuance/preview). */
    CertificateTemplateDetail getTemplateDetail(Integer id, Integer rootTenantId);

    CertificateTemplateDetail createTemplate(SaveCertificateTemplateRequest request, Integer rootTenantId, Integer branchId);

    CertificateTemplateDetail updateTemplate(Integer id, SaveCertificateTemplateRequest request, Integer rootTenantId, Integer branchId);

    void deleteTemplate(Integer id, Integer rootTenantId, Integer branchId);
}
