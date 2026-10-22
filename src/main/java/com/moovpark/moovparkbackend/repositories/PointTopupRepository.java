package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointTopup;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PointTopupRepository extends JpaRepository<PointTopup, Integer> {

    org.springframework.data.domain.Page<PointTopup> findByRootPartnerIdAndChannelOrderByIdAsc(
            Integer rootPartnerId, com.moovpark.moovparkbackend.models.enums.PointTopupChannel channel,
            org.springframework.data.domain.Pageable pageable);

    /**
     * Khoá dòng nạp trước khi áp tiền — mirror {@code MoovPassTopUpRequestRepository.findByIdForUpdate}.
     * Phải là lần chạm DB đầu tiên tới dòng này trong transaction, nếu không L1 cache trả bản cũ.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PointTopup t WHERE t.id = :id")
    Optional<PointTopup> findByIdForUpdate(@Param("id") Integer id);

    Optional<PointTopup> findByRootPartnerIdAndRequestKey(Integer rootPartnerId, String requestKey);

    Optional<PointTopup> findByRootPartnerIdAndReceiptNo(Integer rootPartnerId, String receiptNo);

    List<PointTopup> findTop50ByWalletIdOrderByCreatedAtDesc(Integer walletId);

    /** Chốt ca: lần nạp tại quầy nhân viên này đã thu trong ngày. */
    List<PointTopup> findByCreatedByUserIdAndRootPartnerIdAndChannelAndStatusAndPaidAtBetween(
            Integer createdByUserId, Integer rootPartnerId,
            com.moovpark.moovparkbackend.models.enums.PointTopupChannel channel,
            com.moovpark.moovparkbackend.models.enums.PointTopupStatus status,
            java.time.LocalDateTime from, java.time.LocalDateTime to);

    /** Lần nạp đã thu tiền trong kỳ (W4: màn Giao dịch, báo cáo; §7.17: kèm lần đã huỷ vì nạp nhầm). */
    org.springframework.data.domain.Page<PointTopup> findByRootPartnerIdAndStatusInAndPaidAtBetweenOrderByPaidAtDesc(
            Integer rootPartnerId, java.util.Collection<com.moovpark.moovparkbackend.models.enums.PointTopupStatus> statuses,
            java.time.LocalDateTime from, java.time.LocalDateTime to,
            org.springframework.data.domain.Pageable pageable);

    /** [Σ tiền nạp, số lần nạp] đã thu trong kỳ. */
    @Query("""
            SELECT COALESCE(SUM(t.amount), 0), COUNT(t) FROM PointTopup t
            WHERE t.rootPartnerId = :rootId
              AND t.status = com.moovpark.moovparkbackend.models.enums.PointTopupStatus.PAID
              AND t.channel <> com.moovpark.moovparkbackend.models.enums.PointTopupChannel.CREDIT
              AND t.paidAt BETWEEN :from AND :to
            """)
    List<Object[]> paidTotals(@Param("rootId") Integer rootId,
                              @Param("from") java.time.LocalDateTime from,
                              @Param("to") java.time.LocalDateTime to);

    /** Lần nạp còn treo tạo trước mốc — job dọn lần nạp PENDING (W5b). */
    @org.springframework.data.jpa.repository.Query("""
            SELECT t.id FROM PointTopup t WHERE t.status = :status AND t.createdAt < :before ORDER BY t.id
            """)
    List<Integer> findIdsByStatusCreatedBefore(
            @org.springframework.data.repository.query.Param("status") com.moovpark.moovparkbackend.models.enums.PointTopupStatus status,
            @org.springframework.data.repository.query.Param("before") java.time.LocalDateTime before);

    /** Ví đã có lần nạp thành công chưa — chiến dịch "chỉ lần nạp đầu" (W6). */
    boolean existsByWalletIdAndStatus(Integer walletId, com.moovpark.moovparkbackend.models.enums.PointTopupStatus status);

    boolean existsByIdAndStatus(Integer id, com.moovpark.moovparkbackend.models.enums.PointTopupStatus status);
}
