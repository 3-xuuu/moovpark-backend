package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TeacherCoachingSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;

public interface TeacherCoachingSnapshotRepository extends JpaRepository<TeacherCoachingSnapshot, Integer> {
    @Query(value = "SELECT pg_advisory_xact_lock(:lockKey)", nativeQuery = true)
    Object lock(long lockKey);

    Optional<TeacherCoachingSnapshot> findByRootTenantIdAndTeacherIdAndCoachingMonth(
            Integer rootTenantId, Integer teacherId, LocalDate coachingMonth);
}
