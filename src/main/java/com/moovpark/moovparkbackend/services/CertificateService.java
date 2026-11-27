package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.IssueCertificateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CertificateService {

    // branchId: null = root xem toàn pool; non-null (zone) = chỉ cert của lớp thuộc
    //   zone đó → partner KHÔNG thấy cert của partner khác cùng center (data isolation).

    /** @deprecated Use {@link #pageCertificateStudents}. */
    @Deprecated
    List<CertificateStudentResponse> getCertificateStudents(Integer rootTenantId, Integer branchId);

    /** Paginated + searchable (search ten student hoac certificate title). */
    Page<CertificateStudentResponse> pageCertificateStudents(Integer rootTenantId, Integer branchId, String search, Pageable pageable);

    /** @deprecated Use {@link #pageCertificateStudents} với search param. */
    @Deprecated
    List<CertificateStudentResponse> searchCertificateStudents(Integer rootTenantId, Integer branchId, String keyword);

    /**
     * [APP] Lấy certificates của nhiều student — dùng cho Parent xem certificate các con.
     */
    List<CertificateStudentResponse> getCertificatesByStudentIds(List<Integer> studentIds);

    CertificateStudentDetail getCertificateDetail(Integer id);

    /**
     * WHY: CreateCertificate uploads image (10MB, jpg/png) and
     * automatically updates student status to "Finish" upon certificate creation.
     *
     * @param rootTenantId / branchId: scope caller (staff-aware) để guard IDOR —
     *        chặn cấp cert cho HS ngoài phạm vi qua crafted request.
     */
    CertificateStudentDetail createCertificate(Integer studentId, String title, MultipartFile imageFile,
                                               Integer classId, String overrideReason,
                                               Integer rootTenantId, Integer branchId);

    /**
     * Cấp chứng chỉ GENERATED theo mẫu — lưu snapshot (tên/lớp/khoá/ngày), set
     * student status = FINISH. PDF render về sau từ snapshot + template.
     *
     * @param rootTenantId / branchId: scope caller (staff-aware) để guard IDOR.
     */
    CertificateStudentDetail issueCertificate(IssueCertificateRequest request,
                                              Integer rootTenantId, Integer branchId);

    /**
     * Render PDF chứng chỉ đã cấp. Ném IllegalState nếu là chứng chỉ upload tay
     * (không có template → không thể generate).
     */
    byte[] renderCertificatePdf(Integer id);

    /**
     * Cấp hàng loạt cho học viên đã chốt COMPLETED của lớp (L4): mỗi người một chứng chỉ có mã tra cứu, bỏ qua người đã có
     * chứng chỉ của lớp. Một học viên lỗi không chặn những người còn lại.
     */
    com.moovpark.moovparkbackend.dto.response.CertificateResponses.BulkIssueResult issueForClass(
            Integer classId, com.moovpark.moovparkbackend.dto.request.CertificateRequests.BulkIssueRequest request,
            Integer rootTenantId, Integer branchId);

    /** Tra cứu công khai theo mã; mã sai định dạng hoặc không tồn tại → {@code valid=false}. */
    com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateVerification verify(String code);

    /** studentId đã được cấp chứng chỉ GENERATED trong 1 lớp (để FE lọc dropdown). */
    List<Integer> getCertifiedStudentIdsForClass(Integer classId);

    void deleteCertificate(Integer id, Integer rootTenantId, Integer branchId);
}
