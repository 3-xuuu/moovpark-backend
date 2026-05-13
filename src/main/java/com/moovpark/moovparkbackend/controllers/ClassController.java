package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ClassService;
import com.moovpark.moovparkbackend.services.PartnerService;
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

@RestController
@RequestMapping("/api/partner/classes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
@Tag(name = "Partner - Classes", description = "Class CRUD for Partner")
public class ClassController {

    private final ClassService classService;
    private final PartnerService partnerService;

    /** @deprecated Use {@link #pageClasses}. */
    @Deprecated
    @Operation(summary = "List all classes (legacy unpaginated)")
    @GetMapping("/all")
    public ResponseEntity<List<ClassResponse.ClassSummary>> listClassesLegacy(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(classService.listClasses(getPartnerId(user)));
    }

    @Operation(summary = "Page classes for current partner")
    @GetMapping
    public ResponseEntity<Page<ClassResponse.ClassSummary>> pageClasses(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(defaultValue = "") String search) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(classService.pageClasses(getPartnerId(user), search, pageable));
    }

    @Operation(summary = "Get class detail with students")
    @GetMapping("/{id}")
    public ResponseEntity<ClassResponse.ClassDetail> getClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(classService.getClass(id, getPartnerId(user)));
    }

    @Operation(summary = "Create a new class")
    @PostMapping
    public ResponseEntity<ClassResponse.ClassSummary> createClass(
            @Valid @RequestBody ClassCreateRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(classService.createClass(request, getPartnerId(user)));
    }

    @Operation(summary = "Update an existing class")
    @PutMapping("/{id}")
    public ResponseEntity<ClassResponse.ClassSummary> updateClass(
            @PathVariable Integer id,
            @Valid @RequestBody ClassCreateRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(classService.updateClass(id, request, getPartnerId(user)));
    }

    @Operation(summary = "Delete a class")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        classService.deleteClass(id, getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}

