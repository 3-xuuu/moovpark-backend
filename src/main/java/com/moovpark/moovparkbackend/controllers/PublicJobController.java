package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.JobApplicationRequests.ApplyToJobRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobSummary;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobPostService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Public (talent.moovpark.com) — browse job posts + apply. Không auth, xem
 * SecurityConfig/Endpoints.PUBLIC_GET_ENDPOINTS + PUBLIC_POST_ENDPOINTS.
 */
@RestController
@RequestMapping("/api/public/job-posts")
@RequiredArgsConstructor
@Tag(name = "Public Job Post", description = "Public job listing + apply (talent.moovpark.com)")
public class PublicJobController {

    private final JobPostService jobPostService;
    private final JobApplicationService jobApplicationService;

    @GetMapping
    public ResponseEntity<Page<PublicJobSummary>> search(
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String province,
            @RequestParam(required = false) JobRoleKind roleKind,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(required = false) String keyword,
            Pageable pageable) {
        return ResponseEntity.ok(jobPostService.searchPublicJobs(
                country, province, roleKind, employmentType, keyword, pageable));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<PublicJobDetail> getBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(jobPostService.getPublicJobBySlug(slug));
    }

    @Operation(summary = "Apply to a job post (Public)")
    @PostMapping(value = "/{slug}/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> apply(
            @PathVariable String slug,
            @Valid @RequestPart("application") ApplyToJobRequest request,
            @RequestPart(value = "cvFile", required = false) MultipartFile cvFile) {
        jobApplicationService.apply(slug, request, cvFile);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
