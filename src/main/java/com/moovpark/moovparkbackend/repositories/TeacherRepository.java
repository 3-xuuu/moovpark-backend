package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Teacher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * TeacherRepository — scope theo root_tenant_id (Complex/Center) + assignment.
 *
 * MENTAL MODEL:
 *   - Pool view (root admin):  findByRootTenantId(rootId)
 *   - Zone view  (zone admin): findAssignedToZone(zoneId) [via teacher_zone_assignments]
 *
 * KHONG con query theo partnerId — column da bi drop o V20260514_01.
 */
@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Integer> {

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Teacher t SET t.degreeI18n = :i18n WHERE t.id = :id")
    int updateDegreeI18n(@Param("id") Integer id, @Param("i18n") java.util.Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Teacher t SET t.areaOfExpertiseI18n = :i18n WHERE t.id = :id")
    int updateAreaOfExpertiseI18n(@Param("id") Integer id, @Param("i18n") java.util.Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Teacher t SET t.yearsOfExperienceI18n = :i18n WHERE t.id = :id")
    int updateYearsOfExperienceI18n(@Param("id") Integer id, @Param("i18n") java.util.Map<String, String> i18n);

    Optional<Teacher> findByUserId(Integer userId);

    /** Bản batch của {@link #findByUserId} — tra tên nhiều người gửi chat trong 1 câu. */
    List<Teacher> findByUserIdInOrderByIdAsc(java.util.Collection<Integer> userIds);

    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesByUserId(Integer userId);

    @EntityGraph(attributePaths = {"rootTenant"})
    Optional<Teacher> findWithRootTenantByUserId(Integer userId);

    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesById(Integer id);

    /** Email da ma hoa -> tra qua emailHash; ve plain cho row cu chua backfill (xem UserRepository). */
    @Query("SELECT t FROM Teacher t WHERE t.emailHash = :hash OR t.email = :plain")
    Optional<Teacher> findByEmailHashOrPlain(@Param("hash") String hash, @Param("plain") String plain);

    default Optional<Teacher> findByEmail(String email) {
        if (email == null) return Optional.empty();
        return findByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    /**
     * WHY: System Admin xem toan bo teachers cross-tenant.
     * Eager fetch rootTenant + certificates de tranh N+1 khi map sang summary.
     */
    @EntityGraph(attributePaths = {"certificates", "rootTenant"})
    @Query("SELECT t FROM Teacher t")
    List<Teacher> findAllWithRootTenantAndCertificates();

    // =========================================================================
    // ROOT-TENANT POOL QUERIES — primary scope sau refactor V20260514
    // =========================================================================

    /** Pool teacher cua 1 root tenant — dung cho /admin/teachers (Complex/Center view). */
    @EntityGraph(attributePaths = {"certificates"})
    List<Teacher> findByRootTenantId(Integer rootTenantId);

    /**
     * Teacher chua duoc duyet vao tenant nao (public application pending).
     * WHY: Root admin xem o /admin/teachers/applications de invite/approve.
     */
    List<Teacher> findByRootTenantIdIsNull();

    /** Ownership check: teacher co thuoc root tenant nay khong (cho service guard). */
    Optional<Teacher> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    /**
     * Teacher dang ACTIVE assigned vao 1 zone — dropdown khi tao Class.
     * WHY filter status='ACTIVE'? INACTIVE giu cho audit, khong duoc chon moi.
     */
    @EntityGraph(attributePaths = {"certificates"})
    @Query("""
            SELECT t FROM Teacher t
            WHERE t.id IN (
                SELECT tza.teacherId FROM TeacherZoneAssignment tza
                WHERE tza.zoneId = :zoneId AND tza.status = 'ACTIVE'
            )
            ORDER BY t.fullName ASC
            """)
    List<Teacher> findAssignedToZone(@Param("zoneId") Integer zoneId);

    long countByRootTenantId(Integer rootTenantId);

    /** Bản batch của {@link #countByRootTenantId}: [rootTenantId, count]. */
    @Query("SELECT t.rootTenantId, COUNT(t) FROM Teacher t WHERE t.rootTenantId IN :ids GROUP BY t.rootTenantId")
    List<Object[]> countGroupedByRootTenantIdIn(@Param("ids") java.util.Collection<Integer> ids);

    /**
     * Pool teacher cua nhieu root tenant — dung cho System Admin tong hop.
     * WHY khong dung partnerIds (chua root+children)?
     *   -> Teacher chi link 1 root tenant. Truyen IDs cua root quan tam la du.
     */
    @EntityGraph(attributePaths = {"certificates"})
    List<Teacher> findByRootTenantIdIn(List<Integer> rootTenantIds);

    /**
     * Count thuan cho nhieu root tenant — dung o Center dashboard KPI.
     * WHY: thay {@code findByRootTenantIdIn(...).size()} (load het entity +
     * fetch collection certificates chi de dem) bang COUNT o DB → tranh tai
     * thua ngan row khi center co nhieu teacher.
     */
    long countByRootTenantIdIn(List<Integer> rootTenantIds);

    /**
     * Batch count active teachers cho nhieu root tenant — dung o System Admin
     * dashboard (count "teachers" cho moi complex/center brief).
     */
    @Query("""
            SELECT t.rootTenantId AS rootTenantId, COUNT(t) AS cnt FROM Teacher t
            WHERE t.rootTenantId IN :rootTenantIds AND t.isActive = true
            GROUP BY t.rootTenantId
            """)
    List<Object[]> countActiveGroupedByRootTenantIdIn(@Param("rootTenantIds") List<Integer> rootTenantIds);

    // ===== Pagination 2-query pattern (cho /admin/teachers) =====

    /**
     * WHY 2-query pattern (ids -> entities)?
     *   -> EntityGraph + Pageable bi loi "firstResult/maxResults specified with
     *      collection fetch" o Hibernate. Tach: query 1 lay page<id> (no graph),
     *      query 2 fetch entity + graph theo ids.
     */
    @Query("""
            SELECT t.id FROM Teacher t
            WHERE t.rootTenantId = :rootTenantId
              AND (:search = '' OR
                   LOWER(t.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   (:emailHash <> '' AND t.emailHash = :emailHash) OR
                   LOWER(t.degree)   LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageTeacherIds(
            @Param("rootTenantId") Integer rootTenantId,
            @Param("search") String search,
            @Param("emailHash") String emailHash,
            Pageable pageable);

    @EntityGraph(attributePaths = {"certificates", "rootTenant"})
    @Query("SELECT t FROM Teacher t WHERE t.id IN :ids ORDER BY t.fullName ASC")
    List<Teacher> findByIdInWithCertificates(@Param("ids") List<Integer> ids);

    /**
     * Page IDs cua teacher ACTIVE-assigned vao zone, kem search.
     * WHY tach query rieng (vs pageTeacherIds)?
     *   -> Khac scope: zone view dung junction; root view dung rootTenantId.
     */
    @Query("""
            SELECT t.id FROM Teacher t
            WHERE t.id IN (
                SELECT tza.teacherId FROM TeacherZoneAssignment tza
                WHERE tza.zoneId = :zoneId AND tza.status = 'ACTIVE'
            )
              AND (:search = '' OR
                   LOWER(t.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   (:emailHash <> '' AND t.emailHash = :emailHash) OR
                   LOWER(t.degree)   LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageAssignedToZoneIds(
            @Param("zoneId") Integer zoneId,
            @Param("search") String search,
            @Param("emailHash") String emailHash,
            Pageable pageable);
}
