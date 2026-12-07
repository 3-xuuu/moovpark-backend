package com.moovpark.moovparkbackend.controllers;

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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/partner/students")
@RequiredArgsConstructor
// ĐỌC: gom về SecurityConfig (Endpoints.CORE_SCHOOL_ROUTES — CENTER/COMPLEX/
// PARTNER/RECEPTION/SALES/ACADEMIC, không phải STAFF_ROUTES). GHI nhạy cảm
// (đổi trạng thái/cho thôi học/nhập hàng loạt) siết riêng bằng @PreAuthorize
// trên từng method bên dưới — cùng khuôn ClassController đã làm ở P0-13, áp
// dụng cho students sau khi chốt nghiệp vụ (ROLE-AUDIT Đợt F5, 23/09/2026).
@Tag(name = "Partner - Students", description = "Student management for Partner")
public class StudentController {

    private final StudentService studentService;
    private final StudentImportService studentImportService;
    private final PartnerService partnerService;
    private final com.moovpark.moovparkbackend.services.AccountActivationService activationService;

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
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) Integer branchId) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(studentService.pageStudents(getAccessContext(user), search, branchId, pageable));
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

    // ──────────────────── Kích hoạt tài khoản PH (tạo hộ từ import / lead) ────────────────────

    @Operation(summary = "Parents whose login account is not activated yet (for printing activation codes)")
    @GetMapping("/parents/pending-activation")
    public ResponseEntity<List<com.moovpark.moovparkbackend.services.AccountActivationService.PendingAccount>> pendingActivation(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(activationService.pendingParents(rootTenantId(user)));
    }

    /**
     * Phát lại mã kích hoạt in tay cho 1 PH. Mã thô chỉ trả về ĐÚNG 1 lần trong response
     * này (DB giữ hash) — staff in/ghi lại ngay. Mã cũ vô hiệu.
     */
    @Operation(summary = "Re-issue a one-time activation code for a parent (returns the raw code once)")
    @PostMapping("/parents/{parentId}/activation-code")
    public ResponseEntity<com.moovpark.moovparkbackend.services.AccountActivationService.Issued> reissueActivationCode(
            @PathVariable Integer parentId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(activationService.reissueCodeForParent(parentId, rootTenantId(user), user.getId()));
    }

    /** Root tenant của caller: zone → cha; center/complex → chính nó. Cùng quy tắc StudentServiceImpl.resolveScope. */
    private Integer rootTenantId(User user) {
        var partner = partnerService.findByUserId(user.getId());
        return partner.parentId() != null ? partner.parentId() : partner.id();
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
    /**
     * ROLE-AUDIT Đợt F5 (23/09/2026): trước đây RECEPTION/SALES gọi được nhập
     * hàng loạt y hệt CENTER/COMPLEX/PARTNER/ACADEMIC (chỉ cột "Lớp" trong file bị
     * chặn riêng qua {@link #canAssignClassViaImport}, P0-12) — hẹp lại khớp
     * {@code ClassController} đã làm cho lớp ở P0-13, theo quyết định nghiệp vụ
     * (i)/(ii) của anh: SALES không tự nhập hàng loạt học viên được nữa.
     */
    @Operation(summary = "Import students from Excel (commit=false = preview, true = apply)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StudentImportResult> importStudents(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean commit,
            // strict (mac dinh true): con dong loi → KHONG ghi gi, tra rejected=true. false = bo qua dong loi.
            @RequestParam(defaultValue = "true") boolean strict,
            @RequestParam(required = false) String lang,
            @RequestParam(required = false) Integer branchId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentImportService.importStudents(
                file, getAccessContext(user),
                new StudentImportService.Options(commit, strict, lang, branchId, user.getId(),
                        canAssignClassViaImport(user))));
    }

    /** ROLE-AUDIT P0-12 (Đợt D, 22/09/2026): chỉ RECEPTION/SALES bị chặn cột Lớp. */
    private boolean canAssignClassViaImport(User user) {
        return !user.getRoles().contains(UserRole.RECEPTION) && !user.getRoles().contains(UserRole.SALES);
    }

    /**
     * File goc + cot Ket qua/Ly do, to mau dong loi — user sua tai cho roi upload lai. Khong ghi DB.
     * Cung nguong quyen voi {@link #importStudents} (Dot F5) — day la buoc soat loi
     * TRUOC khi nhap that, khong tach rieng de tranh RECEPTION/SALES lach qua duong nay.
     */
    @Operation(summary = "Return the uploaded file annotated with per-row import result (no write)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PostMapping(value = "/import/annotated", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> annotatedImportFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String lang,
            @RequestParam(required = false) Integer branchId,
            @AuthenticationPrincipal User user) {
        byte[] body = studentImportService.buildAnnotatedFile(file, getAccessContext(user), lang, branchId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"moovpark-student-import-errors.xlsx\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }

    @Operation(summary = "Update student + parent info")
    @PutMapping("/{id}")
    public ResponseEntity<Void> updateStudent(
            @Valid @RequestBody StudentUpdateRequest request,
            @AuthenticationPrincipal User user) {
        studentService.updateStudent(request, getAccessContext(user));
        return ResponseEntity.ok().build();
    }

    /**
     * ROLE-AUDIT Đợt F5 (23/09/2026): đổi trạng thái gồm cả "No longer studying"
     * (cho thôi học) — trước đây RECEPTION/SALES gọi được y hệt CENTER/COMPLEX/
     * PARTNER/ACADEMIC, không có gì phân biệt. Hẹp lại theo quyết định nghiệp vụ
     * (i) của anh, khớp khuôn {@code ClassController} đã làm ở P0-13.
     */
    @Operation(summary = "Toggle student status")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @PatchMapping("/{id}/status")
    public ResponseEntity<Void> toggleStatus(
            @PathVariable Integer id,
            @RequestParam String status,
            @AuthenticationPrincipal User user) {
        studentService.toggleStatus(id, status, getAccessContext(user));
        return ResponseEntity.ok().build();
    }

    // bulk-assign xoá hẳn (ROLE-AUDIT P0-12, Đợt D, 22/09/2026) — 0 client.

    /**
     * ROLE-AUDIT Đợt F5 (23/09/2026): rút học viên khỏi lớp — cùng lý do với
     * {@link #toggleStatus}, hẹp lại theo quyết định nghiệp vụ (i) của anh.
     */
    @Operation(summary = "Withdraw student from classes")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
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
