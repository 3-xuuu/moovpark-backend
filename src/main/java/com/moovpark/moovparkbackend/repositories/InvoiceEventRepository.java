package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvoiceEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceEventRepository extends JpaRepository<InvoiceEvent, Long> {
}
