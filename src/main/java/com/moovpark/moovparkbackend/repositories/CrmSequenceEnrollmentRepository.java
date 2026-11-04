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

    /**
     * Lượt đúng trạng thái và đã tới hạn. Runner gọi hai lần: ACTIVE để tạo việc/thư, PAUSED để dọn lượt lỗi thời
     * (WON/LOST, GDPR, archive). Tách khỏi "mọi lượt đang mở" để một danh sách PAUSED lớn không chiếm hết batch 500 và
     * làm đói lượt ACTIVE.
     */
    @Query("SELECT e.id FROM CrmSequenceEnrollment e WHERE e.status = :status AND e.nextRunAt <= :now "
            + "ORDER BY e.nextRunAt ASC, e.id ASC")
    List<Long> findDueIdsByStatus(@Param("status") CrmSequenceEnrollmentStatus status,
                                  @Param("now") LocalDateTime now, Pageable pageable);

    /**
     * Lượt đã lỗi thời ở một trạng thái mở: khách WON/LOST, xoá GDPR, huỷ đăng ký/bounce/complaint, hoặc chuỗi bị archive.
     * KHÔNG lọc {@code nextRunAt}: một lượt ACTIVE hẹn 10 ngày sau vẫn phải đóng ngay khi khách WON/LOST, nếu không
     * partial unique index giữ khách đó và chặn đăng ký chuỗi mới. Các lượt đóng xong rời khỏi nhóm, tick sau lấy nhóm kế.
     */
    @Query("""
            SELECT e.id FROM CrmSequenceEnrollment e
            WHERE e.status = :status
              AND (e.contactId IN (
                       SELECT c.id FROM CrmContact c
                       WHERE c.erasedAt IS NOT NULL OR c.unsubscribedAt IS NOT NULL
                          OR c.bouncedAt IS NOT NULL OR c.complainedAt IS NOT NULL
                          OR c.stage IN (com.moovpark.moovparkbackend.models.enums.CrmStage.WON,
                                         com.moovpark.moovparkbackend.models.enums.CrmStage.LOST))
                   OR e.sequenceId IN (
                       SELECT s.id FROM CrmSequence s
                       WHERE s.status = com.moovpark.moovparkbackend.models.enums.CrmSequenceStatus.ARCHIVED))
            ORDER BY e.id ASC
            """)
    List<Long> findStaleIds(@Param("status") CrmSequenceEnrollmentStatus status, Pageable pageable);

    default List<Long> findStaleActiveIds(Pageable pageable) {
        return findStaleIds(CrmSequenceEnrollmentStatus.ACTIVE, pageable);
    }

    default List<Long> findStalePausedIds(Pageable pageable) {
        return findStaleIds(CrmSequenceEnrollmentStatus.PAUSED, pageable);
    }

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
