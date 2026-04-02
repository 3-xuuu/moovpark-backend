package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StudentRepository extends JpaRepository<Student, Integer> {

    List<Student> findByParentId(Integer parentId);

    List<Student> findByPartnerId(Integer partnerId);

    // WHY: Thay thế 'studentClasses' bằng 'classes' (Many-to-Many trực tiếp).
    @Query("SELECT DISTINCT s FROM Student s " +
            "LEFT JOIN FETCH s.classes c " +
            "WHERE s.status != 'No longer studying' " +
            "AND s.partnerId = :partnerId " +
            "AND c.id IN :classIds")
    List<Student> findActiveStudentsByPartnerAndClassIds(
            @Param("partnerId") Integer partnerId, @Param("classIds") List<Integer> classIds);

    @Query("SELECT DISTINCT s.parentId FROM Student s " +
            "WHERE s.id IN :studentIds AND s.partnerId = :partnerId AND s.parentId IS NOT NULL")
    List<Integer> findParentIdsByStudentIdsAndPartnerId(
            @Param("studentIds") List<Integer> studentIds, @Param("partnerId") Integer partnerId);
            
    boolean existsByParentIdAndStatus(Integer parentId, String status);

    List<Student> findByParentIdAndStatus(Integer parentId, String status);
}
