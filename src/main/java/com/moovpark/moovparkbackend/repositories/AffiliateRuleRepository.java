package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliateRule;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AffiliateRuleRepository extends JpaRepository<AffiliateRule, Long> {

    List<AffiliateRule> findAllByOrderByCreatedAtDesc();

    /**
     * Rule hiệu lực tại {@code now} cho 1 product line — mới nhất trước (đề phòng
     * data lệch có 2 row active cùng lúc, ưu tiên row tạo sau).
     */
    @Query("""
        SELECT r FROM AffiliateRule r
        WHERE r.productLine = :productLine
          AND r.isActive = true
          AND r.validFrom <= :now
          AND (r.validTo IS NULL OR r.validTo > :now)
        ORDER BY r.validFrom DESC
        """)
    List<AffiliateRule> findLiveByProductLine(
            @Param("productLine") AffiliateProductLine productLine, @Param("now") LocalDateTime now);

    default Optional<AffiliateRule> findActiveRule(AffiliateProductLine productLine, LocalDateTime now) {
        List<AffiliateRule> rules = findLiveByProductLine(productLine, now);
        return rules.isEmpty() ? Optional.empty() : Optional.of(rules.get(0));
    }
}
