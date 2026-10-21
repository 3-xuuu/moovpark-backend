package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.ReportApprovalRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ReportService {

    /**
     * @param rootTenantId pool gốc (Complex/Center).
     * @param branchId data isolation: null = root xem toàn pool; non-null (zone) =
     *                 chỉ report của lớp THUỘC zone đó (class.partnerId = branchId).
     * @deprecated Use {@link #pageReports}.
     */
    @Deprecated
    List<ReportSummary> getReports(Integer rootTenantId, Integer branchId);

    /**
     * Paginated reports. branchId null = root scope (toàn pool); non-null = zone
     * scope (report của lớp thuộc zone) → partner KHÔNG thấy report partner khác.
     */
    Page<ReportSummary> pageReports(Integer rootTenantId, Integer branchId, String search, Pageable pageable);

    /**
     * [APP] Lấy report của nhiều student — dùng cho Parent xem report các con mình.
     */
    List<ReportSummary> getReportsByStudents(List<Integer> studentIds, Integer partnerId);

    /**
     * [APP - Teacher] Lấy report do 1 teacher tạo trong 1 partner.
     * <p>WHY lọc theo partnerId: multi-tenant safety — teacher có thể được gán
     * vào nhiều partner trong tương lai; cần scope rõ ràng.</p>
     */
    List<ReportSummary> getReportsByTeacher(Integer teacherId, Integer partnerId);

    ReportDetail getReport(Integer id);

    // branchId: zone id nếu caller là chi nhánh (guard IDOR studentId), null nếu root/teacher.
    ReportDetail createReport(CreateReportRequest request, MultipartFile file, Integer partnerId, Integer branchId);

    ReportDetail updateReport(Integer id, UpdateReportRequest request, MultipartFile file, Integer partnerId);

    ReportDetail updateApprovalStatus(Integer id, ReportApprovalRequest request, Integer approvedByUserId);

    void deleteReport(Integer id);

    /** Nháp nhận xét AI (plan AI_SERVICE §7.2) — không lưu gì, GV sửa rồi lưu qua create/update. */
    com.moovpark.moovparkbackend.dto.request.ReportRequests.AiDraftResponse generateAiDraft(
            com.moovpark.moovparkbackend.dto.request.ReportRequests.AiDraftRequest request,
            Integer rootTenantId, Integer branchId);

    /**
     * Điểm section của report gần nhất của HS này (Mục 1 — overlay radar "kỳ trước") — thuần
     * đọc DB, KHÔNG gọi AI nên KHÔNG tốn credit. Dùng lúc GV đang chấm report mới, trước khi
     * bấm "AI gợi ý", để radar preview đã có sẵn đường "kỳ trước" ngay khi chọn HS.
     */
    List<com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore> previousSectionScores(
            Integer studentId, Integer classId, Integer periodId, Integer rootTenantId, Integer branchId);
}
