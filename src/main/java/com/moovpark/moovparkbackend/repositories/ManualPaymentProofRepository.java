package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ManualPaymentProofRepository extends JpaRepository<ManualPaymentProof, Integer> {

    boolean existsBySourceTypeAndSourceRefId(TuitionPaymentSourceType sourceType,Integer sourceRefId);

    /**
     * Khoá row TRƯỚC khi confirm/reject — mirror
     * {@code MoovPassTopUpRequestRepository.findByIdForUpdate}. PHẢI là lần
     * chạm DB đầu tiên tới row này trong transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ManualPaymentProof p WHERE p.id = :id")
    Optional<ManualPaymentProof> findByIdForUpdate(@Param("id") Integer id);

    /** Mirror partial unique index DB — trả lỗi rõ ràng trước khi đụng constraint. */
    boolean existsBySourceTypeAndSourceRefIdAndStatus(
            TuitionPaymentSourceType sourceType, Integer sourceRefId, ManualPaymentProofStatus status);

    /**
     * Hàng chờ duyệt — lọc theo CHỦ TÀI KHOẢN nhận tiền, KHÔNG phải partner của nguồn.
     * Zone chưa khai STK riêng thì tiền vào STK root → proof rơi vào hàng chờ của root,
     * vì chỉ root xem được sao kê tài khoản đó (xem V20260907_04).
     */
    /** Đợt C màn Giao dịch: theo partner NGUỒN (khác hàng chờ duyệt theo chủ STK). */
    List<ManualPaymentProof> findByPartnerIdInOrderBySubmittedAtDesc(java.util.Collection<Integer> partnerIds);

    /** Cờ "đang có ảnh chờ duyệt" cho nhiều khoản cùng lúc. */
    List<ManualPaymentProof> findBySourceTypeAndSourceRefIdInAndStatus(
            TuitionPaymentSourceType sourceType, java.util.Collection<Integer> sourceRefIds,
            ManualPaymentProofStatus status);

    /** Đợt B: scope = chủ STK ∈ (partner + zone con) — root thấy cả proof zone tự thu. */
    List<ManualPaymentProof> findByBankOwnerPartnerIdInOrderBySubmittedAtDesc(java.util.Collection<Integer> owners);

    List<ManualPaymentProof> findByBankOwnerPartnerIdInAndStatusOrderBySubmittedAtDesc(
            java.util.Collection<Integer> owners, ManualPaymentProofStatus status);

    long countByBankOwnerPartnerIdInAndStatus(java.util.Collection<Integer> owners, ManualPaymentProofStatus status);

    List<ManualPaymentProof> findByBankOwnerPartnerIdAndStatusOrderBySubmittedAtAsc(
            Integer bankOwnerPartnerId, ManualPaymentProofStatus status);

    /**
     * TC-C-10: staff of the branch that created the charge must see the proof even when the
     * money landed in the root's bank account. Scope by the source partner, not by bank owner.
     */
    List<ManualPaymentProof> findByPartnerIdInAndStatusOrderBySubmittedAtAsc(
            java.util.Collection<Integer> partnerIds, ManualPaymentProofStatus status);

    List<ManualPaymentProof> findByPartnerIdInAndStatusOrderBySubmittedAtDesc(
            java.util.Collection<Integer> partnerIds, ManualPaymentProofStatus status);

    long countByPartnerIdInAndStatus(java.util.Collection<Integer> partnerIds, ManualPaymentProofStatus status);

    /** Lịch sử nộp của 1 phụ huynh — màn app. */
    List<ManualPaymentProof> findByParentIdOrderBySubmittedAtDesc(Integer parentId);
}
