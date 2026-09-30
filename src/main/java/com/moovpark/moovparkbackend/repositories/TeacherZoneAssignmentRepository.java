package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TeacherZoneAssignment;
import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository cho junction Teacher <-> Zone.
 *
 * WHY tach repo rieng?
 * -> Junction co lifecycle doc lap (admin co the bulk-assign/un-assign nhieu
 *    teacher cho 1 zone). Tach repo cho phep query rieng le, khong phai luc
 *    nao cung load qua Teacher.zoneAssignments.
 */
@Repository
public interface TeacherZoneAssignmentRepository
        extends JpaRepository<TeacherZoneAssignment, Integer> {

    /** Lay tat ca teacher dang ACTIVE o 1 zone (cho /admin/teacher-assignments). */
    @Query("""
            SELECT tza FROM TeacherZoneAssignment tza
            WHERE tza.zoneId = :zoneId AND tza.status = :status
            """)
    List<TeacherZoneAssignment> findByZoneIdAndStatus(
            @Param("zoneId") Integer zoneId,
            @Param("status") AssignmentStatus status);

    /** Phân công theo trạng thái ở nhiều node một lúc — bảng lương root tìm giáo viên chỉ dạy cho đối tác (P4.3). */
    List<TeacherZoneAssignment> findByZoneIdInAndStatus(java.util.Collection<Integer> zoneIds, AssignmentStatus status);

    /** Check da gan teacher vao zone chua (active hay inactive). */
    Optional<TeacherZoneAssignment> findByTeacherIdAndZoneId(Integer teacherId, Integer zoneId);

    /** Tat ca zone ma 1 teacher dang day (cho profile teacher). */
    List<TeacherZoneAssignment> findByTeacherId(Integer teacherId);

    /**
     * Zone ids (theo status) ma 1 teacher dang duoc phan cong day.
     *
     * <p>WHY projection {@code zoneId} thay vi entity: caller (TemplateScopeResolver)
     * chi can TAP id de build scope template — tranh hydrate ca junction row +
     * tranh N+1. La nguon chan ly cho "teacher duoc thay mau cua zone nao".</p>
     */
    @Query("""
            SELECT tza.zoneId FROM TeacherZoneAssignment tza
            WHERE tza.teacherId = :teacherId AND tza.status = :status
            """)
    List<Integer> findActiveZoneIds(@Param("teacherId") Integer teacherId,
                                    @Param("status") AssignmentStatus status);

    /**
     * Toggle bulk: lay assignments cua nhieu teacher trong 1 zone — dung khi
     * render UI list "teacher trong complex" + cot "assigned to this zone?".
     */
    @Query("""
            SELECT tza FROM TeacherZoneAssignment tza
            WHERE tza.zoneId = :zoneId AND tza.teacherId IN :teacherIds
            """)
    List<TeacherZoneAssignment> findByZoneAndTeacherIds(
            @Param("zoneId") Integer zoneId,
            @Param("teacherIds") List<Integer> teacherIds);

    long countByZoneIdAndStatus(Integer zoneId, AssignmentStatus status);
}
