package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.UnappliedPayment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;

@Repository
public interface UnappliedPaymentRepository extends JpaRepository<UnappliedPayment, Integer> {

    /** Dedupe webhook gửi lại — khớp unique index {@code uq_unapplied_payment_intent_txn}. */
    boolean existsByIntentIdAndTransactionId(Long intentId, String transactionId);

    boolean existsByIntentIdAndTransactionIdIsNull(Long intentId);

    Page<UnappliedPayment> findByPartnerIdInAndStatusOrderByCreatedAtDesc(
            Collection<Integer> partnerIds, String status, Pageable pageable);

    Page<UnappliedPayment> findByPartnerIdInOrderByCreatedAtDesc(
            Collection<Integer> partnerIds, Pageable pageable);

    long countByPartnerIdInAndStatus(Collection<Integer> partnerIds, String status);
}
