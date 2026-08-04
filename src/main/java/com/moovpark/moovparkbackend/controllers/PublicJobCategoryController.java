package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.JobCategoryResponses.JobCategoryView;
import com.moovpark.moovparkbackend.services.JobCategoryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Taxonomy nganh nghe (5 khoi, xem V20260804_01__create_job_categories.sql) —
 * public, khong auth. Dung chung boi talent.moovpark.com (filter viec lam) VA
 * cac form Staff/Teacher trong /admin (khong can tach endpoint rieng vi day la
 * master data khong nhay cam, giong pattern /api/public/job-posts).
 */
@RestController
@RequestMapping("/api/public/job-categories")
@RequiredArgsConstructor
@Tag(name = "Public Job Category", description = "Job/staff category taxonomy (5 groups)")
public class PublicJobCategoryController {

    private final JobCategoryService jobCategoryService;

    @GetMapping
    public ResponseEntity<List<JobCategoryView>> list(
            @RequestParam(required = false, defaultValue = "vi") String lang,
            @RequestParam(required = false) String groupCode) {
        return ResponseEntity.ok(jobCategoryService.listActive(lang, groupCode));
    }
}
