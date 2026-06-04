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
