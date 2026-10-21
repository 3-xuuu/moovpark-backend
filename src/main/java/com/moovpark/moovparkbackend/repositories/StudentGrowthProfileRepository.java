package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StudentGrowthProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface StudentGrowthProfileRepository extends JpaRepository<StudentGrowthProfile, Integer> {
    List<StudentGrowthProfile> findByStudentIdAndRootTenantIdOrderByCreatedAtDesc(
            Integer studentId, Integer rootTenantId);

    List<StudentGrowthProfile> findByStudentIdAndRootTenantIdAndBranchIdOrderByCreatedAtDesc(
            Integer studentId, Integer rootTenantId, Integer branchId);

    List<StudentGrowthProfile> findByStudentIdAndStatusOrderByApprovedAtDesc(
            Integer studentId, String status);

    /** Bản batch của {@link #findByStudentIdAndStatusOrderByApprovedAtDesc} cho cả lớp. */
    List<StudentGrowthProfile> findByStudentIdInAndStatusOrderByApprovedAtDesc(
            java.util.Collection<Integer> studentIds, String status);

    Optional<StudentGrowthProfile> findByIdAndStudentIdAndStatus(
            Integer id, Integer studentId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM StudentGrowthProfile p WHERE p.id = :id AND p.studentId = :studentId AND p.status = 'APPROVED'")
    Optional<StudentGrowthProfile> lockApproved(@Param("id") Integer id, @Param("studentId") Integer studentId);
}
