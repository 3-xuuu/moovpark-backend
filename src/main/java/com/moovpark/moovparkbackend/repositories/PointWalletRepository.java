package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PointWalletRepository extends JpaRepository<PointWallet, Integer> {

    Optional<PointWallet> findByRootPartnerIdAndOwnerTypeAndOwnerId(
            Integer rootPartnerId, PointWalletOwnerType ownerType, Integer ownerId);

    /**
     * Tạo ví nếu chưa có. WHY {@code ON CONFLICT DO NOTHING} thay vì bắt lỗi trùng khoá: hai yêu cầu
     * cùng lúc cho cùng một người (mở app + nạp tại quầy) đều thấy "chưa có ví". Ở Postgres một lỗi
     * UNIQUE làm hỏng cả transaction đang chạy, nên không thể "bắt rồi đọc lại" — câu lệnh này không
     * bao giờ lỗi, bên chậm hơn chỉ không chèn gì.
     */
    @Modifying
    @Query(value = """
            INSERT INTO point_wallets (root_partner_id, owner_type, owner_id)
            VALUES (:rootPartnerId, :ownerType, :ownerId)
            ON CONFLICT (root_partner_id, owner_type, owner_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("rootPartnerId") Integer rootPartnerId,
                       @Param("ownerType") String ownerType,
                       @Param("ownerId") Integer ownerId);

    /** Ví của nhiều chủ cùng loại ở một tổ hợp — màn tìm khách, batch không N+1. */
    java.util.List<PointWallet> findByRootPartnerIdAndOwnerTypeAndOwnerIdIn(
            Integer rootPartnerId, PointWalletOwnerType ownerType, java.util.Collection<Integer> ownerIds);

    /**
     * Điểm đang lưu hành của một tổ hợp (W4): [Σ điểm nạp, Σ điểm thưởng, số ví]. Σ điểm nạp × mệnh giá =
     * tiền tổ hợp đang nợ khách (§3.1).
     */
    @Query("""
            SELECT COALESCE(SUM(w.paidBalance), 0), COALESCE(SUM(w.bonusBalance), 0), COUNT(w)
            FROM PointWallet w WHERE w.rootPartnerId = :rootId
            """)
    java.util.List<Object[]> outstanding(@Param("rootId") Integer rootId);

    /**
     * Ví lệch sổ (job đối soát W5b): số dư điểm nạp / thưởng khác tổng {@code paid_delta} / {@code bonus_delta} của sổ,
     * hoặc số dư thưởng khác tổng điểm còn lại của các lô. Lô quá hạn chưa dọn vẫn tính — số dư chỉ giảm lúc dọn lô.
     */
    @org.springframework.data.jpa.repository.Query("""
            SELECT w.id FROM PointWallet w
            WHERE w.paidBalance <> (SELECT COALESCE(SUM(e.paidDelta), 0) FROM PointLedgerEntry e WHERE e.walletId = w.id)
               OR w.bonusBalance <> (SELECT COALESCE(SUM(e.bonusDelta), 0) FROM PointLedgerEntry e WHERE e.walletId = w.id)
               OR w.bonusBalance <> (SELECT COALESCE(SUM(l.remainingPoints), 0) FROM PointBonusLot l WHERE l.walletId = w.id)
            ORDER BY w.id
            """)
    java.util.List<Integer> findWalletIdsOutOfBalance();
}
