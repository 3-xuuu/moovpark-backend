package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.StartTranslationJobRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationJobResponse;
import com.moovpark.moovparkbackend.dto.response.TranslationStatusResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TranslationJobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dịch nội dung bằng AI theo yêu cầu: admin bấm một ngôn ngữ → job chạy nền → FE poll tiến độ.
 *
 * <p>Phạm vi (cùng mô hình với {@link TranslationReviewController}):</p>
 * <ul>
 *   <li>CENTER/COMPLEX/PARTNER: {@code scope=TENANT} (mặc định), nội dung của node mình (root phủ cả chi nhánh).</li>
 *   <li>SYSTEM_ADMIN: {@code scope=SYSTEM}, nội dung hệ thống (Academy, gói dịch vụ). SYSTEM_ADMIN không có node tenant
 *       nên {@code scope=TENANT} bị chặn 403 (fail-closed trong {@link CallerContext#partnerId()}).</li>
 * </ul>
 */
@RestController
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'CENTER', 'COMPLEX', 'PARTNER')")
@RequestMapping("/api/translation-jobs")
@RequiredArgsConstructor
@Tag(name = "Translation Jobs", description = "Dịch nội dung bằng AI theo yêu cầu (bấm ngôn ngữ nào dịch ngôn ngữ đó)")
public class TranslationJobController {

    private final TranslationJobService jobService;
    private final CallerContextService callerContextService;

    @Operation(summary = "Trạng thái dịch từng ngôn ngữ (thiếu / lỗi thời / đủ) + job đang chạy")
    @GetMapping("/status")
    public ResponseEntity<TranslationStatusResponse> status(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "TENANT") String scope) {
        return ResponseEntity.ok(jobService.status(scopePartnerId(user, scope)));
    }

    @Operation(summary = "Bấm dịch toàn bộ nội dung sang một ngôn ngữ (chạy nền, 202). 409 nếu đang có job chạy")
    @PostMapping
    public ResponseEntity<TranslationJobResponse> start(
            @AuthenticationPrincipal User user,
            @RequestBody StartTranslationJobRequest request) {
        Integer partnerId = scopePartnerId(user, request.scope());
        return ResponseEntity.accepted().body(jobService.start(partnerId, request.targetLang(), user.getId()));
    }

    @Operation(summary = "Tiến độ một job (FE poll)")
    @GetMapping("/{id}")
    public ResponseEntity<TranslationJobResponse> get(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        TranslationJobResponse job = jobService.get(id);
        CallerContext ctx = callerContextService.resolve(user);
        // Chặn đọc job của tenant khác; SYSTEM_ADMIN xem được mọi job.
        if (!ctx.isSystemAdmin() && !ctx.partnerId().equals(job.partnerId())) {
            throw new ForbiddenException("This translation job belongs to another center.");
        }
        return ResponseEntity.ok(job);
    }

    /** SYSTEM → null (chỉ SYSTEM_ADMIN). TENANT → node của caller. */
    private Integer scopePartnerId(User user, String scope) {
        CallerContext ctx = callerContextService.resolve(user);
        if ("SYSTEM".equalsIgnoreCase(scope)) {
            if (!ctx.isSystemAdmin()) throw new ForbiddenException("Only a system admin can translate system content.");
            return null;
        }
        if (scope != null && !scope.isBlank() && !"TENANT".equalsIgnoreCase(scope)) {
            throw new BusinessException("scope must be TENANT or SYSTEM");
        }
        return ctx.partnerId();
    }
}
