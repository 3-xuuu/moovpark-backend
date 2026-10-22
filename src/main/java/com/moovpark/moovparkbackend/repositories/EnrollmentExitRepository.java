package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.EnrollmentExit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EnrollmentExitRepository extends JpaRepository<EnrollmentExit, Integer> {

    List<EnrollmentExit> findByPointTopupId(Integer pointTopupId);

    List<EnrollmentExit> findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(Integer studentId, Integer classId);
}
