package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.StudentGuardian;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.GuardianAccessService;
import com.moovpark.moovparkbackend.services.GuardianAccessService.Grant;
import com.moovpark.moovparkbackend.services.StudentScopeGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Người giám hộ phụ của học viên (A9-02/C5). Người giám hộ chính (phụ huynh gắn với học viên) thêm / sửa quyền / bỏ người khác; nhân
 * viên có thêm quyền đặt hạn chế pháp lý ({@code restricted}) cho một bên, ví dụ khi có quyết định của toà.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Student guardians", description = "Secondary guardians with their own parent accounts and permissions")
public class StudentGuardianController {

    private static final String STAFF = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')";
    private static final String STAFF_BASE = "/api/partner/enrollments/students/{studentId}/guardians";
    private static final String APP_BASE = "/api/app/students/{studentId}/guardians";

    private final GuardianAccessService guardians;
    private final AppIdentityGuard identityGuard;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;
    private final StudentScopeGuard studentScopeGuard;
    private final ParentRepository parentRepository;

    /** Thêm bằng SĐT hoặc email của tài khoản phụ huynh đã có trong trung tâm. */
    public record AddRequest(String phone, String email, String relationship, Boolean canView, Boolean canReceiveNotices,
                             Boolean canPay, Boolean canPickup, Boolean restricted, String restrictionNote) {
        Grant grant() {
            return new Grant(relationship, canView, canReceiveNotices, canPay, canPickup, restricted, restrictionNote);
        }
    }

    public record UpdateRequest(String relationship, Boolean canView, Boolean canReceiveNotices, Boolean canPay,
                                Boolean canPickup, Boolean restricted, String restrictionNote) {
        Grant grant() {
            return new Grant(relationship, canView, canReceiveNotices, canPay, canPickup, restricted, restrictionNote);
        }
    }

    public record GuardianDto(Integer parentId, String name, String relationship, boolean canView, boolean canReceiveNotices,
                              boolean canPay, boolean canPickup, boolean restricted, String restrictionNote) {}

    // ───────────────────────────── phụ huynh (người chính) ─────────────────────────────

    @Operation(summary = "Primary guardian lists the other guardians of the child")
    @GetMapping(APP_BASE)
    @PreAuthorize("hasRole('PARENT')")
    public List<GuardianDto> parentList(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        requirePrimary(user, studentId);
        return dtos(studentId, false);
    }

    @Operation(summary = "Primary guardian adds another guardian (default: view and notices only)")
    @PostMapping(APP_BASE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PARENT')")
    public GuardianDto parentAdd(@PathVariable Integer studentId, @RequestBody AddRequest request, @AuthenticationPrincipal User user) {
        requirePrimary(user, studentId);
        // Hạn chế pháp lý chỉ nhân viên đặt được.
        AddRequest safe = new AddRequest(request.phone(), request.email(), request.relationship(), request.canView(),
                request.canReceiveNotices(), request.canPay(), request.canPickup(), null, null);
        return dto(guardians.add(studentId, safe.phone(), safe.email(), safe.grant(), user.getId()));
    }

    @Operation(summary = "Primary guardian changes what another guardian may do")
    @PutMapping(APP_BASE + "/{guardianParentId}")
    @PreAuthorize("hasRole('PARENT')")
    public GuardianDto parentUpdate(@PathVariable Integer studentId, @PathVariable Integer guardianParentId,
                                    @RequestBody UpdateRequest request, @AuthenticationPrincipal User user) {
        requirePrimary(user, studentId);
        keepStaffOnlyFlags(studentId, guardianParentId);
        UpdateRequest safe = new UpdateRequest(request.relationship(), request.canView(), request.canReceiveNotices(),
                request.canPay(), request.canPickup(), null, null);
        return dto(guardians.update(studentId, guardianParentId, safe.grant()));
    }

    @Operation(summary = "Primary guardian removes another guardian")
    @DeleteMapping(APP_BASE + "/{guardianParentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('PARENT')")
    public void parentRemove(@PathVariable Integer studentId, @PathVariable Integer guardianParentId,
                             @AuthenticationPrincipal User user) {
        requirePrimary(user, studentId);
        keepStaffOnlyFlags(studentId, guardianParentId);
        guardians.remove(studentId, guardianParentId);
    }

    // ───────────────────────────── nhân viên ─────────────────────────────

    @Operation(summary = "Staff lists the guardians of a student of the school")
    @GetMapping(STAFF_BASE)
    @PreAuthorize(STAFF)
    public List<GuardianDto> staffList(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return dtos(studentId, true);
    }

    @Operation(summary = "Staff adds a guardian (can also set a legal restriction)")
    @PostMapping(STAFF_BASE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(STAFF)
    public GuardianDto staffAdd(@PathVariable Integer studentId, @RequestBody AddRequest request, @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return dto(guardians.add(studentId, request.phone(), request.email(), request.grant(), user.getId()));
    }

    @Operation(summary = "Staff changes a guardian's permissions or legal restriction")
    @PutMapping(STAFF_BASE + "/{guardianParentId}")
    @PreAuthorize(STAFF)
    public GuardianDto staffUpdate(@PathVariable Integer studentId, @PathVariable Integer guardianParentId,
                                   @RequestBody UpdateRequest request, @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        return dto(guardians.update(studentId, guardianParentId, request.grant()));
    }

    @Operation(summary = "Staff removes a guardian")
    @DeleteMapping(STAFF_BASE + "/{guardianParentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(STAFF)
    public void staffRemove(@PathVariable Integer studentId, @PathVariable Integer guardianParentId,
                            @AuthenticationPrincipal User user) {
        scoped(user, studentId);
        guardians.remove(studentId, guardianParentId);
    }

    // ───────────────────────────── helpers ─────────────────────────────

    /** Chỉ người giám hộ CHÍNH (phụ huynh gắn với học viên) quản lý được người khác. */
    private void requirePrimary(User user, Integer studentId) {
        Parent parent = identityGuard.requireParent(user, null);
        var student = identityGuard.requireChild(parent, studentId);
        if (!parent.getId().equals(student.getParentId())) {
            throw new ForbiddenException("Only the primary guardian can manage other guardians.");
        }
    }

    /** Người chính không được gỡ hạn chế pháp lý do nhân viên đặt, hay sửa/xoá dòng đó. */
    private void keepStaffOnlyFlags(Integer studentId, Integer guardianParentId) {
        guardians.list(studentId).stream().filter(g -> g.getParentId().equals(guardianParentId) && g.isRestricted())
                .findAny().ifPresent(g -> {
                    throw new ForbiddenException("This guardian is under a restriction set by the school; contact the center.");
                });
    }

    private void scoped(User user, Integer studentId) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer branchId = ctx.isRootNode() ? null : ctx.partnerId();
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_STUDENTS);
        studentScopeGuard.assertInScope(studentId, ctx.rootId(), branchId);
    }

    private List<GuardianDto> dtos(Integer studentId, boolean staff) {
        return guardians.list(studentId).stream().map(this::dto).toList();
    }

    private GuardianDto dto(StudentGuardian g) {
        String name = parentRepository.findById(g.getParentId()).map(Parent::getFullName).orElse(null);
        return new GuardianDto(g.getParentId(), name, g.getRelationship(), g.isCanView(), g.isCanReceiveNotices(),
                g.isCanPay(), g.isCanPickup(), g.isRestricted(), g.getRestrictionNote());
    }
}
