package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.request.StudentUpdateRequest;
import com.moovpark.moovparkbackend.dto.request.WithdrawRequest;
import com.moovpark.moovparkbackend.dto.response.StudentImportResult;
import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.StudentImportService;
import com.moovpark.moovparkbackend.services.StudentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/partner/students")
@RequiredArgsConstructor
// Phân quyền gom về SecurityConfig (Endpoints.STAFF_ROUTES).
@Tag(name = "Partner - Students", description = "Student management for Partner")
public class StudentController {

    private final StudentService studentService;
    private final StudentImportService studentImportService;
    private final PartnerService partnerService;

    @Operation(summary = "List all parents for current partner")
    @GetMapping("/parents")
    public ResponseEntity<List<StudentResponse.ParentSummary>> listParents(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentService.listParents(getAccessContext(user)));
    }

    @Operation(summary = "Typeahead search parents (top-N, capped 50)")
    @GetMapping("/parents/search")
    public ResponseEntity<List<StudentResponse.ParentSummary>> searchParents(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(studentService.searchParents(getAccessContext(user), search, limit));
    }

    /**
     * @deprecated Replaced by {@link #pageStudents}. Old FE without page param van work
     *             (default page=0, size=20) nhung khuyen khich migrate.
     */
    @Deprecated
    @Operation(summary = "List all students (legacy unpaginated)")
    @GetMapping("/all")
    public ResponseEntity<List<StudentResponse.StudentSummary>> listStudentsLegacy(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentService.listStudents(getAccessContext(user)));
    }

    /**
     * Paginated students list — main endpoint.
     *
     * WHY default size = 25?
     *   → Sweet spot: 1 viewport ~10 row, scroll xuong ~25 → 1 page du xem,
     *     khong qua to cho mobile.
     * WHY size cap 200?
     *   → Defense vs accident/abuse — neu FE bug gui size=10000, BE giu lai bound.
     */
    @Operation(summary = "Page students for current partner with optional search")
    @GetMapping
    public ResponseEntity<Page<StudentResponse.StudentSummary>> pageStudents(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(defaultValue = "") String search) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(studentService.pageStudents(getAccessContext(user), search, pageable));
    }

    @Operation(summary = "Get student detail")
    @GetMapping("/{id}")
    public ResponseEntity<StudentResponse.StudentDetail> getStudent(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentService.getStudent(id, getAccessContext(user)));
    }

    @Operation(summary = "Create student (dual-mode: existing or new parent)")
    @PostMapping
    public ResponseEntity<Void> createStudent(
            @Valid @RequestBody StudentCreateRequest request,
            @AuthenticationPrincipal User user) {
        studentService.createStudent(request, getAccessContext(user));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    // ──────────────────── Bulk Import (Excel) ────────────────────

    @Operation(summary = "Download .xlsx template for bulk student import")
    @GetMapping("/import/template")
    public ResponseEntity<byte[]> downloadImportTemplate(
            @RequestParam(required = false) String lang) {
        // lang den tu language.store FE (?lang=vi|en|zh|th|id|ms). null/khong ho tro -> service fallback vi.
        byte[] body = studentImportService.buildTemplate(lang);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-student-template.xlsx\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }

    /**
     * Import hoc vien tu Excel — 2 pha dung chung 1 endpoint:
     *   - commit=false (mac dinh): PREVIEW dry-run, KHONG ghi DB -> tra ve bao cao tung dong.
     *   - commit=true            : ghi that nhung dong hop le.
     *
     * WHY 1 endpoint + flag thay vi 2 endpoint?
     *   -> Cung pipeline parse+validate, chi khac buoc persist. Tach 2 endpoint se
     *      duplicate ca contract; flag commit dien dat dung ban chat "dry-run vs apply".
     * WHY re-upload o pha commit (khong cache server-side)?
     *   -> Stateless, khong ton bo nho/temp-file + TTL. Re-validate luc commit con la
     *      diem CONG: bat duoc thay doi data giua 2 pha (vd PH vua duoc tao boi admin khac).
     */
    @Operation(summary = "Import students from Excel (commit=false = preview, true = apply)")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StudentImportResult> importStudents(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean commit,
            @RequestParam(required = false) String lang,
            @RequestParam(required = false) Integer branchId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentImportService.importStudents(
                file, getAccessContext(user), commit, lang, branchId));
    }

    @Operation(summary = "Update student + parent info")
    @PutMapping("/{id}")
    public ResponseEntity<Void> updateStudent(
            @Valid @RequestBody StudentUpdateRequest request,
            @AuthenticationPrincipal User user) {
        studentService.updateStudent(request, getAccessContext(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Toggle student status")
    @PatchMapping("/{id}/status")
    public ResponseEntity<Void> toggleStatus(
            @PathVariable Integer id,
            @RequestParam String status,
            @AuthenticationPrincipal User user) {
        studentService.toggleStatus(id, status, getAccessContext(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Assign multiple students to a class (with capacity check)")
    @PostMapping("/bulk-assign")
    public ResponseEntity<Void> bulkAssign(
            @Valid @RequestBody BulkAssignRequest request,
            @AuthenticationPrincipal User user) {
        studentService.bulkAssign(request, getAccessContext(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Withdraw student from classes")
    @PostMapping("/withdraw")
    public ResponseEntity<Void> withdrawClasses(
            @Valid @RequestBody WithdrawRequest request,
            @AuthenticationPrincipal User user) {
        studentService.withdrawClasses(request, getAccessContext(user));
        return ResponseEntity.ok().build();
    }

    private StudentAccessContext getAccessContext(User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        // Only a branch owner logs in with PARTNER. Operational staff (including
        // SALES) are authorized by their staff role and must not be rejected by
        // the owner's delegated-capability switch.
        boolean requiresBranchDelegation = user.getRoles().contains(UserRole.PARTNER);
        return new StudentAccessContext(partnerId, requiresBranchDelegation);
    }
}
