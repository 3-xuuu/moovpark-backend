package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostSummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Partner-scoped — center/complex quản lý tin tuyển dụng của mình.
 * Ownership + quota/feature gate nằm ở JobPostServiceImpl (mirror TeacherManagementController).
 */
@RestController
@RequestMapping("/api/partner/job-posts")
@RequiredArgsConstructor
@Tag(name = "Job Post", description = "Center/complex recruitment job postings")
public class JobPostController {

    private final JobPostService jobPostService;
    private final PartnerService partnerService;
    private final com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService homeSlotService;

    @PostMapping
    public ResponseEntity<JobPostSummary> create(
            @Valid @RequestBody CreateJobPostRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobPostService.createJobPost(request, getPartnerId(user)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<JobPostDetail> update(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateJobPostRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobPostService.updateJobPost(id, request, getPartnerId(user)));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<Void> publish(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        jobPostService.publishJobPost(id, getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<Void> close(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        jobPostService.closeJobPost(id, getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<Page<JobPostSummary>> list(Pageable pageable, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobPostService.listJobPosts(getPartnerId(user), pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobPostDetail> get(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobPostService.getJobPost(id, getPartnerId(user)));
    }

    // ── Quảng bá tin bằng Credits: cùng dịch vụ và giá với Talent Lite, chỉ khác người gọi (staff MoovOS thay vì tài khoản Lite).

    @PostMapping("/{id}/boost")
    public ResponseEntity<JobPostDetail> boost(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobPostService.boostJobPost(id, getPartnerId(user)));
    }

    @PostMapping("/{id}/bump")
    public ResponseEntity<JobPostDetail> bump(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(jobPostService.bumpJobPost(id, getPartnerId(user)));
    }

    @PostMapping("/{id}/home-slot")
    public ResponseEntity<com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService.SlotView> buyHomeSlot(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(homeSlotService.buy(id, getPartnerId(user)));
    }

    @DeleteMapping("/{id}/home-slot")
    public ResponseEntity<Void> cancelHomeSlot(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        homeSlotService.cancelWaiting(id, getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    /** Khai báo trước {@code /{id}} trong cùng lớp nên Spring ưu tiên đường dẫn literal này. */
    @GetMapping("/home-slots")
    public ResponseEntity<com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService.Overview> homeSlots(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(homeSlotService.overview(getPartnerId(user)));
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
