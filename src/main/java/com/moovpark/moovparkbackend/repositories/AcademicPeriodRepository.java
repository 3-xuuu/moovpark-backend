package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademicPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AcademicPeriodRepository extends JpaRepository<AcademicPeriod, Integer> {

    Optional<AcademicPeriod> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    @Query("""
            SELECT p FROM AcademicPeriod p
            WHERE p.rootTenantId = :rootTenantId
              AND (:yearId IS NULL OR p.yearId = :yearId)
            ORDER BY p.startDate DESC, p.id DESC
            """)
    List<AcademicPeriod> findByRootAndOptionalYear(@Param("rootTenantId") Integer rootTenantId,
                                                   @Param("yearId") Integer yearId);

    Optional<AcademicPeriod> findBySourceClassId(Integer sourceClassId);

    List<AcademicPeriod> findByParentId(Integer parentId);

    boolean existsByYearId(Integer yearId);

    boolean existsByParentId(Integer parentId);

    boolean existsByPeriodTypeId(Integer periodTypeId);
}
