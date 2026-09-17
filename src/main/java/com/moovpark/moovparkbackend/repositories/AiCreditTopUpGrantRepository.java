package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AiCreditTopUpGrant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;

public interface AiCreditTopUpGrantRepository extends JpaRepository<AiCreditTopUpGrant, Integer> {
    boolean existsByInvoiceId(Integer invoiceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM AiCreditTopUpGrant g WHERE g.rootPartnerId = :rootId " +
            "AND g.remainingCredits > 0 AND g.expiresAt > :now ORDER BY g.expiresAt, g.id")
    List<AiCreditTopUpGrant> lockSpendableFifo(@Param("rootId") Integer rootId,
                                               @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM AiCreditTopUpGrant g WHERE g.id = :id")
    java.util.Optional<AiCreditTopUpGrant> lockById(@Param("id") Integer id);

    @Query("SELECT COALESCE(SUM(g.remainingCredits), 0) FROM AiCreditTopUpGrant g " +
            "WHERE g.rootPartnerId = :rootId AND g.remainingCredits > 0 AND g.expiresAt > :now")
    Long availableCredits(@Param("rootId") Integer rootId, @Param("now") LocalDateTime now);
}
