package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.services.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Student Report Management")
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "Get all reports for a partner")
    @GetMapping
    public ResponseEntity<List<ReportSummary>> getReports(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(reportService.getReports(partnerId));
    }

    @Operation(summary = "Get report details with results")
    @GetMapping("/{id}")
    public ResponseEntity<ReportDetail> getReport(@PathVariable Integer id) {
        return ResponseEntity.ok(reportService.getReport(id));
    }

    @Operation(summary = "Create a report with optional file upload")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> createReport(
            @Valid @RequestPart("data") CreateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.createReport(request, file, partnerId));
    }

    @Operation(summary = "Update a report")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> updateReport(
            @PathVariable Integer id,
            @Valid @RequestPart("data") UpdateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(reportService.updateReport(id, request, file, partnerId));
    }

    @Operation(summary = "Delete a report and its file")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReport(@PathVariable Integer id) {
        reportService.deleteReport(id);
    }
}
