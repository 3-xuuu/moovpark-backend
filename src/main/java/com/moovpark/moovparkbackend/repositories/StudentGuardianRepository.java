package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StudentGuardian;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StudentGuardianRepository extends JpaRepository<StudentGuardian, Integer> {

    List<StudentGuardian> findByStudentIdOrderByIdAsc(Integer studentId);

    List<StudentGuardian> findByParentId(Integer parentId);

    Optional<StudentGuardian> findByStudentIdAndParentId(Integer studentId, Integer parentId);
}
