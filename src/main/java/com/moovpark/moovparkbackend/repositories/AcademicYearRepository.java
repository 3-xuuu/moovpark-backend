package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademicYear;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AcademicYearRepository extends JpaRepository<AcademicYear, Integer> {

    List<AcademicYear> findByRootTenantIdOrderByStartDateDesc(Integer rootTenantId);

    Optional<AcademicYear> findByIdAndRootTenantId(Integer id, Integer rootTenantId);
}
