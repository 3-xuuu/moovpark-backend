package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmCampaign;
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

public interface CrmCampaignRepository extends JpaRepository<CrmCampaign, Integer> {

    List<CrmCampaign> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /**
     * Khoá dòng chiến dịch cho tới hết transaction. Sửa/xoá/hẹn giờ phải đọc bằng hàm này: nếu không, một entity DRAFT
     * cũ có thể ghi đè status/queued_at mà job vừa đổi, làm thư đã xếp hàng chạy dưới trạng thái DRAFT.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CrmCampaign c WHERE c.id = :id")
    Optional<CrmCampaign> findByIdForUpdate(@Param("id") Integer id);

    /** Tạo nháp lặp với cùng khoá: trả lại chiến dịch cũ thay vì tạo thêm. */
    java.util.Optional<CrmCampaign> findByClientRequestId(String clientRequestId);

    /** Hẹn giờ lặp với cùng khoá: trả lại chiến dịch đã đặt lịch thay vì đặt hai lần. */
    java.util.Optional<CrmCampaign> findByScheduleRequestId(String scheduleRequestId);

    /** Các chiến dịch DRAFT đã tới giờ hẹn UTC, cũ nhất trước. Job lấy một lô nhỏ mỗi lần chạy. */
    @Query(value = """
            SELECT id FROM crm_campaigns
            WHERE status = 'DRAFT' AND scheduled_at IS NOT NULL AND scheduled_at <= :now
            ORDER BY scheduled_at, id
            LIMIT :limit
            """, nativeQuery = true)
    List<Integer> findDueScheduledIds(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * Giành quyền xếp hàng một chiến dịch DRAFT. 0 dòng = node khác đã giành hoặc chiến dịch không còn DRAFT.
     * Cùng mẫu UPDATE có điều kiện với outbox: hai job chạy cùng lúc không tạo hai bộ thư.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmCampaign c
            SET c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.QUEUED,
                c.queuedAt = :queuedAt,
                c.scheduledAt = :scheduledAtUtc
            WHERE c.id = :id
              AND c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.DRAFT
            """)
    int markQueuedIfDraft(@Param("id") Integer id, @Param("queuedAt") LocalDateTime queuedAt,
                          @Param("scheduledAtUtc") LocalDateTime scheduledAtUtc);

    /** Như trên nhưng chỉ khi đã tới giờ hẹn UTC; job hẹn giờ dùng để không gửi sớm. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmCampaign c
            SET c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.QUEUED,
                c.queuedAt = :queuedAt
            WHERE c.id = :id
              AND c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.DRAFT
              AND c.scheduledAt IS NOT NULL
              AND c.scheduledAt <= :dueUtc
            """)
    int markQueuedIfDue(@Param("id") Integer id, @Param("queuedAt") LocalDateTime queuedAt,
                        @Param("dueUtc") LocalDateTime dueUtc);

    /** Bỏ hẹn giờ khi không xếp hàng được (người nhận lệch, mẫu bị lưu trữ...): giữ DRAFT cho người dùng sửa. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmCampaign c
            SET c.scheduledAt = NULL, c.scheduleRequestId = NULL
            WHERE c.id = :id
              AND c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.DRAFT
            """)
    int clearSchedule(@Param("id") Integer id);

    /**
     * Chiến dịch có thư trong lô sắp gửi chuyển QUEUED sang SENDING và ghi mốc bắt đầu (chỉ lần đầu).
     * SENDING đã có sẵn trong CHECK constraint của {@code crm_campaigns.status} nên không cần đổi cột.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmCampaign c
            SET c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.SENDING,
                c.startedAt = COALESCE(c.startedAt, :now)
            WHERE c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.QUEUED
              AND c.id IN (SELECT m.campaignId FROM CrmMessage m WHERE m.id IN :messageIds)
            """)
    int markStarted(@Param("messageIds") Collection<Integer> messageIds, @Param("now") LocalDateTime now);

    /**
     * Chuyển sang DONE các chiến dịch không còn thư nào chờ gửi. Outbox gọi cuối mỗi lần chạy.
     *
     * <p>WHY ở outbox chứ không ở API đọc như bản cũ: chiến dịch không ai mở xem thì sẽ kẹt QUEUED mãi, và một lệnh GET
     * không nên ghi dữ liệu.</p>
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE crm_campaigns c SET status = 'DONE', completed_at = :now
            WHERE c.status IN ('QUEUED', 'SENDING')
              AND NOT EXISTS (SELECT 1 FROM crm_messages m WHERE m.campaign_id = c.id AND m.status = 'QUEUED')
            """, nativeQuery = true)
    int completeFinished(@Param("now") LocalDateTime now);

    /** Huỷ chiến dịch nếu còn nháp, đang chờ hoặc đang gửi. 0 dòng = đã xong/đã huỷ trước đó (huỷ lại không làm gì). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmCampaign c
            SET c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.CANCELLED,
                c.cancelledAt = :now, c.cancelledByUserId = :actorUserId,
                c.scheduledAt = NULL,
                c.scheduleRequestId = NULL
            WHERE c.id = :id
              AND c.status IN (com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.DRAFT,
                               com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.QUEUED,
                               com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.SENDING)
            """)
    int cancelIfActive(@Param("id") Integer id, @Param("now") LocalDateTime now, @Param("actorUserId") Integer actorUserId);
}
