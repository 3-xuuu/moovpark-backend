package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PlanLimit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlanLimitRepository extends JpaRepository<PlanLimit, Integer> {

    /**
     * Resolve limit theo plan code ("TRIAL" | "PROFESSIONAL" | ...).
     *
     * WHY join qua subscription_plans.code thay vi luu code truc tiep tren plan_limits?
     * -> code la thuoc tinh cua catalog (subscription_plans), khong duplicate sang
     *    bang limit -> tranh lech khi admin doi code. 1 JOIN re, query 1 lan/create.
     */
    @Query("SELECT pl FROM PlanLimit pl WHERE pl.plan.code = :code")
    Optional<PlanLimit> findByPlanCode(@Param("code") String code);

    /**
     * Resolve limit row theo planId — dung cho Admin CRUD (upsert theo plan cu the).
     * WHY tach voi findByPlanCode: admin thao tac theo planId (PK on dinh), con
     * runtime enforce resolve theo code (doc tu Partner.planName).
     */
    Optional<PlanLimit> findByPlanId(Integer planId);

    /** Advisory lock của {@code PlanQuotaValidator}, tự nhả khi giao dịch kết thúc. */
    @Query(value = "SELECT pg_advisory_xact_lock(hashtext(:scope), :rootId)", nativeQuery = true)
    Object lockQuota(@Param("scope") String scope, @Param("rootId") int rootId);
}
