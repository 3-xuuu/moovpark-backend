package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Teacher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeacherRepository extends JpaRepository<Teacher, Integer> {

    // WHY: Đồng bộ hóa kiểu dữ liệu Integer cho userId.
    Optional<Teacher> findByUserId(Integer userId);

    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesByUserId(Integer userId);

    @EntityGraph(attributePaths = {"partner"})
    Optional<Teacher> findWithPartnerByUserId(Integer userId);

    @EntityGraph(attributePaths = {"certificates"})
    Optional<Teacher> findWithCertificatesById(Integer id);

    @Query("SELECT t FROM Teacher t WHERE t.partnerId = :partnerId OR t.partner.parentId = :partnerId")
    List<Teacher> findByPartnerId(@Param("partnerId") Integer partnerId);

    Optional<Teacher> findByEmail(String email);

    /** WHY: Center-aware listing — center sees all teachers under its children. */
    @EntityGraph(attributePaths = {"certificates", "partner"})
    List<Teacher> findByPartnerIdIn(List<Integer> partnerIds);

    /** WHY: Single partner with certs — avoid N+1. */
    @EntityGraph(attributePaths = {"certificates"})
    @Query("SELECT t FROM Teacher t WHERE t.partnerId = :partnerId OR t.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<Teacher> findWithCertificatesByPartnerId(Integer partnerId);

    /** Unassigned teachers — for invitation feature. */
    List<Teacher> findByPartnerIdIsNull();

    /**
     * WHY: System Admin xem toàn bộ teachers cross-partner.
     * Eager fetch partner + certificates để tránh N+1 khi map sang TeacherSummary
     * (toSummary access partner.name + certificates.size).
     */
    @EntityGraph(attributePaths = {"certificates", "partner"})
    @Query("SELECT t FROM Teacher t")
    List<Teacher> findAllWithPartnerAndCertificates();

    @Query("SELECT t FROM Teacher t WHERE t.id = :id AND (t.partnerId = :partnerId OR t.partner.parentId = :partnerId)")
    Optional<Teacher> findByIdAndPartnerId(@Param("id") Integer id, @Param("partnerId") Integer partnerId);

    // ──── System Admin Aggregate ────
    long countByPartnerId(Integer partnerId);

    /**
     * Batch count active teachers cho nhieu partner trong 1 query.
     *
     * WHY: Loop cu tai toSubPartnerBrief load TOAN BO Teacher entity (kem cert
     *      qua @EntityGraph) chi de dem isActive — waste memory + query.
     *      Query nay chi count, GROUP BY partnerId, filter active=true tai DB.
     *
     * Return Object[]{partnerId, count}.
     */
    @Query("SELECT t.partnerId AS partnerId, COUNT(t) AS cnt FROM Teacher t " +
           "WHERE t.partnerId IN :partnerIds AND t.isActive = true " +
           "GROUP BY t.partnerId")
    List<Object[]> countActiveGroupedByPartnerIdIn(@Param("partnerIds") List<Integer> partnerIds);

    // ===== Pagination 2-query pattern =====

    @Query("""
            SELECT t.id FROM Teacher t
            WHERE t.partnerId IN :partnerIds
              AND (:search = '' OR
                   LOWER(t.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(t.email)    LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(t.degree)   LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageTeacherIds(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("search") String search,
            Pageable pageable);

    @EntityGraph(attributePaths = {"certificates", "partner"})
    @Query("SELECT t FROM Teacher t WHERE t.id IN :ids ORDER BY t.fullName ASC")
    List<Teacher> findByIdInWithCertificates(@Param("ids") List<Integer> ids);
}

