package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StudentRepository extends JpaRepository<Student, Integer> {

    // LINQ: Students.Where(s => s.ParentId == parentId)
    List<Student> findByParentId(Integer parentId);

    // LINQ: Students.Where(s => s.PartnerId == partnerId)
    List<Student> findByPartnerId(Integer partnerId);

    // LINQ: Students.Where(s => s.Partner.CenterId == centerId)
    List<Student> findByPartner_Center_Id(Integer centerId);

    // LINQ: Students.AnyAsync(s => s.ParentId == parentId && s.Status == status)
    boolean existsByParentIdAndStatus(Integer parentId, String status);

    // LINQ: Students.Where(s => s.ParentId == parentId && s.Status == status)
    List<Student> findByParentIdAndStatus(Integer parentId, String status);

    @Query("SELECT DISTINCT s FROM Student s " +
            "LEFT JOIN FETCH s.studentClasses sc " +
            "WHERE s.status != 'No longer studying' " +
            "AND s.partnerId = :partnerId " +
            "AND sc.classEntity.id IN :classIds")
    List<Student> findActiveStudentsByPartnerAndClassIds(
            @Param("partnerId") Integer partnerId, @Param("classIds") List<Integer> classIds);

    @Query("SELECT DISTINCT s.parentId FROM Student s " +
            "WHERE s.id IN :studentIds AND s.partnerId = :partnerId AND s.parentId IS NOT NULL")
    List<Integer> findParentIdsByStudentIdsAndPartnerId(
            @Param("studentIds") List<Integer> studentIds, @Param("partnerId") Integer partnerId);
}
