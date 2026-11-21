package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TalentReportRepository extends JpaRepository<TalentReport, Integer> {

    boolean existsByTargetTypeAndTargetIdAndReporterHashAndResolvedAtIsNull(String targetType, Integer targetId, String reporterHash);

    long countByTargetTypeAndTargetIdAndResolvedAtIsNull(String targetType, Integer targetId);

    List<TalentReport> findByTargetTypeAndTargetIdAndResolvedAtIsNullOrderByCreatedAtDesc(String targetType, Integer targetId);

    /** Đối tượng đang có báo cáo chưa xử lý, nhiều báo cáo nhất trước. [targetType, targetId, count, latest]. */
    @Query("select r.targetType, r.targetId, count(r), max(r.createdAt) from TalentReport r where r.resolvedAt is null "
            + "group by r.targetType, r.targetId order by count(r) desc, max(r.createdAt) desc")
    List<Object[]> openTargets();

    @Modifying
    @Query("update TalentReport r set r.resolvedAt = :at, r.resolvedByUserId = :by where r.targetType = :type and r.targetId = :id and r.resolvedAt is null")
    int resolveAll(@Param("type") String type, @Param("id") Integer id, @Param("at") LocalDateTime at, @Param("by") Integer by);
}
