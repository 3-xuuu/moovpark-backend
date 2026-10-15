package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.WinbackRequests.Audience;
import com.moovpark.moovparkbackend.dto.request.WinbackRequests.CampaignRequest;
import com.moovpark.moovparkbackend.dto.request.WinbackRequests.ConsentRequest;
import com.moovpark.moovparkbackend.dto.response.WinbackResponses.*;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.WinbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Chiến dịch mời quay lại (docs/VONG_DOI_HOC_VIEN_PLAN.md L5). Chỉ chủ trung tâm (nút gốc) tạo và gửi: tin gửi tới nhiều phụ huynh
 * nên cần quyết định của chủ. Dùng chung nhóm route bảo lưu / chuyển lớp ({@code /api/partner/enrollments/**}); phía phụ huynh bật
 * hoặc tắt đồng ý nhận tin ở {@code /api/app/marketing-consent}.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Win-back campaigns", description = "Invite former students back, only to parents who agreed to receive offers")
public class WinbackController {

    private static final String BASE = "/api/partner/enrollments/winback";

    private final WinbackService service;
    private final CallerContextService callerContextService;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "Win-back campaigns of the school with how many recipients came back")
    @GetMapping(BASE + "/campaigns")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public List<CampaignDto> list(@AuthenticationPrincipal User user) {
        return service.list(root(user).rootId());
    }

    @Operation(summary = "Create a draft campaign")
    @PostMapping(BASE + "/campaigns")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public CampaignDto create(@Valid @RequestBody CampaignRequest request, @AuthenticationPrincipal User user) {
        return service.create(request, root(user).rootId(), user.getId());
    }

    @Operation(summary = "Edit a draft campaign")
    @PutMapping(BASE + "/campaigns/{id}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public CampaignDto update(@PathVariable Integer id, @Valid @RequestBody CampaignRequest request,
                              @AuthenticationPrincipal User user) {
        return service.update(id, request, root(user).rootId());
    }

    @Operation(summary = "Delete a draft campaign")
    @DeleteMapping(BASE + "/campaigns/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public void delete(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        service.delete(id, root(user).rootId());
    }

    @Operation(summary = "Who would receive a campaign for this audience, and who cannot be reached and why")
    @PostMapping(BASE + "/audience-preview")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public Preview preview(@Valid @RequestBody Audience audience, @AuthenticationPrincipal User user) {
        return service.preview(audience, root(user).rootId());
    }

    @Operation(summary = "Send the campaign to every reachable parent; a campaign can be sent once")
    @PostMapping(BASE + "/campaigns/{id}/send")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public SendResult send(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return service.send(id, root(user).rootId(), user.getId());
    }

    @Operation(summary = "Record that a parent agreed (or withdrew) in person to receive offers")
    @PutMapping(BASE + "/parents/{parentId}/consent")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ConsentDto staffConsent(@PathVariable Integer parentId, @Valid @RequestBody ConsentRequest request,
                                   @AuthenticationPrincipal User user) {
        return service.setConsentByStaff(parentId, Boolean.TRUE.equals(request.consent()), root(user).rootId());
    }

    @Operation(summary = "Whether the parent agreed to receive offers from the school")
    @GetMapping("/api/app/marketing-consent")
    @PreAuthorize("hasRole('PARENT')")
    public ConsentDto myConsent(@AuthenticationPrincipal User user) {
        return service.consentOf(identityGuard.requireParent(user, null).getId());
    }

    @Operation(summary = "The parent agrees to, or stops, receiving offers from the school")
    @PutMapping("/api/app/marketing-consent")
    @PreAuthorize("hasRole('PARENT')")
    public ConsentDto setMyConsent(@Valid @RequestBody ConsentRequest request, @AuthenticationPrincipal User user) {
        return service.setConsent(identityGuard.requireParent(user, null).getId(), Boolean.TRUE.equals(request.consent()), "APP");
    }

    private CallerContext root(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isRootNode()) throw new ForbiddenException("Only the head office can run win-back campaigns.");
        return ctx;
    }
}
