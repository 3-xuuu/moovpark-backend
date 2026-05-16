package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * ReportRepository — sau V20260516 query theo rootTenantId thay vi partnerId.
 *
 * <p>WHY rename: report giờ anchor ở root tenant (Complex/Center). Caller
 * (controller) van truyen tham so ten "partnerId" cho wire-compat — value
 * thuc te = rootTenantId (theo JWT).</p>
 */
@Repository
public interface ReportRepository extends JpaRepository<Report, Integer> {

    List<Report> findByStudentId(Integer studentId);

    List<Report> findByTeacherId(Integer teacherId);

    List<Report> findByClassId(Integer classId);

    List<Report> findByRootTenantId(Integer rootTenantId);

    List<Report> findByStudentIdAndRootTenantId(Integer studentId, Integer rootTenantId);

    /**
     * WHY: Report list needs Student, Teacher, Class, Program names — single query prevents N+1.
     */
    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            WHERE r.rootTenantId = :rootTenantId
            ORDER BY r.createdAt DESC
            """)
    List<Report> findWithDetailsByRootTenantId(@Param("rootTenantId") Integer rootTenantId);

    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            WHERE r.id = :id
            """)
    Optional<Report> findWithDetailsById(@Param("id") Integer id);

    /**
     * [APP] Lấy report của nhiều student (cho Parent xem tất cả report của các con).
     * <p>WHY lọc thêm rootTenantId: tránh leak report cùng tên ở tenant khác.</p>
     */
    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            WHERE r.studentId IN :studentIds
              AND r.rootTenantId = :rootTenantId
            ORDER BY r.createdAt DESC
            """)
    List<Report> findWithDetailsByStudentIdInAndRootTenantId(
            @Param("studentIds") List<Integer> studentIds,
            @Param("rootTenantId") Integer rootTenantId);

    /**
     * [APP - Teacher] Lấy report do 1 teacher tạo + root tenant scope để tránh leak.
     */
    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            WHERE r.teacherId = :teacherId
              AND r.rootTenantId = :rootTenantId
            ORDER BY r.createdAt DESC
            """)
    List<Report> findWithDetailsByTeacherIdAndRootTenantId(
            @Param("teacherId") Integer teacherId,
            @Param("rootTenantId") Integer rootTenantId);
}
