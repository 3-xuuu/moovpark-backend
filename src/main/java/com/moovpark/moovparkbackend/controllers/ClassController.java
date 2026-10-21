package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ClassCreateRequest;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.dto.response.ClassResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ClassImportService;
import com.moovpark.moovparkbackend.services.ClassService;
import com.moovpark.moovparkbackend.services.ZoneScopeResolver;
import com.moovpark.moovparkbackend.utils.ExcelImportSupport;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Class CRUD — zone-scoped resource.
 *
 * Zone scope resolution (xem {@link ZoneScopeResolver}):
 *   - PARTNER caller: auto-resolve sang zone cua ho, ignore ?zoneId.
 *   - Root caller (CENTER/COMPLEX/staff): pass ?zoneId de scope; null = cross-zone read.
 *   - Write (POST/PUT/DELETE) BAT BUOC zoneId neu caller la root.
 *
 * <p>Phân quyền ĐỌC gom về SecurityConfig ({@code Endpoints.CORE_SCHOOL_ROUTES}) —
 * CENTER/COMPLEX/PARTNER/RECEPTION/SALES/ACADEMIC. Phân quyền GHI siết riêng bằng
 * {@code @PreAuthorize} trên từng method (ROLE-AUDIT P0-13, 22/09/2026): RECEPTION/SALES
 * bỏ quyền ghi lớp — trước đây route group rộng ở trên cho GHI y hệt ĐỌC, không phân
 * biệt được lễ tân/kinh doanh với học vụ/chủ trường.</p>
 */
@RestController
@RequestMapping("/api/partner/classes")
@RequiredArgsConstructor
@Tag(name = "Partner - Classes", description = "Class CRUD (zone-scoped)")
public class ClassController {

    private final ClassService classService;
    private final ZoneScopeResolver zoneScopeResolver;
    private final ClassImportService classImportService;

    // ──────────────────── Bulk Import (Excel) ────────────────────

    @Operation(summary = "Download .xlsx template for bulk class import")
    @GetMapping("/import/template")
    public ResponseEntity<byte[]> downloadImportTemplate(@RequestParam(required = false) String lang) {
        // lang den tu language.store cua FE (?lang=...) vi apiClient KHONG forward Accept-Language.
        byte[] body = classImportService.buildTemplate(lang);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-class-template.xlsx\"")
                .contentType(MediaType.parseMediaType(ExcelImportSupport.XLSX_CONTENT_TYPE))
                .body(body);
    }

    /**
     * Import lop tu Excel. commit=false = PREVIEW dry-run; commit=true = ghi that.
     *
     * WHY resolveForWrite (khong phai resolveForRead)?
     *   -> Import LA ghi du lieu. Root caller BAT BUOC chi ro zoneId de biet lop thuoc chi nhanh
     *      nao — giong het rang buoc cua POST tao lop le. Ap dung cho CA pha preview de bao cao
     *      xem truoc phan anh dung zone se ghi.
     */
    @Operation(summary = "Import classes from Excel (commit=false = preview, true = apply)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BulkImportResult> importClasses(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId,
            @RequestParam(defaultValue = "false") boolean commit,
            // strict (mac dinh true): con dong loi → KHONG ghi gi, tra rejected=true. false = bo qua dong loi.
            @RequestParam(defaultValue = "true") boolean strict,
            @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(classImportService.importClasses(
                file, zoneScopeResolver.resolveForWrite(user, zoneId),
                new com.moovpark.moovparkbackend.services.ImportOptions(commit, strict, lang, user.getId())));
    }

    /** File goc + cot Ket qua/Ly do, to mau dong loi — user sua tai cho roi upload lai. Khong ghi DB. */
    @Operation(summary = "Return the uploaded class file annotated with per-row import result (no write)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PostMapping(value = "/import/annotated", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> annotatedImportFile(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId,
            @RequestParam(required = false) String lang) {
        byte[] body = classImportService.buildAnnotatedFile(file, zoneScopeResolver.resolveForWrite(user, zoneId), lang);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-class-import-errors.xlsx\"")
                .contentType(MediaType.parseMediaType(ExcelImportSupport.XLSX_CONTENT_TYPE))
                .body(body);
    }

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
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PostMapping
    public ResponseEntity<ClassResponse.ClassSummary> createClass(
            @Valid @RequestBody ClassCreateRequest request,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(classService.createClass(request, zoneScopeResolver.resolveForWrite(user, zoneId)));
    }

    @Operation(summary = "Update class")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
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
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        classService.deleteClass(id, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Đóng lớp (hết kỳ — không nhận HS mới)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PostMapping("/{id}/close")
    public ResponseEntity<Void> closeClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        classService.closeClass(id, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Mở lại lớp đã đóng")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PostMapping("/{id}/reopen")
    public ResponseEntity<Void> reopenClass(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        classService.reopenClass(id, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.noContent().build();
    }
}
