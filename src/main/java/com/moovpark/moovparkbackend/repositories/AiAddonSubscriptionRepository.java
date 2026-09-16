package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AiAddonSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AiAddonSubscriptionRepository extends JpaRepository<AiAddonSubscription, Integer> {

    /**
     * Ví credit của 1 root. UNIQUE ở schema nên tối đa 1 row.
     *
     * KHÔNG lọc {@code status}/hạn ở đây: hết hạn là trạng thái tính theo thời điểm,
     * để {@link AiAddonSubscription#isActiveOn} quyết định. Lọc bằng query sẽ khiến
     * caller không phân biệt được "chưa từng mua" với "đã mua nhưng hết hạn" — hai
     * thứ cần hiển thị khác nhau khi khách hỏi vì sao hết credit.
     */
    Optional<AiAddonSubscription> findByRootPartnerId(Integer rootPartnerId);
}
