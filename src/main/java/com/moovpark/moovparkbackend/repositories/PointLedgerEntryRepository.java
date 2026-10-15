package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

@Repository
public interface PointLedgerEntryRepository extends JpaRepository<PointLedgerEntry, Integer> {

    Optional<PointLedgerEntry> findByIdempotencyKey(String idempotencyKey);

    List<PointLedgerEntry> findByWalletIdOrderByIdAsc(Integer walletId);

    /** Lịch sử ví trên app (W3) — 50 dòng mới nhất. */
    List<PointLedgerEntry> findTop50ByWalletIdOrderByIdDesc(Integer walletId);

    /** Dòng REDEEM của một đơn tiêu điểm ({@code ref_id} = point_orders.id). */
    Optional<PointLedgerEntry> findFirstByWalletIdAndEntryTypeAndRefId(
            Integer walletId, com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType entryType, Integer refId);

    List<PointLedgerEntry> findTop100ByWalletIdOrderByIdDesc(Integer walletId);

    /** Batch lookup for reward-gift statements; {@code ref_id} is the point order id. */
    List<PointLedgerEntry> findByEntryTypeAndRefIdIn(
            com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType entryType,
            Collection<Integer> refIds);
}
