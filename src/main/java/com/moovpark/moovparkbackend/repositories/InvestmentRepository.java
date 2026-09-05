package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Investment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvestmentRepository extends JpaRepository<Investment, Integer> {

    Optional<Investment> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Investment> findByDocusignEnvelopeId(String envelopeId);

    /** Đếm deal ĐANG LÀM (SUBMITTED/VERIFIED) của 1 sales — dùng cho auto-gán (chọn
     *  người ít deal mở nhất). DRAFT bỏ hoang và REJECTED không phải việc đang làm,
     *  không tính vào tải — xem PORTAL_FLOW_HARDENING_PLAN.md mục P6. */
    long countByAssignedSalesIdAndStatusIn(Long assignedSalesId, java.util.Collection<String> statuses);
}
