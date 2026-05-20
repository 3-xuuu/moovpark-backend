package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SubscriptionPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, Integer> {

    Optional<SubscriptionPlan> findByCode(String code);

    Optional<SubscriptionPlan> findByDisplayNameIgnoreCase(String displayName);

    /**
     * Lấy plans đang active, sorted để hiển thị pricing page.
     * WHY filter is_active ở repo thay vì service? -> Inactive plan không bao
     *    giờ leak ra UI/checkout, single point enforcement.
     */
    @Query("SELECT p FROM SubscriptionPlan p WHERE p.isActive = true ORDER BY p.sortOrder ASC")
    List<SubscriptionPlan> findAllActiveOrdered();
}
