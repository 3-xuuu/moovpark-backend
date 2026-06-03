package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ClassService;
import com.moovpark.moovparkbackend.services.ZoneScopeResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Class CRUD — zone-scoped resource.
 *
 * Zone scope resolution (xem {@link ZoneScopeResolver}):
 *   - PARTNER caller: auto-resolve sang zone cua ho, ignore ?zoneId.
 *   - Root caller (CENTER/COMPLEX/staff): pass ?zoneId de scope; null = cross-zone read.
 *   - Write (POST/PUT/DELETE) BAT BUOC zoneId neu caller la root.
 */
@RestController
@RequestMapping("/api/partner/classes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
@Tag(name = "Partner - Classes", description = "Class CRUD (zone-scoped)")
public class ClassController {

    private final ClassService classService;
    private final ZoneScopeResolver zoneScopeResolver;

    /** @deprecated Use {@link #pageClasses}. */
    @Deprecated
    @Operation(summary = "List classes (legacy)")
    @GetMapping("/all")
    public ResponseEntity<List<ClassResponse.ClassSummary>> listClassesLegacy(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        return ResponseEntity.ok(classService.listClasses(zoneScopeResolver.resolveForRead(user, zoneId)));
    }

    @Operation(summary = "Page classes (zone-scoped or cross-zone)")
    @GetMapping
    public ResponseEntity<Page<ClassResponse.ClassSummary>> pageClasses(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(defaultValue = "") String search) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(
                classService.pageClasses(zoneScopeResolver.resolveForRead(user, zoneId), search, pageable));
    }

    @Operation(summary = "Get class detail")
    @GetMapping("/{id}")
    public ResponseEntity<ClassResponse.ClassDetail> getClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        return ResponseEntity.ok(classService.getClass(id, zoneScopeResolver.resolveForRead(user, zoneId)));
    }

    @Operation(summary = "Create class (yeu cau zoneId cho root caller)")
    @PostMapping
    public ResponseEntity<ClassResponse.ClassSummary> createClass(
            @Valid @RequestBody ClassCreateRequest request,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(classService.createClass(request, zoneScopeResolver.resolveForWrite(user, zoneId)));
    }

    @Operation(summary = "Update class")
    @PutMapping("/{id}")
    public ResponseEntity<ClassResponse.ClassSummary> updateClass(
            @PathVariable Integer id,
            @Valid @RequestBody ClassCreateRequest request,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        return ResponseEntity.ok(
                classService.updateClass(id, request, zoneScopeResolver.resolveForWrite(user, zoneId)));
    }

    @Operation(summary = "Delete class")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        classService.deleteClass(id, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Đóng lớp (hết kỳ — không nhận HS mới)")
    @PostMapping("/{id}/close")
    public ResponseEntity<Void> closeClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        classService.closeClass(id, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Mở lại lớp đã đóng")
    @PostMapping("/{id}/reopen")
    public ResponseEntity<Void> reopenClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        classService.reopenClass(id, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.noContent().build();
    }
}
