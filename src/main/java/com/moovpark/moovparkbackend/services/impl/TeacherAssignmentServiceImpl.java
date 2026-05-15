package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.TeacherAssignmentResponses.*;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TeacherZoneAssignment;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import com.moovpark.moovparkbackend.services.TeacherAssignmentService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Impl phan cong Teacher <-> Zone.
 *
 * WHY @Transactional o class-level voi readOnly default=false?
 *   -> Majority methods la mutate (assign/unassign). Method read-only override
 *      bang @Transactional(readOnly = true) cho query optimization (Hibernate
 *      skip dirty checking).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class TeacherAssignmentServiceImpl implements TeacherAssignmentService {

    private final TeacherRepository teacherRepository;
    private final TeacherZoneAssignmentRepository assignmentRepository;
    private final PartnerRepository partnerRepository;

    @Override
    @Transactional(readOnly = true)
    public AssignableTeacherPage listAssignableTeachers(Integer zoneId, String search) {
        Partner zone = loadZone(zoneId);
        Integer rootTenantId = zone.getParentId();

        // 1) Load full pool cua root tenant
        List<Teacher> pool = teacherRepository.findByRootTenantId(rootTenantId);

        // 2) Filter theo search (case-insensitive contains)
        String needle = search == null ? "" : search.trim().toLowerCase();
        if (!needle.isEmpty()) {
            pool = pool.stream()
                    .filter(t -> containsIgnoreCase(t.getFullName(), needle)
                            || containsIgnoreCase(t.getEmail(), needle))
                    .toList();
        }

        // 3) Batch load existing assignments cho zone — tranh N+1
        List<Integer> teacherIds = pool.stream().map(Teacher::getId).toList();
        Map<Integer, TeacherZoneAssignment> assignmentByTeacher = teacherIds.isEmpty()
                ? Map.of()
                : assignmentRepository.findByZoneAndTeacherIds(zoneId, teacherIds)
                    .stream()
                    .collect(Collectors.toMap(TeacherZoneAssignment::getTeacherId, Function.identity()));

        // 4) Map to row
        List<AssignableTeacherRow> rows = pool.stream()
                .map(t -> toRow(t, assignmentByTeacher.get(t.getId())))
                .toList();

        long totalAssigned = assignmentRepository.countByZoneIdAndStatus(zoneId, AssignmentStatus.ACTIVE);
        long totalPool = teacherRepository.countByRootTenantId(rootTenantId);

        return new AssignableTeacherPage(rows, totalAssigned, totalPool);
    }

    @Override
    public AssignmentDetail assignTeacher(Integer zoneId, Integer teacherId, Integer assignedBy) {
        Partner zone = loadZone(zoneId);
        Teacher teacher = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new EntityNotFoundException("Teacher not found: " + teacherId));

        // INVARIANT check: teacher phai cung root voi zone
        if (!zone.getParentId().equals(teacher.getRootTenantId())) {
            throw new IllegalArgumentException(
                    "Teacher %d khong thuoc root tenant cua zone %d".formatted(teacherId, zoneId));
        }

        // Idempotent: neu da co record (INACTIVE) -> reactivate. Neu chua -> tao moi.
        TeacherZoneAssignment assignment = assignmentRepository
                .findByTeacherIdAndZoneId(teacherId, zoneId)
                .orElseGet(() -> TeacherZoneAssignment.builder()
                        .teacherId(teacherId)
                        .zoneId(zoneId)
                        .build());

        assignment.setStatus(AssignmentStatus.ACTIVE);
        assignment.setAssignedAt(LocalDateTime.now());
        assignment.setAssignedBy(assignedBy);
        assignment = assignmentRepository.save(assignment);

        return new AssignmentDetail(
                assignment.getId(),
                teacherId,
                zoneId,
                teacher.getFullName(),
                zone.getName(),
                assignment.getStatus(),
                assignment.getAssignedAt()
        );
    }

    @Override
    public void unassignTeacher(Integer zoneId, Integer teacherId) {
        // WHY soft-remove (set INACTIVE) thay vi delete?
        //   -> Giu lich su "teacher tung day o zone nay" cho audit + bao cao.
        //      Class da tao boi teacher nay van con tracking duoc.
        TeacherZoneAssignment assignment = assignmentRepository
                .findByTeacherIdAndZoneId(teacherId, zoneId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Assignment khong ton tai cho teacher=%d zone=%d".formatted(teacherId, zoneId)));

        assignment.setStatus(AssignmentStatus.INACTIVE);
        assignmentRepository.save(assignment);
    }

    // ===== Helpers =====

    private Partner loadZone(Integer zoneId) {
        Partner zone = partnerRepository.findById(zoneId)
                .orElseThrow(() -> new EntityNotFoundException("Zone not found: " + zoneId));
        if (zone.getParentId() == null) {
            throw new IllegalArgumentException(
                    "Partner %d khong phai zone (khong co parent)".formatted(zoneId));
        }
        return zone;
    }

    private AssignableTeacherRow toRow(Teacher t, TeacherZoneAssignment assignment) {
        boolean assigned = assignment != null && assignment.getStatus() == AssignmentStatus.ACTIVE;
        return new AssignableTeacherRow(
                t.getId(),
                t.getFullName(),
                t.getEmail(),
                t.getAvatar(),
                t.getAreaOfExpertise(),
                assigned,
                assignment != null ? assignment.getId() : null,
                assignment != null ? assignment.getStatus() : null,
                assignment != null ? assignment.getAssignedAt() : null
        );
    }

    private static boolean containsIgnoreCase(String haystack, String needleLower) {
        return haystack != null && haystack.toLowerCase().contains(needleLower);
    }
}
