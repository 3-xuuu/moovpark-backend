package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.TenantDeletionRequest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.TenantDeletionRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** TC-F-13: platform queue for tenant-deletion requests. */
@RestController
@RequestMapping("/api/admin/system/tenant-deletion-requests")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Tenant deletion queue")
public class AdminTenantDeletionRequestController {

    private final TenantDeletionRequestService service;

    public record ResolveRequest(String status, String note) {}

    @Operation(summary = "Pending tenant deletion requests")
    @GetMapping
    public List<TenantDeletionRequest> pending() {
        return service.pending();
    }

    @Operation(summary = "Approve or reject a tenant deletion request")
    @PostMapping("/{id}/resolve")
    public TenantDeletionRequest resolve(@PathVariable Long id,
                                         @RequestBody ResolveRequest request,
                                         @AuthenticationPrincipal User user) {
        return service.resolve(id, request.status(), user.getId(), request.note());
    }
}
