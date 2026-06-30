package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.FranchiseInquiry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FranchiseInquiryRepository extends JpaRepository<FranchiseInquiry, Integer> {

    // Gom ca lead cua zone con (giong ConsultationRepository) → root xem het.
    @Query("SELECT f FROM FranchiseInquiry f " +
           "WHERE f.partnerId = :partnerId " +
           "OR f.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId) " +
           "ORDER BY f.createdAt DESC")
    Page<FranchiseInquiry> findAllByPartnerId(@Param("partnerId") int partnerId, Pageable pageable);
}
