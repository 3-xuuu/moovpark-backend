package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CreateReportRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateReportRequest;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportSummary;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ReportService {

    List<ReportSummary> getReports(Integer partnerId);

    ReportDetail getReport(Integer id);

    ReportDetail createReport(CreateReportRequest request, MultipartFile file, Integer partnerId);

    ReportDetail updateReport(Integer id, UpdateReportRequest request, MultipartFile file, Integer partnerId);

    void deleteReport(Integer id);
}
