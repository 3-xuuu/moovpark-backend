package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentWallet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TalentWalletRepository extends JpaRepository<TalentWallet, Integer> {

    Optional<TalentWallet> findByRootPartnerId(Integer rootPartnerId);

    /**
     * Tạo ví nếu chưa có. WHY {@code ON CONFLICT DO NOTHING} thay vì bắt lỗi trùng khoá: ở Postgres một lỗi UNIQUE làm hỏng cả
     * transaction đang chạy, nên không thể "bắt rồi đọc lại" (xem {@code PointWalletRepository.insertIfAbsent}).
     */
    @Modifying
    @Query(value = """
            INSERT INTO talent_wallets (root_partner_id, currency_code)
            VALUES (:rootPartnerId, :currencyCode)
            ON CONFLICT (root_partner_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("rootPartnerId") Integer rootPartnerId, @Param("currencyCode") String currencyCode);

    /** Ví đang ở hoặc dưới ngưỡng "sắp hết" mà chưa được nhắc trong đợt này — job nhắc nạp thêm. */
    @Query("""
            SELECT w FROM TalentWallet w
            WHERE w.currencyCode = :currency AND w.balance <= :threshold AND w.lowBalanceNotifiedAt IS NULL
            """)
    List<TalentWallet> findLowUnnotified(@Param("currency") String currency, @Param("threshold") long threshold);

    /**
     * Ví lệch sổ (đối soát): số dư khác tổng {@code amount} của sổ.
     */
    @Query("""
            SELECT w.id FROM TalentWallet w
            WHERE w.balance <> (SELECT COALESCE(SUM(e.amount), 0) FROM TalentWalletLedgerEntry e WHERE e.walletId = w.id)
            ORDER BY w.id
            """)
    List<Integer> findWalletIdsOutOfBalance();
}
