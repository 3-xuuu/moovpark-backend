package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AffiliateReferralRepository extends JpaRepository<AffiliateReferral, Long> {

    Optional<AffiliateReferral> findByReferredTypeAndReferredRefId(
            AffiliateReferredType referredType, Integer referredRefId);

    boolean existsByReferredTypeAndReferredRefId(
            AffiliateReferredType referredType, Integer referredRefId);

    List<AffiliateReferral> findAllByAffiliateIdOrderByAttributedAtDesc(Long affiliateId);

    /**
     * Xoa referral "lead" tam (INVESTMENT) sau khi da co referral THAT (PARTNER)
     * cho cung nguoi — xem AdminInvestmentController#initializeCenter. Tranh 1
     * nguoi bi dem 2 lan trong dashboard doi tac (referrals.size()).
     */
    void deleteByReferredTypeAndReferredRefId(
            AffiliateReferredType referredType, Integer referredRefId);
}
