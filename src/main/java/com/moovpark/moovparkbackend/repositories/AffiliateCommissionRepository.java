package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AffiliateCommissionRepository extends JpaRepository<AffiliateCommission, Long> {

    /**
     * Idempotency check trước khi accrue — DB đã có UNIQUE(source_type, source_ref_id,
     * COALESCE(period,'')) làm hàng rào cuối, query này chỉ tránh insert-rồi-catch.
     */
    Optional<AffiliateCommission> findBySourceTypeAndSourceRefIdAndPeriod(
            AffiliateCommissionSourceType sourceType, Long sourceRefId, String period);

    boolean existsByReferralIdAndSourceType(Long referralId, AffiliateCommissionSourceType sourceType);

    /** Đếm số kỳ đã trả cho 1 referral — dùng chặn trần recurringMonths của Luồng 2. */
    long countByReferralIdAndSourceType(Long referralId, AffiliateCommissionSourceType sourceType);

    List<AffiliateCommission> findAllByAffiliateIdOrderByCreatedAtDesc(Long affiliateId);

    List<AffiliateCommission> findAllByOrderByCreatedAtDesc();

    List<AffiliateCommission> findAllByStatusOrderByCreatedAtDesc(AffiliateCommissionStatus status);

    List<AffiliateCommission> findAllByAffiliateIdAndStatusOrderByCreatedAtDesc(
            Long affiliateId, AffiliateCommissionStatus status);

    /** Gom commission APPROVED cùng affiliate + cùng currency — nguồn cho 1 payout. */
    List<AffiliateCommission> findAllByAffiliateIdAndCurrencyAndStatus(
            Long affiliateId, String currency, AffiliateCommissionStatus status);

    /** Hoa hồng đang chờ duyệt — badge "cần xử lý" của trang admin. */
    long countByStatus(AffiliateCommissionStatus status);

    List<AffiliateCommission> findAllByPayoutId(Long payoutId);

    List<AffiliateCommission> findAllByPayoutIdIn(List<Long> payoutIds);

    /**
     * Hoa hồng phát sinh trong khoảng [from, to] — dòng tiền CHI RA của trang
     * /admin/system/revenue.
     *
     * WHY theo createdAt (lúc phát sinh) chứ không phải lúc PAID?
     *   Hoa hồng là nghĩa vụ phát sinh ngay khi khách trả tiền, dù MoovPark chi
     *   sau vài tuần. Xem theo createdAt cho biết "kỳ này gánh bao nhiêu hoa
     *   hồng", khớp cùng kỳ với doanh thu sinh ra nó. Trạng thái (HOLD/APPROVED/
     *   PAID) tách riêng ở tầng service để biết đã chi thật bao nhiêu.
     */
    List<AffiliateCommission> findAllByCreatedAtBetween(
            java.time.LocalDateTime from, java.time.LocalDateTime to);
}
