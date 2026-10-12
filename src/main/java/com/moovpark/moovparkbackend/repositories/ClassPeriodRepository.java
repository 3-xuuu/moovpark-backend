package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ClassPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ClassPeriodRepository extends JpaRepository<ClassPeriod, Integer> {

    List<ClassPeriod> findByPeriodId(Integer periodId);

    List<ClassPeriod> findByClassId(Integer classId);

    Optional<ClassPeriod> findByClassIdAndPeriodId(Integer classId, Integer periodId);

    boolean existsByPeriodId(Integer periodId);

    /** Số lớp theo kỳ cho cả lô kỳ trong 1 câu: [periodId, count]. */
    @Query("SELECT cp.periodId, COUNT(cp) FROM ClassPeriod cp WHERE cp.periodId IN :ids GROUP BY cp.periodId")
    List<Object[]> countGroupedByPeriodIdIn(@Param("ids") Collection<Integer> ids);
}
