package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CourseRepository extends JpaRepository<Course, Integer> {

    List<Course> findByPartnerId(Integer partnerId);

    List<Course> findByProgramId(Integer programId);

    List<Course> findByPartnerIdAndProgramId(Integer partnerId, Integer programId);
}
