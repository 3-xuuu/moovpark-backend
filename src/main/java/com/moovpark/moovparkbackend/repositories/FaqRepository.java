package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Faq;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FaqRepository extends JpaRepository<Faq, Integer> {
    
    /** Lấy danh sách FAQ hoạt động của một Partner, sắp xếp theo thứ tự. */
    List<Faq> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);
    
    /** Lấy tất cả FAQ của một Partner (cho Admin). */
    List<Faq> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);
}
