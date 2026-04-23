package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Student;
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

    Optional<Student> findByIdAndPartnerId(Integer id, Integer partnerId);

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

    // ──── System Admin Aggregate ────
    long countByPartnerId(Integer partnerId);
}
