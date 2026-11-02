package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface CrmAccountRepository extends JpaRepository<CrmAccount, Integer>, JpaSpecificationExecutor<CrmAccount> {

    Optional<CrmAccount> findByPartnerId(Integer partnerId);

    List<CrmAccount> findByPartnerIdIn(java.util.Collection<Integer> partnerIds);

    /** Có thể trả nhiều dòng (không có ràng buộc duy nhất theo tên); lấy cái cũ nhất cho ổn định. */
    List<CrmAccount> findByCountryAndNameKeyOrderByIdAsc(String country, String nameKey);
}
