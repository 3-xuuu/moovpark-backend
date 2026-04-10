package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/report-templates")
@RequiredArgsConstructor
@Tag(name = "Report Templates", description = "Report Template CRUD for Partner/Course")
public class ReportTemplateController {

    private final ReportTemplateService templateService;

    @Operation(summary = "Get all report templates for a partner")
    @GetMapping
    public ResponseEntity<List<ReportTemplateResponse>> getTemplates(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(templateService.getTemplates(partnerId));
    }

    @Operation(summary = "Get report templates for a specific course")
    @GetMapping("/by-course")
    public ResponseEntity<List<ReportTemplateResponse>> getTemplatesByCourse(
            @RequestParam Integer partnerId, @RequestParam Integer courseId) {
        return ResponseEntity.ok(templateService.getTemplatesByCourse(partnerId, courseId));
    }

    @Operation(summary = "Create a report template")
    @PostMapping
    public ResponseEntity<ReportTemplateResponse> createTemplate(
            @Valid @RequestBody CreateReportTemplateRequest request,
            @RequestParam Integer partnerId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request, partnerId));
    }

    @Operation(summary = "Update a report template")
    @PutMapping("/{id}")
    public ResponseEntity<ReportTemplateResponse> updateTemplate(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateReportTemplateRequest request,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(templateService.updateTemplate(id, request, partnerId));
    }

    @Operation(summary = "Delete a report template")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTemplate(@PathVariable Integer id, @RequestParam Integer partnerId) {
        templateService.deleteTemplate(id, partnerId);
    }
}
