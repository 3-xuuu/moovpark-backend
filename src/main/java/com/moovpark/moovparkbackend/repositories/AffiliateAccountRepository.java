package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AffiliateAccountRepository extends JpaRepository<AffiliateAccount, Long> {

    Optional<AffiliateAccount> findByCode(String code);

    boolean existsByCode(String code);

    Optional<AffiliateAccount> findByReferrerTypeAndReferrerRefId(
            AffiliateReferrerType referrerType, Integer referrerRefId);

    List<AffiliateAccount> findAllByOrderByCreatedAtDesc();
}
