package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TeacherAssignmentResponses.AssignableTeacherPage;
import com.moovpark.moovparkbackend.dto.response.TeacherAssignmentResponses.AssignmentDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TeacherAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller cho luong "Zone admin gan teacher tu pool cua complex/center vao zone".
 *
 * SCOPE:
 *   - PARTNER role: chi thao tac trong zone cua minh (zoneId = getPartnerId(user)).
 *   - CENTER/COMPLEX role: KHONG goi endpoint nay — ho dung /api/partner/teachers
 *     truc tiep de CRUD pool. Neu can thay overview "zone X co teacher nao",
 *     se them endpoint rieng o root.
 *
 * WHY tach controller rieng?
 *   - URL semantic: /teacher-assignments khac han /teachers (CRUD pool).
 *   - PreAuthorize roles khac: chi PARTNER duoc assign, RECEPTION/SALES read-only
 *     (neu can mo rong sau).
 */
@RestController
@RequestMapping("/api/partner/teacher-assignments")
@RequiredArgsConstructor
// WHY +ACADEMIC: học vụ (academic) của 1 chi nhánh được phép gán giáo viên từ pool
//   complex vào chi nhánh mình (nghiệp vụ học vụ core). resolveZoneId xử lý cả staff.
// Phân quyền gom về SecurityConfig (Endpoints.PARTNER_ACADEMIC_ROUTES).
@Tag(name = "Partner - Teacher Assignments", description = "Zone gan/bo gan teacher tu root pool")
public class TeacherAssignmentController {

    private final TeacherAssignmentService assignmentService;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.TeacherRepository teacherRepository;
    private final CallerContextService callerContextService;

    @Operation(summary = "List teacher pool cua complex/center kem trang thai assignment cho zone")
    @GetMapping
    public ResponseEntity<AssignableTeacherPage> listAssignableTeachers(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) Integer zoneId) {
        Integer resolved = resolveZoneId(user, zoneId);
        return ResponseEntity.ok(assignmentService.listAssignableTeachers(resolved, search));
    }

    @Operation(summary = "Gan teacher vao zone (idempotent — reactivate neu da INACTIVE)")
    @PostMapping("/{teacherId}")
    public ResponseEntity<AssignmentDetail> assignTeacher(
            @PathVariable Integer teacherId,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        Integer resolved = resolveZoneId(user, zoneId);
        return ResponseEntity.ok(assignmentService.assignTeacher(resolved, teacherId, user.getId()));
    }

    @Operation(summary = "Bo gan teacher khoi zone (soft — set INACTIVE)")
    @DeleteMapping("/{teacherId}")
    public ResponseEntity<Void> unassignTeacher(
            @PathVariable Integer teacherId,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer zoneId) {
        Integer resolved = resolveZoneId(user, zoneId);
        assignmentService.unassignTeacher(resolved, teacherId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Lightweight list teacher ACTIVE assigned vao zone — chuyen dung cho
     * Class form dropdown.
     *
     * WHY tach endpoint rieng (khong tai dung GET /)?
     *   -> Form dropdown chi can {id, fullName}, KHONG can pool toan complex +
     *      kem trang thai. Payload nho hon ~10x cho UX nhanh.
     *   -> Cache duoc o client cho cac form open lien tiep trong cung 1 zone.
     */
    @Operation(summary = "Teacher dropdown cho Class form — chi ACTIVE-assigned o zone")
    @GetMapping("/active")
    public ResponseEntity<java.util.List<com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.TeacherDropdown>>
            listActiveTeachersForZone(
                    @AuthenticationPrincipal User user,
                    @RequestParam(required = false) Integer zoneId) {
        Integer resolved = resolveZoneId(user, zoneId);
        var teachers = teacherRepository.findAssignedToZone(resolved);
        var result = teachers.stream()
                .map(t -> new com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.TeacherDropdown(
                        t.getId(), t.getFullName()))
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * Resolve zone DICH cho thao tac assign — phan biet 2 loai caller:
     *
     *   1. PARTNER (zone leaf): partner record cua ho LA zone (parentId != null).
     *      BO QUA requestedZoneId — zone cua ho la co dinh, khong duoc tro toi zone khac.
     *
     *   2. ROOT caller (CENTER/COMPLEX root, hoac ACADEMIC toan chuoi):
     *      KHONG co 1 zone co dinh → BAT BUOC chi dinh requestedZoneId (chon o header
     *      zone-selector). Validate zone do la CON TRUC TIEP cua root tenant cua caller
     *      → chong IDOR (academic chuoi A khong gan duoc vao zone cua chuoi B).
     *
     * WHY khong dung loadZone cu (parentId != null) cho root caller?
     *   -> Chi check "la zone" chua du; phai check "thuoc dung root cua caller".
     *
     * ROLE-AUDIT P1-3: thay 2 lan tu tra partnerRepository/staffRepository.findByUserId
     * bang CallerContextService.resolve() — chinh no da lam DUNG cung logic nay ben
     * trong (tenantContext(): node = staff.getPartnerId() hoac partner so huu, isRootNode
     * = node.getParentId() == null) cho CA partner-owner LAN staff, khong can phan biet
     * 2 nhanh rieng nua. Hanh vi giu nguyen — xem TeacherAssignmentZoneResolutionIT
     * (viet TRUOC refactor, xac nhan xanh voi code goc, van xanh sau refactor).
     */
    private Integer resolveZoneId(User user, Integer requestedZoneId) {
        var ctx = callerContextService.resolve(user);
        if (!ctx.persona().isTenant()) {
            throw new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException(
                    "No zone context for user " + user.getId());
        }
        // Zone leaf (PARTNER so huu hoac staff uy quyen 1 chi nhanh): chinh ho la zone
        //   → bo qua param.
        if (!ctx.isRootNode()) return ctx.partnerId();
        // Root tenant (CENTER/COMPLEX so huu, hoac academic toan chuoi): phai chon zone con.
        return requireZoneOfRoot(requestedZoneId, ctx.partnerId());
    }

    /** Bat buoc chon zone + validate la con truc tiep cua root → tra ve zoneId hop le. */
    private Integer requireZoneOfRoot(Integer zoneId, Integer rootId) {
        if (zoneId == null) {
            throw new IllegalArgumentException("Vui long chon chi nhanh truoc khi gan giao vien.");
        }
        if (!partnerRepository.existsByIdAndParentId(zoneId, rootId)) {
            throw new IllegalArgumentException("Chi nhanh khong hop le hoac khong thuoc trung tam cua ban.");
        }
        return zoneId;
    }
}
