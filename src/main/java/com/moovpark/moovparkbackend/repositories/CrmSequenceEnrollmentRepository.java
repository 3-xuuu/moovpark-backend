package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmSequenceEnrollment;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CrmSequenceEnrollmentRepository extends JpaRepository<CrmSequenceEnrollment, Long> {

    /** Khoá dòng lượt trong transaction của runner/hành động người dùng; hai bên xử lý lần lượt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM CrmSequenceEnrollment e WHERE e.id = :id")
    Optional<CrmSequenceEnrollment> lockById(@Param("id") Long id);

    /**
     * Quét cả ACTIVE lẫn PAUSED để đóng lượt đã lỗi thời (WON/LOST, xoá GDPR, archive). Runner chỉ tạo việc cho ACTIVE.
     */
    @Query("SELECT e.id FROM CrmSequenceEnrollment e WHERE e.status IN :statuses "
            + "ORDER BY e.nextRunAt ASC, e.id ASC")
    List<Long> findIdsByStatusIn(@Param("statuses") Collection<CrmSequenceEnrollmentStatus> statuses,
                                 Pageable pageable);

    List<CrmSequenceEnrollment> findByContactIdInAndStatusIn(Collection<Integer> contactIds,
                                                             Collection<CrmSequenceEnrollmentStatus> statuses);

    long countBySequenceId(Integer sequenceId);

    @Modifying
    @Query("UPDATE CrmSequenceEnrollment e SET e.status = com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.ACTIVE, "
            + "e.pauseReason = NULL, e.pausedAt = NULL, e.pausedUntil = NULL, e.updatedAt = :now "
            + "WHERE e.status = com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.PAUSED "
            + "AND e.pauseReason = com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason.AUTO_REPLY "
            + "AND e.pausedUntil <= :now")
    int resumeAutoPaused(@Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE CrmSequenceEnrollment e SET e.status = com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.PAUSED, "
            + "e.pauseReason = com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason.AUTO_REPLY, "
            + "e.pausedAt = :at, e.pausedUntil = :until, e.updatedAt = :at "
            + "WHERE e.contactId = :contactId AND e.status = "
            + "com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.ACTIVE")
    int pauseOpenForAutoReply(@Param("contactId") Integer contactId, @Param("at") LocalDateTime at,
                              @Param("until") LocalDateTime until);

    @Modifying
    @Query("UPDATE CrmSequenceEnrollment e SET e.status = com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.STOPPED, "
            + "e.closeReason = :reason, e.closedAt = :at, e.updatedAt = :at, "
            + "e.pauseReason = NULL, e.pausedAt = NULL, e.pausedUntil = NULL "
            + "WHERE e.contactId = :contactId AND e.status IN "
            + "(com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.ACTIVE, "
            + "com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.PAUSED)")
    int stopOpenForContact(@Param("contactId") Integer contactId,
                           @Param("reason") com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason reason,
                           @Param("at") LocalDateTime at);

    @Modifying
    @Query("UPDATE CrmSequenceEnrollment e SET e.status = com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.STOPPED, "
            + "e.closeReason = :reason, e.closedAt = :at, e.updatedAt = :at, "
            + "e.pauseReason = NULL, e.pausedAt = NULL, e.pausedUntil = NULL "
            + "WHERE e.contactId IN (SELECT c.id FROM CrmContact c WHERE c.accountId = :accountId) "
            + "AND e.status IN "
            + "(com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.ACTIVE, "
            + "com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.PAUSED)")
    int stopOpenForAccount(@Param("accountId") Integer accountId,
                           @Param("reason") com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason reason,
                           @Param("at") LocalDateTime at);

    @Modifying
    @Query("UPDATE CrmSequenceEnrollment e SET e.status = com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.STOPPED, "
            + "e.closeReason = :reason, e.closedAt = :at, e.updatedAt = :at, "
            + "e.pauseReason = NULL, e.pausedAt = NULL, e.pausedUntil = NULL "
            + "WHERE e.sequenceId = :sequenceId AND e.status IN "
            + "(com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.ACTIVE, "
            + "com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus.PAUSED)")
    int stopOpenForSequence(@Param("sequenceId") Integer sequenceId,
                            @Param("reason") com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason reason,
                            @Param("at") LocalDateTime at);
}
