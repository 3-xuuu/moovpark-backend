package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportSummary;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ReportService {

    List<ReportSummary> getReports(Integer partnerId);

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

    ReportDetail createReport(CreateReportRequest request, MultipartFile file, Integer partnerId);

    ReportDetail updateReport(Integer id, UpdateReportRequest request, MultipartFile file, Integer partnerId);

    void deleteReport(Integer id);
}
