package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MoovPassTopUpRequestRepository extends JpaRepository<MoovPassTopUpRequest, Integer> {

    /**
     * Khoá row TRƯỚC khi webhook đọc/ghi — mirror
     * {@code TuitionChargeRepository.findByIdForUpdate}. PHẢI là lần chạm DB
     * đầu tiên tới row này trong transaction (đúng thứ tự lock intent → domain
     * row đã dùng ở mọi applier khác, xem
     * {@code MoovPassTopUpServiceImpl.applyOnlinePayment}).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM MoovPassTopUpRequest r WHERE r.id = :id")
    Optional<MoovPassTopUpRequest> findByIdForUpdate(@Param("id") Integer id);

    /**
     * 1 thẻ chỉ có tối đa 1 request đang SỐNG (PENDING chờ duyệt, hoặc APPROVED
     * chờ trả tiền) — mirror partial unique index
     * {@code ux_moovpass_topup_active_per_key}. Dùng để trả lỗi rõ ràng trước
     * khi đụng constraint DB.
     */
    boolean existsByMoovPassKeyIdAndStatusIn(Integer moovPassKeyId, List<MoovPassTopUpRequestStatus> statuses);

    /** Lịch sử xin nạp buổi của 1 phụ huynh — màn app. */
    List<MoovPassTopUpRequest> findByParentIdOrderByRequestedAtDesc(Integer parentId);

    /** Lan nap buoi DA THU TIEN trong mot khoang — nguon tinh hoa hong tai tuc. */
    List<MoovPassTopUpRequest> findByPartnerIdInAndStatusAndPaidAtBetween(
            List<Integer> partnerIds, MoovPassTopUpRequestStatus status,
            java.time.LocalDateTime from, java.time.LocalDateTime to);

    /** Hàng chờ duyệt — tab admin: node của người duyệt + chi nhánh/khu con (P4.6). */
    List<MoovPassTopUpRequest> findByPartnerIdInAndStatusOrderByRequestedAtAsc(
            java.util.Collection<Integer> partnerIds, MoovPassTopUpRequestStatus status);
}
