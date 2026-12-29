package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Student;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * StudentRepository — scope theo root_tenant_id + enrollment qua StudentClass.
 *
 * MENTAL MODEL:
 *   - Pool view (root admin):  findByRootTenantId(rootId)
 *   - Zone view  (zone admin): findEnrolledInZone(zoneId) — via class enrollment
 *
 * KHONG con query theo partnerId — column da bi drop o V20260514_01.
 */
@Repository
public interface StudentRepository extends JpaRepository<Student, Integer> {

    List<Student> findByParentId(Integer parentId);

    /** Bản batch của {@link #findByParentId}. */
    List<Student> findByParentIdIn(java.util.Collection<Integer> parentIds);

    /** Phụ huynh có con ở một trong các trạng thái này không — cổng đăng nhập app. */
    boolean existsByParentIdAndStatusIn(Integer parentId, java.util.Collection<String> statuses);

    /**
     * Phụ huynh cũ còn lý do vào app: con đã được chốt kết quả cuối khoá (xem kết quả, chứng chỉ, học bạ), đang có đề nghị tái tục
     * còn hiệu lực, đang bảo lưu (còn chỗ quay lại), hoặc vừa rút lớp / bị huỷ lớp và được cộng tín dụng vào ví từ {@code since}
     * (phải vào được app để dùng tín dụng; lần rút mới ghi TUITION_CREDIT, WALLET_CREDIT là dòng cũ). Trạng thái học viên giờ tự suy từ ghi danh nên con rút lớp thành "đã nghỉ" ngay;
     * con nghỉ không tín dụng, chưa có một trong các thứ trên, vẫn bị chặn.
     */
    @org.springframework.data.jpa.repository.Query("""
            SELECT COUNT(s) > 0 FROM Student s WHERE s.parentId = :parentId AND (
              EXISTS (SELECT 1 FROM StudentClass sc WHERE sc.studentId = s.id AND sc.completionResult IS NOT NULL)
              OR EXISTS (SELECT 1 FROM StudentClass sc WHERE sc.studentId = s.id
                         AND sc.status = com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.FROZEN)
              OR EXISTS (SELECT 1 FROM EnrollmentExit e WHERE e.studentId = s.id
                         AND e.outcome IN (com.moovpark.moovparkbackend.models.enums.ExitOutcome.WALLET_CREDIT,
                                           com.moovpark.moovparkbackend.models.enums.ExitOutcome.TUITION_CREDIT)
                         AND e.createdAt > :since)
              OR EXISTS (SELECT 1 FROM RenewalOffer o WHERE o.studentId = s.id
                         AND o.status = com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus.OFFERED
                         AND o.priorityHoldUntil > :now))
            """)
    boolean existsFormerStudentWithAccess(@org.springframework.data.repository.query.Param("parentId") Integer parentId,
                                          @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,
                                          @org.springframework.data.repository.query.Param("since") java.time.LocalDateTime since);

    List<Student> findByParentIdAndStatus(Integer parentId, String status);

    // =========================================================================
    // ROOT-TENANT POOL QUERIES — primary scope
    // =========================================================================

    /** Pool student cua 1 root tenant — dung cho /admin/students (root view). */
    List<Student> findByRootTenantId(Integer rootTenantId);

    List<Student> findByRootTenantIdAndDateOfBirth(Integer rootTenantId, java.time.LocalDate dateOfBirth);

    List<Student> findByRootTenantIdAndStatus(Integer rootTenantId, String status);

    /**
     * Pool HS mà 1 ZONE được phép ĐĂNG KÝ (privacy-first, branch delegation P5).
     *
     * WHY khac findInZoneScope?
     *   -> findInZoneScope = "nhà + khách (đã enroll)" cho trang quản lý HS.
     *      Form đăng ký MỚI cần "ai tôi được phép enroll" = HS nhà (branch_id=zone)
     *      + HS cấp chuỗi (branch_id IS NULL, root tạo để dùng chung / học chéo).
     *      KHÔNG lộ HS "nhà" của zone anh em → đúng yêu cầu cô lập.
     *   -> Muốn 1 HS học chéo nhiều zone: root để branch_id = NULL (cấp chuỗi).
     */
    @Query("""
            SELECT s FROM Student s
            WHERE s.rootTenantId = :rootTenantId
              AND (s.branchId = :zoneId OR s.branchId IS NULL)
            """)
    List<Student> findRegistrableInZone(@Param("rootTenantId") Integer rootTenantId,
                                        @Param("zoneId") Integer zoneId);

    /** Ownership check trong service guard. */
    Optional<Student> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    long countByRootTenantId(Integer rootTenantId);

    /** Bản batch của {@link #countByRootTenantId}: [rootTenantId, count]. */
    @Query("SELECT s.rootTenantId, COUNT(s) FROM Student s WHERE s.rootTenantId IN :ids GROUP BY s.rootTenantId")
    List<Object[]> countGroupedByRootTenantIdIn(@Param("ids") java.util.Collection<Integer> ids);

    /** Đếm HS theo status — quota HS chỉ tính 'Currently studying'. */
    long countByRootTenantIdAndStatus(Integer rootTenantId, String status);

    /**
     * Count thuan cho nhieu root tenant — dung o Center dashboard KPI.
     * WHY: thay {@code findByRootTenantIdIn(...).size()} (load het entity chi de
     * dem) bang COUNT o DB.
     */
    long countByRootTenantIdIn(List<Integer> rootTenantIds);

    List<Student> findByRootTenantIdIn(List<Integer> rootTenantIds);

    /**
     * Student dang enroll vao bat ky class nao thuoc zone — /admin/students (zone view).
     * WHY khong join via root_tenant_id? Zone admin chi quan tam HS dang HOC o zone
     * minh (enrolled), khong phai toan bo pool root.
     *
     * WHY IN-subquery thay vi JOIN FETCH thang voi WHERE c.partnerId = :zoneId?
     *   → JOIN FETCH + filter cung clause se chi load nhung studentClass thoa filter
     *     (HS co the enroll class o zone khac → mat data). Tach 2-tang:
     *     (1) subquery tim s.id thoa zone filter,
     *     (2) outer query JOIN FETCH FULL collection theo IN.
     *     Behavior y het ban cu (load FULL associations), giam N+1 khi caller
     *     map sang summary chua parent/class info.
     */
    @Query("""
            SELECT DISTINCT s FROM Student s
            LEFT JOIN FETCH s.parent
            LEFT JOIN FETCH s.studentClasses sc
            LEFT JOIN FETCH sc.classEntity
            WHERE s.id IN (
                SELECT DISTINCT s2.id FROM Student s2
                JOIN s2.studentClasses sc2
                JOIN sc2.classEntity c2
                WHERE c2.partnerId = :zoneId
            )
            """)
    List<Student> findEnrolledInZone(@Param("zoneId") Integer zoneId);

    // =========================================================================
    // ZONE SCOPE (Phase 5) — HS "nhà" của zone (branch_id) HOẶC khách (enrolled).
    // WHY tach khoi findEnrolledInZone: findEnrolledInZone (enrolled-only) van duoc
    //   MoovPass P3 dung lam pool cap pass; zone admin view can "nha + khach".
    // =========================================================================

    @Query("""
            SELECT DISTINCT s FROM Student s
            LEFT JOIN FETCH s.parent
            LEFT JOIN FETCH s.studentClasses sc
            LEFT JOIN FETCH sc.classEntity
            WHERE s.branchId = :zoneId
               OR s.id IN (
                   SELECT DISTINCT s2.id FROM Student s2
                   JOIN s2.studentClasses sc2
                   JOIN sc2.classEntity c2
                   WHERE c2.partnerId = :zoneId
               )
            """)
    List<Student> findInZoneScope(@Param("zoneId") Integer zoneId);

    /** Page IDs trong zone scope (nhà + khách) + search — mirror pageStudentIdsInZone. */
    @Query("""
            SELECT DISTINCT s.id FROM Student s
            LEFT JOIN s.parent p
            WHERE (s.branchId = :zoneId
                   OR s.id IN (
                       SELECT DISTINCT s2.id FROM Student s2
                       JOIN s2.studentClasses sc2
                       JOIN sc2.classEntity c2
                       WHERE c2.partnerId = :zoneId))
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(p.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   (:phoneHash <> '' AND p.phoneHash = :phoneHash) OR
                   (:phoneTail <> '' AND p.phoneTail LIKE CONCAT('%', :phoneTail)))
            """)
    Page<Integer> pageStudentIdsInZoneScope(@Param("zoneId") Integer zoneId,
                                            @Param("search") String search,
            @Param("phoneHash") String phoneHash,
            @Param("phoneTail") String phoneTail,
                                            Pageable pageable);

    /** READ detail trong zone scope (nhà + khách) — zone xem được HS đang ở zone. */
    @Query("""
            SELECT DISTINCT s FROM Student s
            LEFT JOIN FETCH s.parent
            LEFT JOIN FETCH s.studentClasses sc
            LEFT JOIN FETCH sc.classEntity
            WHERE s.id = :id
              AND (s.branchId = :zoneId
                   OR s.id IN (
                       SELECT DISTINCT s2.id FROM Student s2
                       JOIN s2.studentClasses sc2
                       JOIN sc2.classEntity c2
                       WHERE c2.partnerId = :zoneId))
            """)
    Optional<Student> findByIdInZoneScope(@Param("id") Integer id, @Param("zoneId") Integer zoneId);

    /** WRITE guard: zone chỉ sửa được HS "nhà" của mình (branch_id = zone), KHÔNG sửa khách. */
    Optional<Student> findByIdAndBranchId(Integer id, Integer branchId);

    /**
     * Active students enrolled vao set class — dung cho roll-call / attendance.
     * WHY giu API nay? Class-level operations can biet HS active trong class set,
     * khong lien quan scope tenant.
     */
    @Query("""
            SELECT s FROM Student s
            LEFT JOIN FETCH s.studentClasses sc
            WHERE s.status != 'No longer studying'
              AND s.rootTenantId = :rootTenantId
              AND sc.classEntity.id IN :classIds
            """)
    List<Student> findActiveByRootTenantAndClassIds(
            @Param("rootTenantId") Integer rootTenantId,
            @Param("classIds") List<Integer> classIds);

    @Query("""
            SELECT DISTINCT s.parentId FROM Student s
            WHERE s.id IN :studentIds
              AND s.rootTenantId = :rootTenantId
              AND s.parentId IS NOT NULL
            """)
    List<Integer> findParentIdsByStudentIdsAndRootTenantId(
            @Param("studentIds") List<Integer> studentIds,
            @Param("rootTenantId") Integer rootTenantId);

    /**
     * Parent ids theo studentIds — KHÔNG lọc tenant. Dùng làm fallback khi caller
     * truyền partnerId không khớp student.rootTenantId (vd live-announce gửi
     * class.partnerId của lớp thuộc zone). studentIds vốn đã lấy từ ĐÚNG 1 class
     * nên scope vẫn an toàn, không leak chéo tenant.
     */
    @Query("""
            SELECT DISTINCT s.parentId FROM Student s
            WHERE s.id IN :studentIds
              AND s.parentId IS NOT NULL
            """)
    List<Integer> findParentIdsByStudentIds(@Param("studentIds") List<Integer> studentIds);

    /**
     * Phụ huynh của MỘT chi nhánh — người nhận thông báo "cả chi nhánh" (P4.9): con có
     * chi nhánh nhà là {@code zoneId}, hoặc đang học (chưa rút) một lớp của chi nhánh đó.
     * Cùng định nghĩa "học viên của chi nhánh" với {@link #findInZoneScope}.
     */
    @Query("""
            SELECT DISTINCT s.parentId FROM Student s
            WHERE s.parentId IS NOT NULL
              AND (s.branchId = :zoneId OR s.id IN (
                    SELECT sc.studentId FROM StudentClass sc
                    WHERE sc.isWithdrawn = false AND sc.classEntity.partnerId = :zoneId))
            """)
    List<Integer> findParentIdsInZone(@Param("zoneId") Integer zoneId);

    /** WHY: Student list needs parent + class info — single query prevents N+1. */
    @Query("""
            SELECT s FROM Student s
            LEFT JOIN FETCH s.parent
            LEFT JOIN FETCH s.studentClasses sc
            LEFT JOIN FETCH sc.classEntity
            WHERE s.rootTenantId = :rootTenantId
            ORDER BY s.fullName ASC
            """)
    List<Student> findWithDetailsByRootTenantId(@Param("rootTenantId") Integer rootTenantId);

    // ==========================================================
    // PAGINATED LISTING — 2-query pattern (root scope)
    // ==========================================================

    /**
     * STEP 1: Page student IDs trong scope root tenant + search.
     *
     * WHY tach 2 query?
     *   -> Pageable + JOIN FETCH se trigger Hibernate in-memory pagination
     *      (load all + slice). Step 1 chi lay id voi pagination DB-side; step 2
     *      JOIN FETCH cho id set bounded.
     */
    @Query("""
            SELECT s.id FROM Student s
            LEFT JOIN s.parent p
            WHERE s.rootTenantId = :rootTenantId
              AND (:branchId IS NULL OR s.branchId = :branchId)
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(p.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   (:phoneHash <> '' AND p.phoneHash = :phoneHash) OR
                   (:phoneTail <> '' AND p.phoneTail LIKE CONCAT('%', :phoneTail)))
            """)
    Page<Integer> pageStudentIds(
            @Param("rootTenantId") Integer rootTenantId,
            @Param("search") String search,
            @Param("branchId") Integer branchId,
            @Param("phoneHash") String phoneHash,
            @Param("phoneTail") String phoneTail,
            Pageable pageable);

    /**
     * STEP 1b: Page student IDs filter theo zone (enrollment-based).
     * WHY tach query rieng? Zone view dung JOIN qua enrollment, KHAC pattern root view.
     */
    @Query("""
            SELECT DISTINCT s.id FROM Student s
            LEFT JOIN s.parent p
            JOIN s.studentClasses sc
            JOIN sc.classEntity c
            WHERE c.partnerId = :zoneId
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(p.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   (:phoneHash <> '' AND p.phoneHash = :phoneHash) OR
                   (:phoneTail <> '' AND p.phoneTail LIKE CONCAT('%', :phoneTail)))
            """)
    Page<Integer> pageStudentIdsInZone(
            @Param("zoneId") Integer zoneId,
            @Param("search") String search,
            @Param("phoneHash") String phoneHash,
            @Param("phoneTail") String phoneTail,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT s FROM Student s
            LEFT JOIN FETCH s.parent
            LEFT JOIN FETCH s.studentClasses sc
            LEFT JOIN FETCH sc.classEntity
            WHERE s.id IN :ids
            ORDER BY s.fullName ASC
            """)
    List<Student> findWithDetailsByIdIn(@Param("ids") List<Integer> ids);

    /**
     * Tuple (fullName, dateOfBirth, parentId) cua toan pool root — dung de dedupe khi import Excel.
     *
     * WHY projection (Object[]) thay vi load full Student entity?
     *   -> Import chi can KHOA so sanh (ten + ngay sinh + phu huynh) de phat hien
     *      "import lai dung dua nay". Load full entity se keo theo collection
     *      studentClasses/parent (cartesian + N+1) hoan toan thua cho muc dich dedupe.
     */
    @Query("SELECT s.fullName, s.dateOfBirth, s.parentId FROM Student s WHERE s.rootTenantId = :rootTenantId")
    List<Object[]> findDedupeTuplesByRootTenantId(@Param("rootTenantId") Integer rootTenantId);
}
