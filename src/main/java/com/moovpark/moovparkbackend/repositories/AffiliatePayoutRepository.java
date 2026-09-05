package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliatePayout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AffiliatePayoutRepository extends JpaRepository<AffiliatePayout, Long> {

    List<AffiliatePayout> findAllByOrderByCreatedAtDesc();

    /** Payout DRAFT chờ chuyển khoản + xác nhận — badge "cần xử lý" của trang admin. */
    long countByStatus(String status);

    /** Lịch sử chi tiền của 1 đối tác — dashboard tự xem của chính họ. */
    List<AffiliatePayout> findAllByAffiliateIdOrderByCreatedAtDesc(Long affiliateId);
}
