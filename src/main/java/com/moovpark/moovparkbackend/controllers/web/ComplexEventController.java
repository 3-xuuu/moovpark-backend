package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.CreateEventRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.ReorderRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.UpdateEventRequest;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.AdminComplexEventResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ComplexEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin CRUD showcase events cho Complex (Birthday Party service, Sports Day, Workshop, ...).
 */
@RestController
@RequestMapping("/api/complex-events")
@RequiredArgsConstructor
@Tag(name = "Complex Events", description = "CRUD showcase events của Complex")
public class ComplexEventController {

    private final ComplexEventService service;

    @Operation(summary = "List events của Complex đang đăng nhập")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @GetMapping
    public ResponseEntity<List<AdminComplexEventResponse>> list(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listByAuthUser(user.getId()));
    }

    @Operation(summary = "Tạo mới event / dịch vụ showcase")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @PostMapping
    public ResponseEntity<AdminComplexEventResponse> create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody CreateEventRequest req
    ) {
        return ResponseEntity.ok(service.create(user.getId(), req));
    }

    @Operation(summary = "Cập nhật event")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @PutMapping("/{id}")
    public ResponseEntity<AdminComplexEventResponse> update(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody UpdateEventRequest req
    ) {
        return ResponseEntity.ok(service.update(user.getId(), id, req));
    }

    @Operation(summary = "Xoá event")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Reorder displayOrder")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @PostMapping("/reorder")
    public ResponseEntity<Void> reorder(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ReorderRequest req
    ) {
        service.reorder(user.getId(), req);
        return ResponseEntity.noContent().build();
    }
}
