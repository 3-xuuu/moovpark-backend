package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.GuestOrder;
import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GuestOrderRepository extends JpaRepository<GuestOrder, Integer> {

    Page<GuestOrder> findAllByPartnerId(Integer partnerId, Pageable pageable);

    Page<GuestOrder> findAllByPartnerIdAndStatus(Integer partnerId, GuestOrderStatus status, Pageable pageable);

    Optional<GuestOrder> findByOrderCode(String orderCode);

    List<GuestOrder> findAllByPartnerIdAndStatusIn(Integer partnerId, List<GuestOrderStatus> statuses);

    /** Kế toán xem yêu cầu xuất VAT, gộp cả cây (root + branch) — mirror EventRegistration. */
    List<GuestOrder> findAllByPartnerIdInAndInvoiceRequestedTrueOrderByCreatedAtDesc(List<Integer> partnerIds);

    /**
     * Khoá row TRƯỚC khi webhook tự động confirm — chống double-fire cấp
     * MoovPass 2 lần. Mirror RegistrationRequestRepository.findByIdForUpdate:
     * PHẢI là lần chạm DB đầu tiên tới row này trong transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM GuestOrder o WHERE o.id = :id")
    Optional<GuestOrder> findByIdForUpdate(@Param("id") Integer id);
}
