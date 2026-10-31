package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CrmMessageRepository extends JpaRepository<CrmMessage, Integer> {

    interface CampaignStatsRow {
        Integer getCampaignId();
        long getTotal();
        long getQueued();
        long getSentOnly();
        long getDelivered();
        long getBounced();
        long getComplained();
        long getFailed();
        long getOpened();
        long getClicked();
        long getUnsubscribed();
    }

    Optional<CrmMessage> findByProviderId(String providerId);

    List<CrmMessage> findByContactIdOrderByCreatedAtDesc(Integer contactId);

    /**
     * Một trang thư của khách cho dòng thời gian. Sắp theo đúng mốc timeline hiển thị (giờ gửi, chưa gửi thì giờ tạo);
     * sắp theo {@code createdAt} sẽ lệch thứ tự khi gộp với ghi chú và việc.
     */
    @Query(value = """
            SELECT m FROM CrmMessage m
            WHERE m.contactId = :contactId
            ORDER BY COALESCE(m.sentAt, m.createdAt) DESC, m.id DESC
            """,
            countQuery = "SELECT COUNT(m) FROM CrmMessage m WHERE m.contactId = :contactId")
    Page<CrmMessage> findTimelinePage(@Param("contactId") Integer contactId, Pageable pageable);

    /** Ghép thư trả lời về thư gốc qua token trong địa chỉ {@code r+<token>@reply...}. */
    Optional<CrmMessage> findByReplyToken(String replyToken);

    /** Dự phòng khi địa chỉ Reply-To mất token: ghép qua header In-Reply-To. Chỉ xét thư ta GỬI. */
    Optional<CrmMessage> findFirstByMessageIdAndDirection(String messageId, CrmMessageDirection direction);

    /**
     * Luồng ưu tiên của outbox: thư 1-1 (và sau này thư của chuỗi) đến hạn gửi, id nhỏ trước.
     * WHY sắp theo id thay vì createdAt: id tăng theo thời gian tạo, và khớp thứ tự của chỉ mục từng phần
     * {@code idx_crm_messages_outbox_priority}, nên lấy lô tiếp theo không phải sắp xếp lại cả hàng đợi.
     */
    @Query("""
            SELECT m.id FROM CrmMessage m
            WHERE m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND m.campaignId IS NULL
              AND (m.nextAttemptAt IS NULL OR m.nextAttemptAt <= :now)
            ORDER BY m.id ASC
            """)
    List<Integer> findDuePriorityIds(@Param("now") LocalDateTime now, Pageable pageable);

    /** Luồng chiến dịch của outbox (đi qua {@code CrmCampaignThrottle}). Cùng lý do sắp theo id như luồng ưu tiên. */
    @Query("""
            SELECT m.id FROM CrmMessage m
            WHERE m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND m.campaignId IS NOT NULL
              AND (m.nextAttemptAt IS NULL OR m.nextAttemptAt <= :now)
            ORDER BY m.id ASC
            """)
    List<Integer> findDueCampaignIds(@Param("now") LocalDateTime now, Pageable pageable);

    /** Số thư chiến dịch đã gửi từ mốc {@code since} có một trong các trạng thái đã cho. */
    @Query("""
            SELECT COUNT(m) FROM CrmMessage m
            WHERE m.campaignId IS NOT NULL
              AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.sentAt >= :since
              AND m.status IN :statuses
            """)
    long countCampaignMailSince(@Param("since") LocalDateTime since, @Param("statuses") java.util.Collection<CrmMessageStatus> statuses);

    /**
     * Giành quyền gửi một thư: chỉ một lần chạy thắng được dòng này (0 dòng = thư đã được lần chạy khác lấy).
     * WHY UPDATE có điều kiện thay vì đọc rồi ghi: hai node chạy job cùng lúc không gửi trùng một thư,
     * cùng cách {@code LeadRepository.claimIfUnassigned}. Đẩy {@code nextAttemptAt} ra sau 5 phút làm "khoá thuê":
     * nếu tiến trình chết giữa chừng, thư tự được thử lại sau đó. {@code claimedAt} cho biết thư đang được gửi thật
     * (huỷ chiến dịch không đụng tới những thư này); outbox xoá nó khi gửi xong hoặc thất bại.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.nextAttemptAt = :leaseUntil, m.claimedAt = :now, m.attempts = m.attempts + 1
            WHERE m.id = :id
              AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND (m.nextAttemptAt IS NULL OR m.nextAttemptAt <= :now)
            """)
    int claimForSending(@Param("id") Integer id,
                        @Param("now") LocalDateTime now,
                        @Param("leaseUntil") LocalDateTime leaseUntil);

    long countByStatus(CrmMessageStatus status);

    // Đếm cho chấm điểm khách (CrmScoreService): mỗi loại tín hiệu một con số, tính lại từ dữ liệu, không cộng dồn.
    long countByContactIdAndDirectionAndOpenedAtIsNotNull(Integer contactId, CrmMessageDirection direction);

    long countByContactIdAndDirectionAndClickedAtIsNotNull(Integer contactId, CrmMessageDirection direction);

    long countByContactIdAndDirectionAndFromAddress(Integer contactId, CrmMessageDirection direction, String fromAddress);

    long countByContactIdAndDirectionAndFromAddressNot(Integer contactId, CrmMessageDirection direction, String fromAddress);

    List<CrmMessage> findByCampaignId(Integer campaignId);

    /** Gom số liệu của cả trang chiến dịch trong một câu SQL, tránh 9-10 COUNT cho từng chiến dịch. */
    @Query(value = """
            SELECT m.campaign_id AS "campaignId",
                   COUNT(*) AS "total",
                   COUNT(*) FILTER (WHERE m.status = 'QUEUED') AS "queued",
                   COUNT(*) FILTER (WHERE m.status = 'SENT') AS "sentOnly",
                   COUNT(*) FILTER (WHERE m.status = 'DELIVERED') AS "delivered",
                   COUNT(*) FILTER (WHERE m.status = 'BOUNCED') AS "bounced",
                   COUNT(*) FILTER (WHERE m.status = 'COMPLAINED') AS "complained",
                   COUNT(*) FILTER (WHERE m.status = 'FAILED') AS "failed",
                   COUNT(*) FILTER (WHERE m.opened_at IS NOT NULL) AS "opened",
                   COUNT(*) FILTER (WHERE m.clicked_at IS NOT NULL) AS "clicked",
                   COUNT(*) FILTER (WHERE c.unsubscribed_at IS NOT NULL) AS "unsubscribed"
            FROM crm_messages m
            JOIN crm_contacts c ON c.id = m.contact_id
            WHERE m.campaign_id IN :campaignIds
            GROUP BY m.campaign_id
            """, nativeQuery = true)
    List<CampaignStatsRow> summarizeCampaigns(@Param("campaignIds") java.util.Collection<Integer> campaignIds);

    long countByCampaignId(Integer campaignId);

    long countByCampaignIdAndStatus(Integer campaignId, CrmMessageStatus status);

    long countByCampaignIdAndOpenedAtIsNotNull(Integer campaignId);

    long countByCampaignIdAndClickedAtIsNotNull(Integer campaignId);

    /**
     * Huỷ các thư chiến dịch chưa gửi. Trả về số thư bị huỷ.
     *
     * <p>WHY bỏ qua thư vừa được outbox giành ({@code claimedAt} còn trong hạn thuê): thư đó có thể đã nằm trên đường
     * tới Resend. Đánh dấu "đã huỷ" cho một thư thật ra đã đi sẽ làm báo cáo nói sai. Outbox tự kiểm lại trạng thái
     * chiến dịch ngay trước khi gọi Resend và tự đánh dấu những thư đó, nên không thư nào bị bỏ sót.</p>
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.FAILED,
                   m.lastError = :reason, m.failureCode = 'CAMPAIGN_CANCELLED', m.nextAttemptAt = NULL
            WHERE m.campaignId = :campaignId
              AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND (m.claimedAt IS NULL OR m.claimedAt <= :leaseCutoff)
            """)
    int failQueuedOfCampaign(@Param("campaignId") Integer campaignId, @Param("reason") String reason,
                             @Param("leaseCutoff") LocalDateTime leaseCutoff);

    /**
     * Thư đã được giành nhưng quá hạn thuê mà chưa có kết quả (tiến trình gửi chết giữa chừng) và còn lượt thử:
     * nhả ra để gửi lại. Idempotency-Key của Resend giữ 24 giờ nên gửi lại không tạo thư trùng.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.claimedAt = NULL
            WHERE m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND m.claimedAt IS NOT NULL AND m.claimedAt <= :leaseCutoff
              AND m.attempts < :maxAttempts
            """)
    int releaseExpiredLeases(@Param("leaseCutoff") LocalDateTime leaseCutoff, @Param("maxAttempts") int maxAttempts);

    /** Như {@link #releaseExpiredLeases} nhưng đã hết lượt thử: đánh dấu FAILED thay vì để kẹt mãi. */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.FAILED,
                   m.failureCode = 'MAX_ATTEMPTS', m.lastError = :reason, m.nextAttemptAt = NULL, m.claimedAt = NULL
            WHERE m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND m.claimedAt IS NOT NULL AND m.claimedAt <= :leaseCutoff
              AND m.attempts >= :maxAttempts
            """)
    int failExpiredLeases(@Param("leaseCutoff") LocalDateTime leaseCutoff, @Param("maxAttempts") int maxAttempts,
                          @Param("reason") String reason);

    /** Số khách của chiến dịch đã huỷ đăng ký (tính hiện tại, kể cả huỷ từ thư của chiến dịch khác). */
    @Query("""
            SELECT COUNT(c) FROM CrmContact c
            WHERE c.unsubscribedAt IS NOT NULL
              AND c.id IN (SELECT m.contactId FROM CrmMessage m WHERE m.campaignId = :campaignId)
            """)
    long countUnsubscribedAmong(@Param("campaignId") Integer campaignId);

    // ───────── UPDATE có mục tiêu cho webhook ─────────
    // Webhook không được lưu cả entity: outbox có thể đang ghi trạng thái gửi cho cùng thư, và webhook lặp/sai thứ tự
    // phải cho cùng kết quả. Mỗi hàm chỉ đổi đúng một cột (hoặc trạng thái) và chỉ khi điều kiện còn đúng.

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.DELIVERED
            WHERE m.id = :id AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.SENT
            """)
    int markDelivered(@Param("id") Integer id);

    /** Bounced / complained / failed ghi đè trạng thái cũ vô điều kiện: trạng thái xấu không bị trạng thái tốt đến muộn ghi đè. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.status = :status WHERE m.id = :id")
    int overwriteStatus(@Param("id") Integer id, @Param("status") CrmMessageStatus status);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.openedAt = :at WHERE m.id = :id AND m.openedAt IS NULL")
    int markOpened(@Param("id") Integer id, @Param("at") LocalDateTime at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.clickedAt = :at WHERE m.id = :id AND m.clickedAt IS NULL")
    int markClicked(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /** Message-ID do máy chủ gửi cấp, chỉ biết sau khi gửi; lưu một lần để ghép In-Reply-To khi khách trả lời. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.messageId = :messageId WHERE m.id = :id AND m.messageId IS NULL")
    int adoptMessageId(@Param("id") Integer id, @Param("messageId") String messageId);
}
