package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentParentRequest;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface TalentParentRequestRepository extends JpaRepository<TalentParentRequest, Integer> {
    Page<TalentParentRequest> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId, Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from TalentParentRequest r where r.id = :id and r.partnerId = :partnerId")
    Optional<TalentParentRequest> findOwned(Integer id, Integer partnerId);
}
