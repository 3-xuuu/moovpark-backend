package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PointOrderRepository extends JpaRepository<PointOrder, Integer> {

    /** Khoá đơn khi huỷ — hai người bấm huỷ cùng lúc chỉ một lần đảo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PointOrder o WHERE o.id = :id")
    Optional<PointOrder> findByIdForUpdate(@Param("id") Integer id);

    Optional<PointOrder> findByRootPartnerIdAndRequestKey(Integer rootPartnerId, String requestKey);

    Optional<PointOrder> findByRootPartnerIdAndReceiptNo(Integer rootPartnerId, String receiptNo);

    List<PointOrder> findByStaffUserIdAndRootPartnerIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            Integer staffUserId, Integer rootPartnerId, LocalDateTime from, LocalDateTime to);

    /** Danh sách đơn cho màn Giao dịch (W4). {@code sellerNodeId} / {@code status} null = mọi. */
    @Query("""
            SELECT o FROM PointOrder o
            WHERE o.rootPartnerId = :rootId
              AND o.createdAt BETWEEN :from AND :to
              AND (:sellerNodeId IS NULL OR o.sellerNodeId = :sellerNodeId)
              AND (:status IS NULL OR o.status = :status)
              AND (:staffUserId IS NULL OR o.staffUserId = :staffUserId)
            ORDER BY o.createdAt DESC, o.id DESC
            """)
    org.springframework.data.domain.Page<PointOrder> search(
            @Param("rootId") Integer rootId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("sellerNodeId") Integer sellerNodeId,
            @Param("status") com.moovpark.moovparkbackend.models.enums.PointOrderStatus status,
            @Param("staffUserId") Integer staffUserId,
            org.springframework.data.domain.Pageable pageable);

    /** Bảng kê / báo cáo: mọi đơn ĐÃ HOÀN THÀNH trong kỳ, cũ trước. */
    @Query("""
            SELECT o FROM PointOrder o
            WHERE o.rootPartnerId = :rootId
              AND o.status = com.moovpark.moovparkbackend.models.enums.PointOrderStatus.COMPLETED
              AND o.createdAt BETWEEN :from AND :to
              AND (:sellerNodeId IS NULL OR o.sellerNodeId = :sellerNodeId)
            ORDER BY o.createdAt ASC, o.id ASC
            """)
    List<PointOrder> findCompleted(@Param("rootId") Integer rootId,
                                   @Param("from") LocalDateTime from,
                                   @Param("to") LocalDateTime to,
                                   @Param("sellerNodeId") Integer sellerNodeId);

    /** Bảng kê tách món bán PAID và quà REWARD. */
    @Query("""
            SELECT o FROM PointOrder o
            WHERE o.rootPartnerId = :rootId
              AND o.status = com.moovpark.moovparkbackend.models.enums.PointOrderStatus.COMPLETED
              AND o.pointType = :pointType
              AND o.createdAt BETWEEN :from AND :to
              AND (:sellerNodeId IS NULL OR o.sellerNodeId = :sellerNodeId)
            ORDER BY o.createdAt ASC, o.id ASC
            """)
    List<PointOrder> findCompletedByType(@Param("rootId") Integer rootId,
                                         @Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to,
                                         @Param("sellerNodeId") Integer sellerNodeId,
                                         @Param("pointType") com.moovpark.moovparkbackend.models.enums.PointType pointType);

    /** Báo cáo bán hàng: mọi đơn trong kỳ kể cả đã huỷ (đếm huỷ theo nhân viên), cũ trước. */
    @Query("""
            SELECT o FROM PointOrder o
            WHERE o.rootPartnerId = :rootId
              AND o.createdAt BETWEEN :from AND :to
              AND (:sellerNodeId IS NULL OR o.sellerNodeId = :sellerNodeId)
            ORDER BY o.createdAt ASC, o.id ASC
            """)
    List<PointOrder> findAllInRange(@Param("rootId") Integer rootId,
                                    @Param("from") LocalDateTime from,
                                    @Param("to") LocalDateTime to,
                                    @Param("sellerNodeId") Integer sellerNodeId);

    List<PointOrder> findTop20ByWalletIdOrderByCreatedAtDesc(Integer walletId);

    /** Điểm đã trừ bằng thẻ trong khoảng — hạn mức ngày của thẻ (W6). Đơn đã huỷ không tính. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT COALESCE(SUM(o.totalPoints), 0) FROM PointOrder o
            WHERE o.moovPassKeyId = :keyId AND o.status = com.moovpark.moovparkbackend.models.enums.PointOrderStatus.COMPLETED
              AND o.createdAt >= :from AND o.createdAt < :to
            """)
    long sumCardPointsBetween(@org.springframework.data.repository.query.Param("keyId") Integer keyId,
                              @org.springframework.data.repository.query.Param("from") java.time.LocalDateTime from,
                              @org.springframework.data.repository.query.Param("to") java.time.LocalDateTime to);

    @org.springframework.data.jpa.repository.Query("""
            SELECT o.moovPassKeyId, COALESCE(SUM(o.totalPoints), 0) FROM PointOrder o
            WHERE o.moovPassKeyId IN :keyIds
              AND o.status = com.moovpark.moovparkbackend.models.enums.PointOrderStatus.COMPLETED
              AND o.createdAt >= :from AND o.createdAt < :to
            GROUP BY o.moovPassKeyId
            """)
    List<Object[]> sumCardPointsBetweenByKeyIds(
            @Param("keyIds") java.util.Collection<Integer> keyIds,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
