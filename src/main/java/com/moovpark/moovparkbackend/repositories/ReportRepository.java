package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Report;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

    boolean existsByReportTemplateId(Integer reportTemplateId);

    List<Report> findByStudentId(Integer studentId);

    List<Report> findByTeacherId(Integer teacherId);

    List<Report> findByClassId(Integer classId);

    List<Report> findByRootTenantId(Integer rootTenantId);

    List<Report> findByStudentIdAndRootTenantId(Integer studentId, Integer rootTenantId);

    @Query("""
            SELECT r FROM Report r
            WHERE r.studentId = :studentId
              AND r.rootTenantId = :rootTenantId
              AND r.status = 'APPROVED'
            """)
    List<Report> findApprovedForGrowthProfile(
            @Param("studentId") Integer studentId,
            @Param("rootTenantId") Integer rootTenantId);

    @Query("""
            SELECT r FROM Report r JOIN r.classEntity c
            WHERE r.studentId = :studentId
              AND r.rootTenantId = :rootTenantId
              AND c.partnerId = :branchId
              AND r.status = 'APPROVED'
            """)
    List<Report> findApprovedForGrowthProfileInBranch(
            @Param("studentId") Integer studentId,
            @Param("rootTenantId") Integer rootTenantId,
            @Param("branchId") Integer branchId);

    @Query("""
            SELECT r FROM Report r JOIN r.classEntity c
            WHERE r.studentId IN :studentIds
              AND r.rootTenantId = :rootTenantId
              AND c.partnerId IN :partnerIds
              AND r.status = 'APPROVED'
            ORDER BY r.studentId ASC, r.sessionDate ASC, r.createdAt ASC
            """)
    List<Report> findChurnRiskEvidence(
            @Param("studentIds") List<Integer> studentIds,
            @Param("rootTenantId") Integer rootTenantId,
            @Param("partnerIds") List<Integer> partnerIds);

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
              AND r.status = 'APPROVED'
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

    // ==========================================================
    // PAGINATED LISTING — 2-query pattern (root scope)
    // ==========================================================

    /**
     * STEP 1: Page report IDs trong scope rootTenantId + optional search filter.
     *
     * WHY tach 2 query?
     *   → Pageable + JOIN FETCH trigger Hibernate in-memory pagination
     *     (load all + slice client-side, warning HHH000104). Step 1 chi lay id
     *     voi pagination DB-side; step 2 JOIN FETCH cho bounded id set.
     *
     * WHY search filter o student name + class name?
     *   → User landing page Reports thuong nho HS hoac ten lop, khong nho id.
     *     2 truong nay duoc index gian tiep qua FK + scope filter.
     */
    @Query("""
            SELECT r.id FROM Report r
            LEFT JOIN r.student s
            LEFT JOIN r.classEntity c
            WHERE r.rootTenantId = :rootTenantId
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(c.className) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageReportIds(
            @Param("rootTenantId") Integer rootTenantId,
            @Param("search") String search,
            Pageable pageable);

    // ──────────────── ZONE SCOPE (data isolation per partner) ────────────────
    // Report neo o root nhung suy zone qua class.partnerId. PARTNER (chi nhanh) chi
    // duoc thay report cua lop THUOC chinh minh — KHONG thay report partner anh em.

    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            JOIN r.classEntity c
            WHERE c.partnerId = :zoneId
            ORDER BY r.createdAt DESC
            """)
    List<Report> findWithDetailsByZone(@Param("zoneId") Integer zoneId);

    @Query("""
            SELECT r.id FROM Report r
            LEFT JOIN r.student s
            JOIN r.classEntity c
            WHERE c.partnerId = :zoneId
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(c.className) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageReportIdsByZone(
            @Param("zoneId") Integer zoneId,
            @Param("search") String search,
            Pageable pageable);

    /**
     * STEP 2: Load full details (student/teacher/class/program) cho id set.
     * WHY khong DISTINCT? @ManyToOne fetch khong tao cartesian (khac collection bag).
     */
    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.student
            LEFT JOIN FETCH r.teacher
            LEFT JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.program
            WHERE r.id IN :ids
            ORDER BY r.createdAt DESC
            """)
    List<Report> findWithDetailsByIdIn(@Param("ids") List<Integer> ids);
}
