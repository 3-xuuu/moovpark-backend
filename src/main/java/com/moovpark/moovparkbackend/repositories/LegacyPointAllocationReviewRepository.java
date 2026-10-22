package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.LegacyPointAllocationReview;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LegacyPointAllocationReviewRepository extends JpaRepository<LegacyPointAllocationReview,Integer> {
    List<LegacyPointAllocationReview> findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(Integer walletId);
}
