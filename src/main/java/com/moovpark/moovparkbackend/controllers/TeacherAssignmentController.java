package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TeacherAssignmentResponses.AssignableTeacherPage;
import com.moovpark.moovparkbackend.dto.response.TeacherAssignmentResponses.AssignmentDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.TeacherAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@PreAuthorize("hasRole('PARTNER')")
@Tag(name = "Partner - Teacher Assignments", description = "Zone gan/bo gan teacher tu root pool")
public class TeacherAssignmentController {

    private final TeacherAssignmentService assignmentService;
    private final PartnerService partnerService;
    private final com.moovpark.moovparkbackend.repositories.TeacherRepository teacherRepository;

    @Operation(summary = "List teacher pool cua complex/center kem trang thai assignment cho zone")
    @GetMapping
    public ResponseEntity<AssignableTeacherPage> listAssignableTeachers(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "") String search) {
        Integer zoneId = resolveZoneId(user);
        return ResponseEntity.ok(assignmentService.listAssignableTeachers(zoneId, search));
    }

    @Operation(summary = "Gan teacher vao zone (idempotent — reactivate neu da INACTIVE)")
    @PostMapping("/{teacherId}")
    public ResponseEntity<AssignmentDetail> assignTeacher(
            @PathVariable Integer teacherId,
            @AuthenticationPrincipal User user) {
        Integer zoneId = resolveZoneId(user);
        return ResponseEntity.ok(assignmentService.assignTeacher(zoneId, teacherId, user.getId()));
    }

    @Operation(summary = "Bo gan teacher khoi zone (soft — set INACTIVE)")
    @DeleteMapping("/{teacherId}")
    public ResponseEntity<Void> unassignTeacher(
            @PathVariable Integer teacherId,
            @AuthenticationPrincipal User user) {
        Integer zoneId = resolveZoneId(user);
        assignmentService.unassignTeacher(zoneId, teacherId);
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
            listActiveTeachersForZone(@AuthenticationPrincipal User user) {
        Integer zoneId = resolveZoneId(user);
        var teachers = teacherRepository.findAssignedToZone(zoneId);
        var result = teachers.stream()
                .map(t -> new com.moovpark.moovparkbackend.dto.response.TeacherManagementResponses.TeacherDropdown(
                        t.getId(), t.getFullName()))
                .toList();
        return ResponseEntity.ok(result);
    }

    /**
     * Lay zoneId tu user context — dong pattern voi ClassController/etc.
     * WHY: user PARTNER role -> partner record cua ho LA zone (PartnerType=PARTNER,
     * parent=COMPLEX/CENTER). findByUserId tra ve chinh xac id zone do.
     */
    private Integer resolveZoneId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
