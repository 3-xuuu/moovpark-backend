package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Investment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvestmentRepository extends JpaRepository<Investment, Integer> {

    Optional<Investment> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Đếm deal đang mở (chưa khởi tạo tenant) của 1 sales — dùng để auto-gán cho nước có
     *  nhiều sales phụ trách (chọn người ít deal mở nhất). */
    long countByAssignedSalesIdAndPartnerIdIsNull(Long assignedSalesId);
}
