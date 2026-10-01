package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StudentGrowthProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentGrowthProfileRepository extends JpaRepository<StudentGrowthProfile, Integer> {
    List<StudentGrowthProfile> findByStudentIdAndRootTenantIdOrderByCreatedAtDesc(
            Integer studentId, Integer rootTenantId);

    List<StudentGrowthProfile> findByStudentIdAndRootTenantIdAndBranchIdOrderByCreatedAtDesc(
            Integer studentId, Integer rootTenantId, Integer branchId);
}
