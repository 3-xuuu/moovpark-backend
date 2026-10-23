package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.talent.TalentVerificationService;
import com.moovpark.moovparkbackend.services.talent.TalentVerificationService.ProfileRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Admin MoovPark xác minh gia sư. Nằm dưới {@code /api/admin/talent/**} (Endpoints.SYSTEM_ADMIN_ROUTES). */
@RestController
@RequestMapping("/api/admin/talent")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Talent verification", description = "Xác minh danh tính và chứng chỉ gia sư")
public class AdminTalentVerificationController {

    private final TalentVerificationService service;

    public record VerifyRequest(@NotNull Boolean verified) {}

    @Operation(summary = "[ADMIN] Tìm hồ sơ gia sư (tên hoặc email chính xác); pendingOnly = còn việc cần xác minh")
    @GetMapping("/profiles")
    public ResponseEntity<Page<ProfileRow>> search(@RequestParam(required = false) String q,
                                                   @RequestParam(defaultValue = "false") boolean pendingOnly,
                                                   Pageable pageable) {
        return ResponseEntity.ok(service.search(q, pendingOnly, pageable));
    }

    @Operation(summary = "[ADMIN] Đánh dấu đã / chưa xác minh danh tính")
    @PutMapping("/profiles/{profileId}/identity")
    public ResponseEntity<Void> identity(@PathVariable Integer profileId, @Valid @RequestBody VerifyRequest request,
                                         @AuthenticationPrincipal User user) {
        service.setIdentityVerified(profileId, request.verified(), user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[ADMIN] Đánh dấu chứng chỉ đã / chưa xác minh")
    @PutMapping("/certificates/{certificateId}/verification")
    public ResponseEntity<Void> certificate(@PathVariable Integer certificateId, @Valid @RequestBody VerifyRequest request,
                                            @AuthenticationPrincipal User user) {
        service.setCertificateVerified(certificateId, request.verified(), user.getId());
        return ResponseEntity.noContent().build();
    }
}
