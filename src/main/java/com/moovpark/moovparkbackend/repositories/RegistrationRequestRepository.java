package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RegistrationRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RegistrationRequestRepository extends JpaRepository<RegistrationRequest, Integer> {

    @Query("SELECT r FROM RegistrationRequest r WHERE r.partnerId = :partnerId OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<RegistrationRequest> findByPartnerId(@Param("partnerId") Integer partnerId);

    List<RegistrationRequest> findByStudentId(Integer studentId);

    /**
     * Lấy cặp (id đơn, studentId) cho cả danh sách học sinh — 1 query.
     *
     * <p>WHY chỉ 2 cột thay vì entity: {@code getStudentRegistrationStats} cần
     * đúng 2 thứ — số đơn / học sinh, và tập id đơn để đếm hoá đơn qua
     * {@code findByRegistrationRequestIdIn}. Kéo cả entity (kèm student, class,
     * parent) chỉ để {@code .size()} như code cũ là lãng phí thuần.</p>
     */
    @Query("""
            SELECT r.id AS registrationId, r.studentId AS studentId
            FROM RegistrationRequest r
            WHERE r.studentId IN :studentIds
            """)
    List<RegistrationOfStudent> findIdsByStudentIdIn(@Param("studentIds") List<Integer> studentIds);

    interface RegistrationOfStudent {
        Integer getRegistrationId();
        Integer getStudentId();
    }

    boolean existsByStudentIdAndClassId(Integer studentId, Integer classId);

    @Query("SELECT r FROM RegistrationRequest r " +
           "JOIN FETCH r.student s " +
           "JOIN FETCH r.classEntity c " +
           "LEFT JOIN FETCH r.parent p " +
           "WHERE r.partnerId = :partnerId " +
           "   OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId) " +
           "ORDER BY r.createdAt DESC")
    List<RegistrationRequest> findWithDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    // ==========================================================
    // PAGINATED LISTING — 2-query pattern
    // ==========================================================

    /**
     * STEP 1: Page request IDs theo partnerId + optional search (student/parent/class name).
     *
     * WHY scope partnerId OR partnerId IN parent_id?
     *   → Giu wire-compat voi findByPartnerId: Center/Complex caller (parent partner)
     *     thay registration cua tat ca zone con. Zone caller chi thay cua minh.
     */
    @Query("""
            SELECT r.id FROM RegistrationRequest r
            LEFT JOIN r.student s
            LEFT JOIN r.classEntity c
            LEFT JOIN r.parent par
            WHERE (r.partnerId = :partnerId
                   OR r.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(c.className) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(par.fullName) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Integer> pageRequestIds(
            @Param("partnerId") Integer partnerId,
            @Param("search") String search,
            Pageable pageable);

    @Query("""
            SELECT r FROM RegistrationRequest r
            JOIN FETCH r.student
            JOIN FETCH r.classEntity
            LEFT JOIN FETCH r.parent
            WHERE r.id IN :ids
            ORDER BY r.createdAt DESC
            """)
    List<RegistrationRequest> findWithDetailsByIdIn(@Param("ids") List<Integer> ids);
}
