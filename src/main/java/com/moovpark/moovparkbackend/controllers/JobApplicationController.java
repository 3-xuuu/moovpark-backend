package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.JobApplicationRequests.BulkMoveStageRequest;
import com.moovpark.moovparkbackend.dto.request.JobApplicationRequests.HireRequest;
import com.moovpark.moovparkbackend.dto.request.JobApplicationRequests.MoveStageRequest;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.BulkStageResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.HireResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Partner-scoped — kanban ứng viên của 1 JobPost + Hire (sinh Teacher/Staff).
 */
@RestController
@RequestMapping("/api/partner/job-posts/{jobPostId}/applications")
@RequiredArgsConstructor
@Tag(name = "Job Application", description = "Center/complex candidate kanban + hire")
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;
    private final PartnerService partnerService;

    @GetMapping
    public ResponseEntity<Page<JobApplicationSummary>> list(
            @PathVariable Integer jobPostId, Pageable pageable, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobApplicationService.listApplications(jobPostId, getPartnerId(user), pageable));
    }

    @PatchMapping("/{applicationId}/stage")
    public ResponseEntity<Void> moveStage(
            @PathVariable Integer jobPostId,
            @PathVariable Integer applicationId,
            @Valid @RequestBody MoveStageRequest request,
            @AuthenticationPrincipal User user) {
        jobApplicationService.moveStage(jobPostId, applicationId, getPartnerId(user), request.stage(), request.note());
        return ResponseEntity.noContent().build();
    }

    /**
     * ids rỗng/không gửi = xuất TOÀN BỘ hồ sơ của tin; có giá trị = chỉ những hồ sơ
     * được chọn (bulk checkbox ở kanban FE). exportedByName lấy từ user đăng nhập,
     * không nhận từ client — tránh giả mạo dòng "Xuất bởi" trong file.
     */
    @Operation(summary = "[STAFF] Xuất Excel danh sách hồ sơ ứng tuyển")
    @GetMapping(value = "/export.xlsx",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> exportExcel(
            @PathVariable Integer jobPostId,
            @RequestParam(required = false) List<Integer> ids,
            @RequestParam(defaultValue = "en") String lang,
            @AuthenticationPrincipal User user) {
        String exportedByName = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName() : user.getUsername();
        byte[] body = jobApplicationService.exportApplicationsExcel(
                jobPostId, getPartnerId(user), ids, lang, exportedByName);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"applicants-" + jobPostId + ".xlsx\"")
                .body(body);
    }

    @PatchMapping("/bulk-stage")
    public ResponseEntity<BulkStageResult> bulkMoveStage(
            @PathVariable Integer jobPostId,
            @Valid @RequestBody BulkMoveStageRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobApplicationService.bulkMoveStage(
                jobPostId, getPartnerId(user), request.applicationIds(), request.stage()));
    }

    @PatchMapping("/{applicationId}/viewed")
    public ResponseEntity<Void> markViewed(
            @PathVariable Integer jobPostId,
            @PathVariable Integer applicationId,
            @AuthenticationPrincipal User user) {
        jobApplicationService.markViewed(jobPostId, applicationId, getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    /** Body chỉ cần khi category của tin không có defaultStaffRole — xem JobApplicationService#hire. */
    @PostMapping("/{applicationId}/hire")
    public ResponseEntity<HireResult> hire(
            @PathVariable Integer jobPostId,
            @PathVariable Integer applicationId,
            @RequestBody(required = false) HireRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobApplicationService.hire(jobPostId, applicationId, getPartnerId(user),
                request == null ? null : request.staffRoleOverride(), isOwner(user),
                request == null ? null : request.classId(), request == null ? null : request.sessionFee(),
                request == null ? null : request.teacherPayPerSession()));
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }

    /** Chủ trường = có role gắn trực tiếp vào tenant, khác HR (nhân viên được thuê quản lý). */
    private boolean isOwner(User user) {
        return user.getRoles().stream().anyMatch(r ->
                r == com.moovpark.moovparkbackend.models.enums.UserRole.CENTER
                        || r == com.moovpark.moovparkbackend.models.enums.UserRole.COMPLEX);
    }
}
