package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Integer> {

    List<Invoice> findByPartnerId(Integer partnerId);

    List<Invoice> findByRegistrationRequestId(Integer registrationRequestId);

    List<Invoice> findByPartnerIdAndStatus(Integer partnerId, InvoiceStatus status);

    @EntityGraph(attributePaths = {"registrationRequest", "bankInfo"})
    List<Invoice> findWithDetailsByPartnerId(Integer partnerId);
}
