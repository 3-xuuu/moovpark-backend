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

@Repository
public interface StudentRepository extends JpaRepository<Student, Integer> {

    List<Student> findByParentId(Integer parentId);

    @Query("SELECT s FROM Student s WHERE s.partnerId = :partnerId OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<Student> findByPartnerId(@Param("partnerId") Integer partnerId);

    List<Student> findByPartnerIdIn(List<Integer> partnerIds);

    // WHY: Thay thế 'studentClasses' bằng 'classes' (Many-to-Many trực tiếp).
    @Query("SELECT s FROM Student s " +
            "LEFT JOIN FETCH s.studentClasses c " +
            "WHERE s.status != 'No longer studying' " +
            "AND s.partnerId = :partnerId " +
            "AND c.classEntity IN :classIds")
    List<Student> findActiveStudentsByPartnerAndClassIds(
            @Param("partnerId") Integer partnerId, @Param("classIds") List<Integer> classIds);

    @Query("SELECT DISTINCT s.parentId FROM Student s " +
            "WHERE s.id IN :studentIds AND s.partnerId = :partnerId AND s.parentId IS NOT NULL")
    List<Integer> findParentIdsByStudentIdsAndPartnerId(
            @Param("studentIds") List<Integer> studentIds, @Param("partnerId") Integer partnerId);
            
    boolean existsByParentIdAndStatus(Integer parentId, String status);

    List<Student> findByParentIdAndStatus(Integer parentId, String status);

    @Query("SELECT s FROM Student s WHERE s.id = :id AND (s.partnerId = :partnerId OR s.partner.parentId = :partnerId)")
    Optional<Student> findByIdAndPartnerId(@Param("id") Integer id, @Param("partnerId") Integer partnerId);

    /** WHY: Student list needs parent + class info — single query prevents N+1. */
    @Query("""
            SELECT s FROM Student s
            LEFT JOIN FETCH s.parent
            LEFT JOIN FETCH s.studentClasses sc
            LEFT JOIN FETCH sc.classEntity
            WHERE s.partnerId = :partnerId
               OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)
            ORDER BY s.fullName ASC
            """)
    List<Student> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    // ==========================================================
    // PAGINATED LISTING — 2-query pattern de tranh JOIN FETCH multiplication
    // ==========================================================

    /**
     * STEP 1: Page student IDs (no JOIN FETCH = no row multiplication).
     *
     * WHY tach 2 query?
     *   → Spring Data Pageable + JOIN FETCH → Hibernate warning
     *     "firstResult/maxResults specified with collection fetch; applying in memory!"
     *     Tuc la load TAT CA roi paginate JS-side → useless. Tach query 1 chi lay ID
     *     thoa pagination → query 2 fetch detail cho ID set co bound → khong multiplication.
     *
     * WHY support search trong query nay?
     *   → Search phai chay tren DB (server-side) de page metadata (totalElements) chinh xac.
     *     Search client-side chi filter trong page hien tai → UX te.
     *
     * WHY LOWER() khong dung index? Pragmatic: tenant 500 students max, full table scan
     *   ~ms. Khi >10K, them function-based index hoac elasticsearch.
     */
    @Query("""
            SELECT s.id FROM Student s
            LEFT JOIN s.parent p
            WHERE (s.partnerId = :partnerId
                OR s.partnerId IN (SELECT pp.id FROM Partner pp WHERE pp.parentId = :partnerId))
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(p.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(p.phone)    LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageStudentIds(
            @Param("partnerId") Integer partnerId,
            @Param("search") String search,
            Pageable pageable);

    /**
     * STEP 2: Fetch full details cho ID set da paginated.
     * WHY return List khong phai Page: caller giu page metadata tu step 1.
     * WHY ORDER BY trong query 2 (du da sort o step 1)?
     *   → JPA khong guarantee thu tu khi WHERE id IN (...). Phai re-order de match
     *     thu tu cua step 1.
     */
    @Query("""
            SELECT DISTINCT s FROM Student s
            LEFT JOIN FETCH s.parent
            LEFT JOIN FETCH s.studentClasses sc
            LEFT JOIN FETCH sc.classEntity
            WHERE s.id IN :ids
            ORDER BY s.fullName ASC
            """)
    List<Student> findWithDetailsByIdIn(@Param("ids") List<Integer> ids);

    // ──── System Admin Aggregate ────
    long countByPartnerId(Integer partnerId);
}
