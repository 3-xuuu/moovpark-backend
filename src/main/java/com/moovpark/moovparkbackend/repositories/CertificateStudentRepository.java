package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CertificateStudent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CertificateStudentRepository extends JpaRepository<CertificateStudent, Integer> {

    List<CertificateStudent> findByStudentId(Integer studentId);

    /**
     * Đã có chứng chỉ GENERATED cho HS này ở lớp này chưa (chặn cấp trùng).
     * templateId NOT NULL: chỉ tính chứng chỉ tạo từ mẫu, không tính upload tay.
     */
    boolean existsByStudentIdAndClassIdAndTemplateIdNotNull(int studentId, Integer classId);

    java.util.Optional<CertificateStudent> findByVerificationCode(String verificationCode);

    boolean existsByVerificationCode(String verificationCode);

    /**
     * Danh sách studentId ĐÃ được cấp chứng chỉ GENERATED trong 1 lớp — để FE
     * lọc khỏi dropdown (không cấp trùng). Chỉ tính cert tạo từ mẫu.
     */
    @Query("""
            SELECT cs.studentId FROM CertificateStudent cs
            WHERE cs.classId = :classId AND cs.templateId IS NOT NULL
            """)
    List<Integer> findCertifiedStudentIdsByClass(@Param("classId") Integer classId);

    @Query("""
            SELECT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE s.rootTenantId = :partnerId
            ORDER BY cs.createdAt DESC
            """)
    List<CertificateStudent> findWithStudentDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    @Query("""
            SELECT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE s.rootTenantId = :partnerId
            AND (LOWER(s.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                 OR :keyword IS NULL)
            ORDER BY cs.createdAt DESC
            """)
    List<CertificateStudent> searchByPartnerAndKeyword(
            @Param("partnerId") Integer partnerId,
            @Param("keyword") String keyword);

    // ──────────────── ZONE SCOPE (data isolation per partner) ────────────────
    // Cert neo theo student.rootTenantId nhưng suy zone qua classId → class.partnerId.
    // PARTNER (chi nhánh) chỉ thấy cert cấp cho LỚP của mình — KHÔNG thấy partner anh em.
    // Cert classId null (upload tay legacy) → không thuộc zone nào → chỉ root thấy.

    @Query("""
            SELECT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE cs.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId = :zoneId)
            ORDER BY cs.createdAt DESC
            """)
    List<CertificateStudent> findWithStudentDetailsByZone(@Param("zoneId") Integer zoneId);

    @Query("""
            SELECT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE cs.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId = :zoneId)
              AND (LOWER(s.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR :keyword IS NULL)
            ORDER BY cs.createdAt DESC
            """)
    List<CertificateStudent> searchByZoneAndKeyword(@Param("zoneId") Integer zoneId,
                                                    @Param("keyword") String keyword);

    @Query("""
            SELECT cs.id FROM CertificateStudent cs
            JOIN cs.student s
            WHERE cs.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId = :zoneId)
              AND (:search = '' OR
                   LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(cs.title)   LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY cs.createdAt DESC
            """)
    Page<Integer> pageCertificateIdsByZone(@Param("zoneId") Integer zoneId,
                                           @Param("search") String search,
                                           Pageable pageable);

    @Query("""
            SELECT CASE WHEN COUNT(cs) > 0 THEN true ELSE false END
            FROM CertificateStudent cs
            WHERE cs.id = :certificateId
              AND cs.classId IN (SELECT c.id FROM ClassEntity c WHERE c.partnerId = :zoneId)
            """)
    boolean existsInZone(@Param("certificateId") Integer certificateId,
                         @Param("zoneId") Integer zoneId);

    /**
     * [APP] Lấy certificate của nhiều student (cho Parent xem certificate các con).
     */
    @Query("""
            SELECT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE cs.studentId IN :studentIds
            ORDER BY cs.createdAt DESC
            """)
    List<CertificateStudent> findWithStudentDetailsByStudentIdIn(@Param("studentIds") List<Integer> studentIds);

    // ===== Pagination 2-query (no JOIN FETCH multiplication) =====

    @Query("""
            SELECT cs.id FROM CertificateStudent cs
            JOIN cs.student s
            WHERE s.rootTenantId = :partnerId
              AND (:search = '' OR
                   LOWER(s.fullName)  LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(cs.title)    LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY cs.createdAt DESC
            """)
    Page<Integer> pageCertificateIdsByPartner(
            @Param("partnerId") Integer partnerId,
            @Param("search") String search,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE cs.id IN :ids
            ORDER BY cs.createdAt DESC
            """)
    List<CertificateStudent> findByIdInWithStudentDetails(@Param("ids") List<Integer> ids);
}
