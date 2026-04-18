package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.CreateSignatureProgramRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.ReorderRequest;
import com.moovpark.moovparkbackend.dto.request.ComplexShowcaseRequests.UpdateSignatureProgramRequest;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.AdminSignatureProgramResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ComplexSignatureProgramService;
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
 * Admin CRUD signature programs cho Complex.
 *
 * WHY không nhận partnerId trên URL?
 * -> Server tự resolve partnerId từ authenticated user → ngăn IDOR.
 *    Một Complex-admin chỉ quản lý đúng Complex của mình.
 */
@RestController
@RequestMapping("/api/complex-signature-programs")
@RequiredArgsConstructor
@Tag(name = "Complex Signature Programs", description = "CRUD signature programs của Complex")
public class ComplexSignatureProgramController {

    private final ComplexSignatureProgramService service;

    @Operation(summary = "List signature programs của Complex đang đăng nhập")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @GetMapping
    public ResponseEntity<List<AdminSignatureProgramResponse>> list(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listByAuthUser(user.getId()));
    }

    @Operation(summary = "Tạo mới signature program")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @PostMapping
    public ResponseEntity<AdminSignatureProgramResponse> create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody CreateSignatureProgramRequest req
    ) {
        return ResponseEntity.ok(service.create(user.getId(), req));
    }

    @Operation(summary = "Cập nhật signature program")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @PutMapping("/{id}")
    public ResponseEntity<AdminSignatureProgramResponse> update(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody UpdateSignatureProgramRequest req
    ) {
        return ResponseEntity.ok(service.update(user.getId(), id, req));
    }

    @Operation(summary = "Xoá signature program")
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'COMPLEX')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Reorder — sắp xếp lại displayOrder theo danh sách id truyền vào")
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
