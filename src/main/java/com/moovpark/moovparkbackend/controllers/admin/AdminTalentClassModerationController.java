package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.TalentClassRequests.Reject;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.ModerationItem;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.services.talent.TalentClassModerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Hàng duyệt lớp phụ huynh cho admin hệ thống. Dưới /api/admin/talent/** nên đã thuộc Endpoints.SYSTEM_ADMIN_ROUTES
 * (cùng AdminTalentModerationController).
 */
@RestController
@RequestMapping("/api/admin/talent/moderation/classes")
@RequiredArgsConstructor
@Tag(name = "Admin Talent Moderation", description = "Duyệt / từ chối lớp phụ huynh đăng công khai")
public class AdminTalentClassModerationController {

    private final TalentClassModerationService moderation;

    @Operation(summary = "Danh sách lớp theo trạng thái (mặc định PENDING_REVIEW), cũ nhất trước")
    @GetMapping
    public ResponseEntity<Page<ModerationItem>> list(@RequestParam(required = false) TalentClassStatus status, Pageable pageable) {
        return ResponseEntity.ok(moderation.list(status, pageable));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ModerationItem> approve(@PathVariable Integer id, @AuthenticationPrincipal User admin) {
        return ResponseEntity.ok(moderation.approve(id, admin.getId()));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ModerationItem> reject(@PathVariable Integer id, @Valid @RequestBody Reject request,
                                                 @AuthenticationPrincipal User admin) {
        return ResponseEntity.ok(moderation.reject(id, request.reason(), admin.getId()));
    }
}
