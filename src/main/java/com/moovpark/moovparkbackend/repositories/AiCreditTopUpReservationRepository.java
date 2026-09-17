package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AiCreditTopUpReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AiCreditTopUpReservationRepository extends JpaRepository<AiCreditTopUpReservation, Integer> {
    Optional<AiCreditTopUpReservation> findByReferenceKey(String referenceKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM AiCreditTopUpReservation r WHERE r.referenceKey = :ref")
    Optional<AiCreditTopUpReservation> lockByReferenceKey(@Param("ref") String referenceKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM AiCreditTopUpReservation r WHERE r.rootPartnerId = :rootId " +
            "AND r.status = 'ACTIVE' AND r.expiresAt <= :now")
    List<AiCreditTopUpReservation> lockExpired(@Param("rootId") Integer rootId,
                                               @Param("now") LocalDateTime now);
}
