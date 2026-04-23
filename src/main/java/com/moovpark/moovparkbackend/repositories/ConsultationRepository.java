package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Consultation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConsultationRepository extends JpaRepository<Consultation, Integer> {
    
    @Query("SELECT c FROM Consultation c " +
           "WHERE c.partnerId = :partnerId " +
           "OR c.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId) " +
           "ORDER BY c.createdAt DESC")
    Page<Consultation> findAllByPartnerId(@Param("partnerId") int partnerId, Pageable pageable);
}
