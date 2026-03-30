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
    List<Student> findByPartner_CenterId(Integer centerId);

    // LINQ: Students.AnyAsync(s => s.ParentId == parentId && s.Status == status)
    boolean existsByParentIdAndStatus(Integer parentId, String status);

    // LINQ: Students.Where(s => s.ParentId == parentId && s.Status == status)
    List<Student> findByParentIdAndStatus(Integer parentId, String status);
}
