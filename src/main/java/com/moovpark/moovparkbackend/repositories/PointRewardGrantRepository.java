package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointRewardGrant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PointRewardGrantRepository extends JpaRepository<PointRewardGrant, Integer> {

    boolean existsByRuleIdAndStudentIdAndPeriodKey(Integer ruleId, Integer studentId, String periodKey);

    /**
     * Cặp [studentId, periodKey] đã thưởng của một luật, trong tập kỳ cho trước — bản batch của
     * {@link #existsByRuleIdAndStudentIdAndPeriodKey} cho PointRewardJob.
     */
    @Query("SELECT g.studentId, g.periodKey FROM PointRewardGrant g WHERE g.ruleId = :ruleId AND g.periodKey IN :periodKeys")
    List<Object[]> findGrantedKeys(@Param("ruleId") Integer ruleId,
                                   @Param("periodKeys") java.util.Collection<String> periodKeys);

    /** Điểm thưởng học tập đã phát trong khoảng — ngân sách tháng của cây. */
    @Query("SELECT COALESCE(SUM(g.points), 0) FROM PointRewardGrant g "
            + "WHERE g.rootPartnerId = :rootId AND g.createdAt >= :from AND g.createdAt < :to")
    long sumRootPointsBetween(@Param("rootId") Integer rootId, @Param("from") LocalDateTime from,
                              @Param("to") LocalDateTime to);

    /** Điểm thưởng học tập một bé đã nhận trong khoảng — trần mỗi bé mỗi tháng. */
    @Query("SELECT COALESCE(SUM(g.points), 0) FROM PointRewardGrant g "
            + "WHERE g.rootPartnerId = :rootId AND g.studentId = :studentId AND g.createdAt >= :from AND g.createdAt < :to")
    long sumStudentPointsBetween(@Param("rootId") Integer rootId, @Param("studentId") Integer studentId,
                                 @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<PointRewardGrant> findTop100ByRootPartnerIdOrderByIdDesc(Integer rootPartnerId);
}
