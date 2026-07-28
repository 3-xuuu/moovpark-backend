package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PlatformFeeRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PlatformFeeRuleRepository extends JpaRepository<PlatformFeeRule, Long> {

    List<PlatformFeeRule> findAllByOrderByCreatedAtDesc();

    @Query("""
        SELECT r FROM PlatformFeeRule r
        WHERE r.partnerId = :partnerId
          AND r.isActive = true
          AND r.validFrom <= :now
          AND (r.validTo IS NULL OR r.validTo > :now)
        ORDER BY r.validFrom DESC
        """)
    List<PlatformFeeRule> findLiveForPartner(@Param("partnerId") Integer partnerId, @Param("now") LocalDateTime now);

    @Query("""
        SELECT r FROM PlatformFeeRule r
        WHERE r.partnerId IS NULL
          AND r.isActive = true
          AND r.validFrom <= :now
          AND (r.validTo IS NULL OR r.validTo > :now)
        ORDER BY r.validFrom DESC
        """)
    List<PlatformFeeRule> findLiveDefault(@Param("now") LocalDateTime now);

    default Optional<PlatformFeeRule> findActiveOverride(Integer partnerId, LocalDateTime now) {
        List<PlatformFeeRule> rules = findLiveForPartner(partnerId, now);
        return rules.isEmpty() ? Optional.empty() : Optional.of(rules.get(0));
    }

    default Optional<PlatformFeeRule> findActiveDefault(LocalDateTime now) {
        List<PlatformFeeRule> rules = findLiveDefault(now);
        return rules.isEmpty() ? Optional.empty() : Optional.of(rules.get(0));
    }
}
