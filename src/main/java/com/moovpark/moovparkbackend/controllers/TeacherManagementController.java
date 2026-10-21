package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CreateTeacherRequest;
import com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Teacher CRUD pool — pool thuoc ROOT (CENTER, COMPLEX) sau V20260514.
 *
 * Chi nhanh (PARTNER / staff gan chi nhanh) ghi duoc tu P4.8 khi root bat
 * MANAGE_TEACHERS — xem {@code writeScope}: tao moi tu gan vao chi nhanh, sua/khoa
 * chi giao vien day DUY NHAT o chi nhanh do. Moi GV / duyet don van chi root.
 *
 * WHY van mo cho RECEPTION/SALES/ACADEMIC?
 *   -> Staff cap root (user da confirm "1 reception o complex") can xem
 *      teacher info de scan MoovPass, lap lich, etc. Method-level guard se
 *      filter mutation endpoints sau neu can.
 */
@RestController
@RequestMapping("/api/partner/teachers")
@RequiredArgsConstructor
// Phân quyền gom về SecurityConfig (Endpoints.STAFF_OR_ADMIN_ROUTES).
@Tag(name = "Partner - Teachers", description = "Teacher CRUD pool (root; branches with MANAGE_TEACHERS)")
public class TeacherManagementController {

    private final TeacherManagementService teacherService;
    private final PartnerService partnerService;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;

    /** @deprecated Use {@link #pageTeachers}. */
    @Deprecated
    @Operation(summary = "List teachers (legacy unpaginated)")
    @GetMapping("/all")
    public ResponseEntity<List<TeacherSummary>> listTeachersLegacy(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(teacherService.listTeachers(getPartnerId(user)));
    }

    @Operation(summary = "Page teachers (center-aware + search)")
    @GetMapping
    public ResponseEntity<Page<TeacherSummary>> pageTeachers(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(defaultValue = "") String search) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(teacherService.pageTeachers(getPartnerId(user), search, pageable));
    }

    @Operation(summary = "Get teacher detail with certificates")
    @GetMapping("/{id}")
    public ResponseEntity<TeacherDetail> getTeacher(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(teacherService.getTeacher(id, getPartnerId(user)));
    }

    @Operation(summary = "Create teacher account (User + Teacher + Avatar + Certificate files)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','HR')")
    public ResponseEntity<Void> createTeacher(
            @Valid @RequestPart("teacher") CreateTeacherRequest request,
            @RequestPart(value = "avatarFile", required = false) MultipartFile avatarFile,
            @RequestPart(value = "certificateFiles", required = false) MultipartFile[] certificateFiles,
            @RequestParam(value = "certificateTitles", required = false) String[] certificateTitles,
            @AuthenticationPrincipal User user) {
        TeacherWriteScope scope = writeScope(user);
        if (scope.isBranch()) {
            teacherService.createTeacherForBranch(request, avatarFile, certificateFiles, certificateTitles,
                    scope.rootId(), scope.branchId(), user.getId());
        } else {
            teacherService.createTeacher(request, avatarFile, certificateFiles, certificateTitles, scope.rootId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Operation(summary = "Update teacher profile (append certificates, replace avatar)")
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','HR')")
    public ResponseEntity<Void> updateTeacher(
            @PathVariable Integer id,
            @Valid @RequestPart("teacher") com.moovpark.moovparkbackend.dto.request.UpdateTeacherRequest request,
            @RequestPart(value = "avatarFile", required = false) MultipartFile avatarFile,
            @RequestPart(value = "certificateFiles", required = false) MultipartFile[] certificateFiles,
            @RequestParam(value = "certificateTitles", required = false) String[] certificateTitles,
            @AuthenticationPrincipal User user) {
        teacherService.updateTeacher(id, request, avatarFile, certificateFiles, certificateTitles, scopedTeacherRoot(user, id));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Delete an individual certificate from a teacher")
    @DeleteMapping("/{id}/certificates/{certId}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','HR')")
    public ResponseEntity<Void> deleteCertificate(
            @PathVariable Integer id,
            @PathVariable Integer certId,
            @AuthenticationPrincipal User user) {
        teacherService.deleteCertificate(id, certId, scopedTeacherRoot(user, id));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Toggle teacher active/inactive (syncs User.isActive); "
            + "khoá kèm danh sách lịch tương lai còn gán cho GV để quản lý xếp người thay (P1-11)")
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','HR')")
    public ResponseEntity<ToggleTeacherStatusResult> toggleStatus(
            @PathVariable Integer id,
            @RequestParam boolean active,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(teacherService.toggleStatus(id, active, scopedTeacherRoot(user, id)));
    }

    @Operation(summary = "Toggle teacher visibility on public web (showOnWeb)")
    @PatchMapping("/{id}/show-on-web")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','HR')")
    public ResponseEntity<Void> toggleShowOnWeb(
            @PathVariable Integer id,
            @RequestParam boolean show,
            @AuthenticationPrincipal User user) {
        teacherService.toggleShowOnWeb(id, show, scopedTeacherRoot(user, id));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "List unassigned teachers available for invitation (Premium)")
    @GetMapping("/invitable")
    public ResponseEntity<List<InvitableTeacher>> listInvitableTeachers(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(teacherService.listInvitableTeachers(getPartnerId(user)));
    }

    @Operation(summary = "Send invitation to a teacher (Premium)")
    @PostMapping("/invitations/{teacherId}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','ACADEMIC','HR')")
    public ResponseEntity<Void> sendInvitation(
            @PathVariable Integer teacherId,
            @AuthenticationPrincipal User user) {
        teacherService.sendInvitation(teacherId, rootPoolId(user));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Operation(summary = "List teacher applications for this partner (Premium)")
    @GetMapping("/applications")
    public ResponseEntity<List<RequestSummary>> listApplications(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(teacherService.listApplications(getPartnerId(user)));
    }

    @Operation(summary = "Approve application â†’ assign teacher + auto-reject others")
    @PatchMapping("/applications/{id}/approve")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','ACADEMIC','HR')")
    public ResponseEntity<Void> approveApplication(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        teacherService.approveApplication(id, rootPoolId(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Reject application (cannot reject already approved)")
    @PatchMapping("/applications/{id}/reject")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','ACADEMIC','HR')")
    public ResponseEntity<Void> rejectApplication(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        teacherService.rejectApplication(id, rootPoolId(user));
        return ResponseEntity.ok().build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }

    /**
     * Phạm vi GHI hồ sơ giáo viên (docs/ROLE_FUNCTION_MAP.md §11.11, P4.8).
     *
     * <p>Pool vẫn nằm ở ROOT (L6). Người đứng ở chi nhánh (chủ chi nhánh, HR/học vụ chi nhánh)
     * ghi được khi root bật {@link DelegatedCapability#MANAGE_TEACHERS}: tạo mới thì hồ sơ vào pool
     * root và tự gán vào chi nhánh; sửa/khoá thì chỉ giáo viên dạy DUY NHẤT ở chi nhánh đó.</p>
     */
    private TeacherWriteScope writeScope(User user) {
        var ctx = callerContextService.resolve(user);
        if (ctx.isRootNode()) {
            return new TeacherWriteScope(ctx.partnerId(), null);
        }
        delegationGuard.assertDelegated(ctx.partnerId(), DelegatedCapability.MANAGE_TEACHERS);
        return new TeacherWriteScope(ctx.rootId(), ctx.partnerId());
    }

    /** Root id để truyền cho service, sau khi đã chặn chi nhánh sửa giáo viên dùng chung. */
    private Integer scopedTeacherRoot(User user, Integer teacherId) {
        TeacherWriteScope scope = writeScope(user);
        if (scope.isBranch()) {
            teacherService.assertManagedByBranch(teacherId, scope.rootId(), scope.branchId());
        }
        return scope.rootId();
    }

    private record TeacherWriteScope(Integer rootId, Integer branchId) {
        boolean isBranch() {
            return branchId != null;
        }
    }

    /**
     * L6 (docs/ROLE_FUNCTION_MAP.md §6): mời giáo viên và duyệt đơn ứng tuyển vẫn chỉ ở ROOT —
     * đó là quyết định nhận người vào pool của cả chuỗi, không phải việc của một chi nhánh.
     *
     * <p>Lịch sử lỗi L6: từng dùng node của người gọi làm pool — học vụ/HR gắn chi nhánh tạo
     * giáo viên thì {@code rootTenantId} = id CHI NHÁNH → giáo viên nằm ngoài pool root, và
     * chính người tạo cũng không thấy. {@link #writeScope} giữ đúng pool root cho chi nhánh.</p>
     */
    private Integer rootPoolId(User user) {
        var ctx = callerContextService.resolve(user);
        if (!ctx.isRootNode()) {
            throw new ForbiddenException(
                    "The teacher pool is managed at the center level. Branches assign teachers via Teacher Assignments.");
        }
        return ctx.partnerId();
    }

    // ──────────────────── System Admin Endpoints ────────────────────

    @Operation(summary = "System Admin: List all teachers across the entire system")
    @GetMapping("/admin/all")
    public ResponseEntity<List<TeacherSummary>> getSystemAllTeachers(
            @RequestParam(required = false) Integer partnerId) {
        return ResponseEntity.ok(teacherService.listSystemTeachers(partnerId));
    }

    @Operation(summary = "System Admin: Get teacher detail (ignore partner-scope)")
    @GetMapping("/admin/{id}")
    public ResponseEntity<TeacherDetail> getSystemTeacherDetail(@PathVariable Integer id) {
        return ResponseEntity.ok(teacherService.getSystemTeacherDetail(id));
    }
}
