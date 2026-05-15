package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TeacherAssignmentResponses.AssignableTeacherPage;
import com.moovpark.moovparkbackend.dto.response.TeacherAssignmentResponses.AssignmentDetail;

/**
 * Service quan ly phan cong Teacher (pool tai root) vao Zone (partner leaf).
 *
 * RESPONSIBILITIES:
 *   - List pool teacher cua complex/center kem trang thai assignment cho zone hien tai.
 *   - Toggle assign/unassign (ACTIVE <-> INACTIVE) — KHONG xoa de giu audit.
 *
 * INVARIANT:
 *   - teacher.rootTenantId == zone.parentId. Service validate truoc khi mutate.
 *   - 1 teacher chi co toi da 1 record per zone (UNIQUE constraint o DB).
 */
public interface TeacherAssignmentService {

    /**
     * Liet ke teacher trong pool root cua zone, kem trang thai assignment.
     *
     * @param zoneId   id cua zone (partner leaf) — derive tu user context
     * @param search   filter theo fullName/email (empty = all)
     */
    AssignableTeacherPage listAssignableTeachers(Integer zoneId, String search);

    /**
     * Gan teacher vao zone (idempotent — neu da co INACTIVE thi reactivate).
     *
     * @throws IllegalArgumentException neu teacher khac root tenant cua zone.
     */
    AssignmentDetail assignTeacher(Integer zoneId, Integer teacherId, Integer assignedBy);

    /**
     * Bo gan (set INACTIVE) — KHONG xoa de giu lich su.
     * WHY soft-remove? Audit + cho phep re-activate khi can.
     */
    void unassignTeacher(Integer zoneId, Integer teacherId);
}
