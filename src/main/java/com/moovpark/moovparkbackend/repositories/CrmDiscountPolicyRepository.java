package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmDiscountPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CrmDiscountPolicyRepository extends JpaRepository<CrmDiscountPolicy, Integer> {

    /** Dòng khớp CHÍNH XÁC (kể cả null) để admin sửa thay vì tạo trùng. */
    @Query("""
            SELECT p FROM CrmDiscountPolicy p
            WHERE ((:country IS NULL AND p.country IS NULL) OR p.country = :country)
              AND ((:planId IS NULL AND p.planId IS NULL) OR p.planId = :planId)
            """)
    Optional<CrmDiscountPolicy> findExact(@Param("country") String country, @Param("planId") Integer planId);

    /**
     * Một câu cho mọi gói của báo giá: khung của nước + khung toàn cầu, và khung riêng gói + khung mọi gói. Service
     * chọn dòng cụ thể nhất trong bộ nhớ, tránh N+1 khi báo giá nhiều dòng.
     */
    @Query("""
            SELECT p FROM CrmDiscountPolicy p
            WHERE (p.country = :country OR p.country IS NULL)
              AND (p.planId IN :planIds OR p.planId IS NULL)
            """)
    List<CrmDiscountPolicy> findApplicableForPlans(@Param("country") String country,
                                                   @Param("planIds") Collection<Integer> planIds);
}
