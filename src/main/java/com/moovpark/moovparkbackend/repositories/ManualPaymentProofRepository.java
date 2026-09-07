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

    /** Hàng chờ duyệt của 1 center — tab admin. */
    List<ManualPaymentProof> findByPartnerIdAndStatusOrderBySubmittedAtAsc(
            Integer partnerId, ManualPaymentProofStatus status);

    /** Lịch sử nộp của 1 phụ huynh — màn app. */
    List<ManualPaymentProof> findByParentIdOrderBySubmittedAtDesc(Integer parentId);
}
