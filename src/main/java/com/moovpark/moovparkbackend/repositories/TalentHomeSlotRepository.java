package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentHomeSlot;
import com.moovpark.moovparkbackend.models.enums.TalentHomeSlotStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TalentHomeSlotRepository extends JpaRepository<TalentHomeSlot, Integer> {

    long countByStatusAndEndsAtAfter(TalentHomeSlotStatus status, LocalDateTime now);

    @Query("select s.jobPostId from TalentHomeSlot s where s.status = 'ACTIVE' and s.endsAt > :now")
    List<Integer> activeJobPostIds(@Param("now") LocalDateTime now);

    Optional<TalentHomeSlot> findFirstByJobPostIdAndStatusIn(Integer jobPostId, Collection<TalentHomeSlotStatus> statuses);

    /** Suất đang chờ / chạy của một tổ chức gốc và mọi chi nhánh của nó (giới hạn đa dạng tính theo tổ chức, ví cũng tính theo gốc). */
    @Query("""
            select count(s) from TalentHomeSlot s where s.status in :statuses
            and (s.partnerId = :rootId or s.partnerId in (select p.id from Partner p where p.parentId = :rootId))
            """)
    long countLiveInTenant(@Param("rootId") Integer rootId, @Param("statuses") Collection<TalentHomeSlotStatus> statuses);

    long countByStatus(TalentHomeSlotStatus status);

    /** Số người chờ đứng trước: sớm hơn, hoặc cùng thời điểm nhưng id nhỏ hơn (cùng thứ tự với promoteNext). */
    @Query("""
            select count(s) from TalentHomeSlot s where s.status = 'WAITING'
            and (s.queuedAt < :queuedAt or (s.queuedAt = :queuedAt and s.id < :id))
            """)
    long countWaitingAhead(@Param("queuedAt") LocalDateTime queuedAt, @Param("id") Integer id);

    /** Tin không còn PUBLISHED (đóng, từ chối, gỡ chờ duyệt, hết hạn đã đóng): trả suất đang chạy về kho. */
    @Modifying
    @Query("""
            update TalentHomeSlot s set s.status = 'ENDED', s.endsAt = :now where s.status = 'ACTIVE'
            and s.jobPostId in (select j.id from JobPost j where j.status <> com.moovpark.moovparkbackend.models.enums.JobPostStatus.PUBLISHED)
            """)
    int endForUnpublished(@Param("now") LocalDateTime now);

    @Modifying
    @Query("""
            update TalentHomeSlot s set s.status = 'CANCELLED' where s.status = 'WAITING'
            and s.jobPostId in (select j.id from JobPost j where j.status <> com.moovpark.moovparkbackend.models.enums.JobPostStatus.PUBLISHED)
            """)
    int cancelWaitingForUnpublished();

    boolean existsByJobPostIdAndStatusAndEndsAtAfter(Integer jobPostId, TalentHomeSlotStatus status, LocalDateTime now);

    List<TalentHomeSlot> findByPartnerIdAndStatusInOrderByQueuedAtAsc(Integer partnerId, Collection<TalentHomeSlotStatus> statuses);

    List<TalentHomeSlot> findByStatusOrderByQueuedAtAscIdAsc(TalentHomeSlotStatus status, Pageable pageable);

    long countByStatusAndQueuedAtBefore(TalentHomeSlotStatus status, LocalDateTime queuedAt);

    @Modifying
    @Query("update TalentHomeSlot s set s.status = 'ENDED' where s.status = 'ACTIVE' and s.endsAt <= :now")
    int endDue(@Param("now") LocalDateTime now);
}
