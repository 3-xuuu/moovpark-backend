package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AiCreditTopUpGrant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiCreditTopUpGrantRepository extends JpaRepository<AiCreditTopUpGrant, Integer> {
    boolean existsByInvoiceId(Integer invoiceId);
}
