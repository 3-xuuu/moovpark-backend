package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SaveReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateSectionSkillMappingsRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateResponse;

import java.util.List;

public interface ReportTemplateService {

    /**
     * @param status nếu non-blank → chỉ trả template đúng trạng thái
     *               (vd "PUBLISHED" cho teacher app); null/blank → trả tất cả
     *               (admin web thấy cả DRAFT).
     */
    // Branch delegation (P4): branchId = null (root caller) | zoneId (zone caller).
    //   rootTenantId = nhóm mẫu (root). Zone thấy mẫu zone + fallback mẫu trung tâm.
    // allBranches=true (staff root / unknown) → mọi mẫu trong pool.
    // branchIds != null (teacher) → mẫu trung tâm + mẫu các zone teacher được phân công.
    List<ReportTemplateResponse> getTemplates(Integer rootTenantId, Integer branchId, boolean allBranches,
                                              List<Integer> branchIds, String status);

    List<ReportTemplateResponse> getTemplatesByCourse(Integer rootTenantId, Integer branchId, boolean allBranches,
                                                      List<Integer> branchIds, Integer courseId);

    ReportTemplateResponse createTemplate(CreateReportTemplateRequest request, Integer rootTenantId, Integer branchId);

    ReportTemplateResponse updateTemplate(Integer id, UpdateReportTemplateRequest request, Integer rootTenantId, Integer branchId);

    void deleteTemplate(Integer id, Integer rootTenantId, Integer branchId);

    // ===== Structured template (V20260602) =====

    /** Full detail (sections + criteria + branding) — READ theo rootTenantId (branch + root). */
    ReportTemplateDetail getTemplateDetail(Integer id, Integer rootTenantId);

    /** Tạo template có cấu trúc + branding. */
    ReportTemplateDetail createStructured(SaveReportTemplateRequest request, Integer rootTenantId, Integer branchId);

    /** Cập nhật full snapshot (replace toàn bộ sections/criteria). */
    ReportTemplateDetail updateStructured(Integer id, SaveReportTemplateRequest request, Integer rootTenantId, Integer branchId);

    /** Gán/xóa skill key theo batch; mọi section phải thuộc đúng template hoặc không ghi gì. */
    ReportTemplateDetail updateSkillMappings(Integer id, UpdateSectionSkillMappingsRequest request,
                                             Integer rootTenantId, Integer branchId);
}
