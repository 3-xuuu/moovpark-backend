package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvoiceSubscriptionRepository extends JpaRepository<InvoiceSubscription, Integer> {

    // Unique constraint check — idempotency cho VNPay callback
    Optional<InvoiceSubscription> findByOrderId(String orderId);

    boolean existsByOrderId(String orderId);
}
