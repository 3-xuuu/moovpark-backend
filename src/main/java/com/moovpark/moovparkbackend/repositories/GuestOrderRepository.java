package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.GuestOrder;
import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GuestOrderRepository extends JpaRepository<GuestOrder, Integer> {

    Page<GuestOrder> findAllByPartnerId(Integer partnerId, Pageable pageable);

    Page<GuestOrder> findAllByPartnerIdAndStatus(Integer partnerId, GuestOrderStatus status, Pageable pageable);

    Optional<GuestOrder> findByOrderCode(String orderCode);

    List<GuestOrder> findAllByPartnerIdAndStatusIn(Integer partnerId, List<GuestOrderStatus> statuses);
}
