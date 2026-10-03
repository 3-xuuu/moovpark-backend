package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PointLedgerEntryRepository extends JpaRepository<PointLedgerEntry, Integer> {

    Optional<PointLedgerEntry> findByIdempotencyKey(String idempotencyKey);

    List<PointLedgerEntry> findByWalletIdOrderByIdAsc(Integer walletId);
}
