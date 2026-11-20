package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.services.talent.TalentModerationService;
import com.moovpark.moovparkbackend.services.talent.TalentModerationService.ModerationItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Hàng duyệt tin Talent cho admin hệ thống. Nằm dưới /api/admin/talent/** nên đã thuộc
 * Endpoints.SYSTEM_ADMIN_ROUTES (hasRole SYSTEM_ADMIN), như EmployerInquiryController.
 */
@RestController
@RequestMapping("/api/admin/talent/moderation/job-posts")
@RequiredArgsConstructor
@Tag(name = "Admin Talent Moderation", description = "Duyệt / từ chối tin tuyển Talent")
public class AdminTalentModerationController {

    private final TalentModerationService moderation;

    @Operation(summary = "Danh sách tin theo trạng thái (mặc định PENDING_REVIEW), cũ nhất trước")
    @GetMapping
    public ResponseEntity<Page<ModerationItem>> list(@RequestParam(required = false) JobPostStatus status, Pageable pageable) {
        return ResponseEntity.ok(moderation.list(status, pageable));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ModerationItem> approve(@PathVariable Integer id, @AuthenticationPrincipal User admin) {
        return ResponseEntity.ok(moderation.approve(id, admin.getId()));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ModerationItem> reject(@PathVariable Integer id, @Valid @RequestBody RejectRequest request,
                                                 @AuthenticationPrincipal User admin) {
        return ResponseEntity.ok(moderation.reject(id, request.reason(), admin.getId()));
    }

    public record RejectRequest(@NotBlank @Size(max = 2000) String reason) {}
}
