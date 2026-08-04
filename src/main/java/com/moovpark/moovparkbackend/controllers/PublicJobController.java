package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobSummary;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import com.moovpark.moovparkbackend.services.JobPostService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    @GetMapping("/{slug}/same-center")
    public ResponseEntity<java.util.List<PublicJobSummary>> sameCenter(
            @PathVariable String slug,
            @RequestParam(defaultValue = "4") int limit) {
        return ResponseEntity.ok(jobPostService.getJobsAtSameCenter(slug, Math.min(limit, 12)));
    }

    // Nộp hồ sơ đã chuyển sang POST /api/talent/jobs/{slug}/apply (TalentSelfController):
    // chỉ chain /api/talent/** mới validate được JWT ứng viên (talentUserDetailsService),
    // nên để ở đây thì không thể biết ai đang nộp.
}
