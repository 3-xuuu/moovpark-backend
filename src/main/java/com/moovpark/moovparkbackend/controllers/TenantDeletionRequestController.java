package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.TenantDeletionRequest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TenantDeletionRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** TC-F-13: tenant owner asks the platform to delete/deactivate the whole tenant. */
@RestController
@RequestMapping("/api/partner/tenant-deletion-request")
@RequiredArgsConstructor
@Tag(name = "Tenant deletion request")
public class TenantDeletionRequestController {

    private final TenantDeletionRequestService service;
    private final CallerContextService callers;

    public record SubmitRequest(String reason) {}

    private CallerContext owner(User user) {
        CallerContext ctx = callers.resolve(user);
        if (!ctx.isOwner() || !ctx.isRootNode()) {
            throw new ForbiddenException("Only the tenant owner can request tenant deletion.");
        }
        return ctx;
    }

    @Operation(summary = "Submit a tenant deletion request")
    @PostMapping
    public ResponseEntity<TenantDeletionRequest> submit(@RequestBody(required = false) SubmitRequest request,
                                                         @AuthenticationPrincipal User user) {
        CallerContext ctx = owner(user);
        return ResponseEntity.ok(service.submit(ctx.rootId(), user.getId(), request == null ? null : request.reason()));
    }

    @Operation(summary = "Latest tenant deletion request")
    @GetMapping
    public ResponseEntity<TenantDeletionRequest> latest(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.latest(owner(user).rootId()));
    }

    @Operation(summary = "Cancel a pending tenant deletion request")
    @DeleteMapping("/{id}")
    public ResponseEntity<TenantDeletionRequest> cancel(@PathVariable Long id,
                                                        @AuthenticationPrincipal User user) {
        CallerContext ctx = owner(user);
        return ResponseEntity.ok(service.cancel(id, ctx.rootId(), user.getId()));
    }
}
