package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.JobCategoryRequests.CreateJobCategoryRequest;
import com.moovpark.moovparkbackend.dto.request.JobCategoryRequests.UpdateJobCategoryRequest;
import com.moovpark.moovparkbackend.dto.response.JobCategoryResponses.JobCategoryAdminView;
import com.moovpark.moovparkbackend.services.JobCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AdminJobCategoryController — CRUD taxonomy nganh nghe (SYSTEM_ADMIN only).
 * code/slug cố định sau khi tạo (xem UpdateJobCategoryRequest) — deactivate
 * (isActive=false) thay vì xoá cứng, vì staffs/teachers/job_posts đã FK tới id.
 */
@RestController
@RequestMapping("/api/admin/job-categories")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Job Categories", description = "Manage job/staff category taxonomy (SYSTEM_ADMIN only)")
public class AdminJobCategoryController {

    private final JobCategoryService jobCategoryService;

    @Operation(summary = "List all categories, including inactive")
    @GetMapping
    public ResponseEntity<List<JobCategoryAdminView>> list() {
        return ResponseEntity.ok(jobCategoryService.listAllForAdmin());
    }

    @Operation(summary = "Create a new job category")
    @PostMapping
    public ResponseEntity<JobCategoryAdminView> create(@Valid @RequestBody CreateJobCategoryRequest request) {
        return ResponseEntity.ok(jobCategoryService.create(request));
    }

    @Operation(summary = "Update a job category (PATCH semantics — null field = unchanged)")
    @PutMapping("/{id}")
    public ResponseEntity<JobCategoryAdminView> update(
            @PathVariable Integer id,
            @RequestBody UpdateJobCategoryRequest request) {
        return ResponseEntity.ok(jobCategoryService.update(id, request));
    }
}
