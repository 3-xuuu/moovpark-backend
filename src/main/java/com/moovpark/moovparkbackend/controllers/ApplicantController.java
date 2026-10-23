package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ApplicantSearchRequests.ApplicantFilter;
import com.moovpark.moovparkbackend.dto.request.ApplicantSearchRequests.BulkApplicantStageRequest;
import com.moovpark.moovparkbackend.dto.response.ApplicantSearchResponses.ApplicantSearchResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.BulkStageResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.talent.ApplicantSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * "Tất cả ứng viên" — hồ sơ trên mọi tin tuyển của trung tâm và chi nhánh. Đặt dưới /api/partner/job-posts
 * để dùng chung nhóm quyền RECRUITMENT_ROUTES (HR + chủ trung tâm).
 */
@RestController
@RequestMapping("/api/partner/job-posts/applicants")
@RequiredArgsConstructor
@Tag(name = "Applicants", description = "Cross-job applicant search, export and bulk stage moves")
public class ApplicantController {

    private final ApplicantSearchService applicantSearchService;
    private final PartnerService partnerService;

    @Operation(summary = "Tìm hồ sơ trên mọi tin (lọc, đếm theo trạng thái, phân trang ở server)")
    @GetMapping
    public ResponseEntity<ApplicantSearchResult> search(
            @ModelAttribute ApplicantFilter filter, Pageable pageable, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(applicantSearchService.search(partnerId(user), filter, pageable));
    }

    /** ids rỗng = toàn bộ kết quả lọc (tối đa 5.000 dòng). */
    @Operation(summary = "Xuất Excel hồ sơ theo bộ lọc")
    @GetMapping(value = "/export.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> export(
            @ModelAttribute ApplicantFilter filter,
            @RequestParam(required = false) List<Integer> ids,
            @RequestParam(defaultValue = "en") String lang,
            @AuthenticationPrincipal User user) {
        String exportedBy = user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername();
        byte[] body = applicantSearchService.export(partnerId(user), filter, ids, lang, exportedBy);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"applicants-" + LocalDate.now() + ".xlsx\"")
                .body(body);
    }

    @Operation(summary = "Chuyển trạng thái nhiều hồ sơ (nhiều tin); email ứng viên như ở Kanban")
    @PatchMapping("/bulk-stage")
    public ResponseEntity<BulkStageResult> bulkStage(
            @Valid @RequestBody BulkApplicantStageRequest request, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(applicantSearchService.bulkMoveStage(partnerId(user), request.applicationIds(), request.stage()));
    }

    private Integer partnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
