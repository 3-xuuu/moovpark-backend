package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PointOrderRepository extends JpaRepository<PointOrder, Integer> {

    /** Khoá đơn khi huỷ — hai người bấm huỷ cùng lúc chỉ một lần đảo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PointOrder o WHERE o.id = :id")
    Optional<PointOrder> findByIdForUpdate(@Param("id") Integer id);

    Optional<PointOrder> findByRootPartnerIdAndRequestKey(Integer rootPartnerId, String requestKey);

    List<PointOrder> findByStaffUserIdAndRootPartnerIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            Integer staffUserId, Integer rootPartnerId, LocalDateTime from, LocalDateTime to);
}
