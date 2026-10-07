package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PlanPricing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PlanPricingRepository extends JpaRepository<PlanPricing, Integer> {

    /**
     * Tìm pricing đang active cho 1 plan tại thời điểm cụ thể.
     *
     * WHY ORDER BY validFrom DESC + LIMIT 1?
     * -> Có thể nhiều row overlap (race khi admin tạo, hoặc do edge case). Lấy
     *    row mới nhất (validFrom lớn nhất, vẫn trong khoảng) là "intended price".
     *
     * WHY truyền `now` thay vì dùng CURRENT_TIMESTAMP trong JPQL?
     * -> Test-friendly: unit test có thể inject Clock fixed. Trong production
     *    truyền LocalDateTime.now() vẫn behavior giống nhau.
     */
    @Query("""
        SELECT pp FROM PlanPricing pp
        WHERE pp.planId = :planId
          AND pp.validFrom <= :now
          AND (pp.validTo IS NULL OR pp.validTo > :now)
        ORDER BY pp.validFrom DESC
        """)
    Optional<PlanPricing> findActiveByPlanId(@Param("planId") Integer planId,
                                             @Param("now") LocalDateTime now);

    default Optional<PlanPricing> findActiveByPlanId(Integer planId) {
        return findActiveByPlanId(planId, LocalDateTime.now());
    }

    /** Như {@link #findActiveByPlanId(Integer, LocalDateTime)} cho nhiều plan trong 1 câu. */
    @Query("""
        SELECT pp FROM PlanPricing pp
        WHERE pp.planId IN :planIds
          AND pp.validFrom <= :now
          AND (pp.validTo IS NULL OR pp.validTo > :now)
        ORDER BY pp.planId, pp.validFrom DESC, pp.id DESC
        """)
    List<PlanPricing> findActiveByPlanIdIn(@Param("planIds") Collection<Integer> planIds,
                                           @Param("now") LocalDateTime now);

    /**
     * planId → pricing active (row validFrom mới nhất), 1 câu cho cả danh sách gói.
     * Plan không có pricing active thì không có key.
     */
    default Map<Integer, PlanPricing> findActiveByPlanIds(Collection<Integer> planIds, LocalDateTime now) {
        Map<Integer, PlanPricing> byPlan = new HashMap<>();
        if (planIds.isEmpty()) return byPlan;
        for (PlanPricing pp : findActiveByPlanIdIn(planIds, now)) byPlan.putIfAbsent(pp.getPlanId(), pp);
        return byPlan;
    }
}
