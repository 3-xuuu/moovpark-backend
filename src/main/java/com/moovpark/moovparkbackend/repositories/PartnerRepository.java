package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Partner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository Partner — trung tâm của mọi query liên quan đến data isolation theo đơn vị.
 */
@Repository
public interface PartnerRepository extends JpaRepository<Partner, Integer> {

    Optional<Partner> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Partner> findByUserId(String userId);

    // LINQ: Partners.Where(p => p.CenterId == centerId && p.Id != excludeId)
    List<Partner> findByCenter_IdAndIdNot(Integer centerId, Integer excludeId);

    // LINQ: Partners.Where(p => p.CenterId == centerId).Select(p => p.Id)
    @Query("SELECT p.id FROM Partner p WHERE p.center.id = :centerId")
    List<Integer> findIdsByCenterId(@Param("centerId") Integer centerId);

    // LINQ: Partners.Where(p => p.Status == "Activate" && p.IsTrial == false && now <= p.TrialEndDate)
    @Query("""
            SELECT p FROM Partner p
            WHERE p.status = 'APPROVED'
              AND p.isTrial = false
              AND p.trialEndDate IS NOT NULL
              AND CURRENT_TIMESTAMP <= p.trialEndDate
            """)
    List<Partner> findActiveNonTrialPartners();
}
