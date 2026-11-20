package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CashierShift;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CashierShiftRepository extends JpaRepository<CashierShift, Long> {
    Optional<CashierShift> findFirstByPartnerIdAndOpenedByUserIdAndStatusOrderByOpenedAtDesc(
            Integer partnerId, Integer openedByUserId, String status);

    List<CashierShift> findByPartnerIdOrderByOpenedAtDesc(Integer partnerId);
}
