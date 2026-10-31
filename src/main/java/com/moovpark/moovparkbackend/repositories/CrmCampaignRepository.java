package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmCampaign;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface CrmCampaignRepository extends JpaRepository<CrmCampaign, Integer> {

    List<CrmCampaign> findAllByOrderByCreatedAtDesc(Pageable pageable);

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

    /** Huỷ chiến dịch nếu nó còn đang chờ hoặc đang gửi. 0 dòng = đã xong hoặc đã huỷ trước đó (huỷ lại không làm gì). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmCampaign c
            SET c.status = com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.CANCELLED,
                c.cancelledAt = :now, c.cancelledByUserId = :actorUserId
            WHERE c.id = :id
              AND c.status IN (com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.QUEUED,
                               com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus.SENDING)
            """)
    int cancelIfActive(@Param("id") Integer id, @Param("now") LocalDateTime now, @Param("actorUserId") Integer actorUserId);
}
