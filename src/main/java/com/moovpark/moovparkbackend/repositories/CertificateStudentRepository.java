package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CertificateStudent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CertificateStudentRepository extends JpaRepository<CertificateStudent, Integer> {

    List<CertificateStudent> findByStudentId(Integer studentId);

    @Query("""
            SELECT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE s.partnerId = :partnerId
            ORDER BY cs.createdAt DESC
            """)
    List<CertificateStudent> findWithStudentDetailsByPartnerId(@Param("partnerId") Integer partnerId);

    @Query("""
            SELECT cs FROM CertificateStudent cs
            JOIN FETCH cs.student s
            LEFT JOIN FETCH s.parent
            WHERE s.partnerId = :partnerId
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
}
