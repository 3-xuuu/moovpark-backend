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

    /** Như {@link #findTimelinePage} nhưng theo con trỏ thời gian (mốc không muộn hơn {@code before}), không đếm tổng. */
    @Query("""
            SELECT m FROM CrmMessage m
            WHERE m.contactId = :contactId AND COALESCE(m.sentAt, m.createdAt) < :before
            ORDER BY COALESCE(m.sentAt, m.createdAt) DESC, m.id DESC
            """)
    org.springframework.data.domain.Slice<CrmMessage> findTimelineBefore(@Param("contactId") Integer contactId,
                                                                       @Param("before") java.time.LocalDateTime before, Pageable pageable);

    /** Mọi thư đúng bằng mốc này (các dòng đồng giờ với con trỏ, để ranh giới trang không bỏ sót dòng nào). */
    @Query("""
            SELECT m FROM CrmMessage m
            WHERE m.contactId = :contactId AND COALESCE(m.sentAt, m.createdAt) = :at
            """)
    java.util.List<CrmMessage> findTimelineAt(@Param("contactId") Integer contactId, @Param("at") java.time.LocalDateTime at);

    /** Thư khách gửi tới mới nhất, bỏ thư tự động (vắng mặt, bounce): khối Focus "khách đang chờ trả lời". */
    @Query("""
            SELECT m FROM CrmMessage m
            WHERE m.contactId = :contactId AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.IN
              AND m.fromAddress <> 'inbound-auto'
            ORDER BY COALESCE(m.sentAt, m.createdAt) DESC, m.id DESC
            """)
    java.util.List<CrmMessage> findLatestInbound(@Param("contactId") Integer contactId, Pageable pageable);

    /**
     * Có thư/tin 1-1 ta GỬI (hoặc đang xếp hàng gửi) cho khách sau mốc này chưa, tức đã trả lời khách chưa. Thư chiến dịch KHÔNG
     * tính: một bản tin gửi hàng loạt không trả lời câu hỏi của khách.
     */
    @Query("""
            SELECT COUNT(m) > 0 FROM CrmMessage m
            WHERE m.contactId = :contactId AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.campaignId IS NULL
              AND m.sequenceEnrollmentId IS NULL
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED,
                               com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.SENT,
                               com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.DELIVERED)
              AND COALESCE(m.sentAt, m.createdAt) > :after
            """)
    boolean existsOutboundAfter(@Param("contactId") Integer contactId, @Param("after") java.time.LocalDateTime after);

    /** Thư 1-1 hẹn giờ sớm nhất chưa gửi của khách. */
    @Query("""
            SELECT MIN(m.scheduledAt) FROM CrmMessage m
            WHERE m.contactId = :contactId AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND m.campaignId IS NULL AND m.sequenceEnrollmentId IS NULL AND m.scheduledAt IS NOT NULL
            """)
    java.time.LocalDateTime earliestScheduled(@Param("contactId") Integer contactId);

    /** Thư chiến dịch khách đã nhận, mới nhất trước (khối "chiến dịch đã nhận"). */
    java.util.List<CrmMessage> findByContactIdAndCampaignIdIsNotNullOrderByCreatedAtDesc(Integer contactId, Pageable pageable);

    /** Ghép thư trả lời về thư gốc qua token trong địa chỉ {@code r+<token>@reply...}. */
    Optional<CrmMessage> findByReplyToken(String replyToken);

    /** Dự phòng khi địa chỉ Reply-To mất token: ghép qua header In-Reply-To. Chỉ xét thư ta GỬI. */
    Optional<CrmMessage> findFirstByMessageIdAndDirection(String messageId, CrmMessageDirection direction);

    /** Một truy vấn cho cả chuỗi References thay vì mỗi Message-ID một lần. */
    java.util.List<CrmMessage> findByMessageIdInAndDirection(java.util.Collection<String> messageIds, CrmMessageDirection direction);

    /**
     * Luồng ưu tiên của outbox: thư 1-1 đến hạn gửi, id nhỏ trước. Thư của chuỗi có làn riêng sau làn này; nếu không loại
     * {@code sequence_enrollment_id}, thư tự động sẽ chen trước và làm chậm thư nhân viên vừa bấm gửi.
     * WHY sắp theo id thay vì createdAt: id tăng theo thời gian tạo, và khớp thứ tự của chỉ mục từng phần
     * {@code idx_crm_messages_outbox_priority}, nên lấy lô tiếp theo không phải sắp xếp lại cả hàng đợi.
     */
    @Query("""
            SELECT m.id FROM CrmMessage m
            WHERE m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND m.campaignId IS NULL
              AND m.sequenceEnrollmentId IS NULL
              AND (m.nextAttemptAt IS NULL OR m.nextAttemptAt <= :now)
            ORDER BY m.id ASC
            """)
    List<Integer> findDuePriorityIds(@Param("now") LocalDateTime now, Pageable pageable);

    /** Luồng thư tự động của chuỗi: sau 1-1, trước chiến dịch. */
    @Query("""
            SELECT m.id FROM CrmMessage m
            WHERE m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
              AND m.campaignId IS NULL
              AND m.sequenceEnrollmentId IS NOT NULL
              AND (m.nextAttemptAt IS NULL OR m.nextAttemptAt <= :now)
            ORDER BY m.id ASC
            """)
    List<Integer> findDueSequenceIds(@Param("now") LocalDateTime now, Pageable pageable);

    /**
     * Số thư tự động của một sales trong ngày: đếm thư đã xếp hàng lẫn đã đi. Thư FAILED/CANCELLED không tính vì không
     * rời hệ thống. {@code COALESCE(sent_at, created_at)} để thư xếp hàng hôm qua nhưng gửi hôm nay vẫn vào hạn mức hôm nay.
     */
    @Query("""
            SELECT COUNT(m) FROM CrmMessage m
            WHERE m.sequenceEnrollmentId IS NOT NULL
              AND m.sentByUserId = :ownerUserId
              AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.status IN :statuses
              AND COALESCE(m.sentAt, m.createdAt) >= :since
            """)
    long countSequenceMailForOwnerSince(@Param("ownerUserId") Integer ownerUserId,
                                        @Param("since") LocalDateTime since,
                                        @Param("statuses") java.util.Collection<CrmMessageStatus> statuses);

    /** Mốc thư chiến dịch gần nhất của khách (đã gửi hoặc đang chờ), null nếu chưa có. Dùng cho trần 7 ngày. */
    @Query("""
            SELECT MAX(COALESCE(m.sentAt, m.createdAt)) FROM CrmMessage m
            WHERE m.contactId = :contactId AND m.campaignId IS NOT NULL
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED,
                               com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.SENT,
                               com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.DELIVERED,
                               com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.BOUNCED,
                               com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.COMPLAINED)
            """)
    LocalDateTime latestCampaignMailAt(@Param("contactId") Integer contactId);

    /** Có thư khách gửi tới sau mốc này: veto cuối trước khi gửi thư tự động. */
    @Query("""
            SELECT COUNT(m) > 0 FROM CrmMessage m
            WHERE m.contactId = :contactId
              AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.IN
              AND COALESCE(m.sentAt, m.createdAt) > :after
            """)
    boolean existsInboundAfter(@Param("contactId") Integer contactId, @Param("after") LocalDateTime after);

    /** Thư đi gần nhất có Message-ID (bỏ chiến dịch) để bước REPLY nối đúng luồng. */
    @Query("""
            SELECT m FROM CrmMessage m
            WHERE m.contactId = :contactId
              AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.campaignId IS NULL AND m.messageId IS NOT NULL
            ORDER BY COALESCE(m.sentAt, m.createdAt) DESC, m.id DESC
            """)
    List<CrmMessage> findLatestOutboundWithMessageId(@Param("contactId") Integer contactId, Pageable pageable);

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

    /** Ghi id nhà cung cấp ngay sau khi tin đi (xem outbox Zalo): dấu hiệu "đã gửi, chỉ còn ghi trạng thái". */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.providerId = :providerId WHERE m.id = :id AND m.providerId IS NULL")
    int recordProviderId(@Param("id") Integer id, @Param("providerId") String providerId);

    /** Lúc tin của kênh đến gần nhất của khách: mốc mở cửa sổ trả lời. Null nếu chưa có tin nào. */
    @Query("""
            SELECT MAX(COALESCE(m.sentAt, m.createdAt)) FROM CrmMessage m
            WHERE m.contactId = :contactId AND m.channel = :channel
              AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.IN
            """)
    LocalDateTime lastInboundAt(@Param("contactId") Integer contactId, @Param("channel") String channel);

    /** Thư 1-1 của một người còn QUEUED và chưa bị outbox giành, gần giờ gửi nhất trước. */
    @Query("""
            SELECT m FROM CrmMessage m
            WHERE m.sentByUserId = :userId AND m.campaignId IS NULL AND m.sequenceEnrollmentId IS NULL
              AND m.claimedAt IS NULL
              AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
            ORDER BY m.nextAttemptAt ASC NULLS FIRST, m.id ASC
            """)
    List<CrmMessage> findPending(@Param("userId") Integer userId, Pageable pageable);

    Optional<CrmMessage> findBySentByUserIdAndClientRequestId(Integer sentByUserId, String clientRequestId);

    /** Số thư 1-1 người này đã xếp hàng hoặc gửi từ mốc {@code since} (không tính thư đã huỷ): trần gửi mỗi ngày. */
    @Query("""
            SELECT COUNT(m) FROM CrmMessage m
            WHERE m.sentByUserId = :userId AND m.campaignId IS NULL
              AND m.sequenceEnrollmentId IS NULL
              AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.status <> com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.CANCELLED
              AND m.createdAt >= :since
            """)
    long countOneToOneSince(@Param("userId") Integer userId, @Param("since") LocalDateTime since);

    /** Khách đã từng nhận một thư của ta thành công (gửi đi và không bị trả về): điều kiện khi cầu dao đang dừng. */
    @Query("""
            SELECT COUNT(m) > 0 FROM CrmMessage m
            WHERE m.contactId = :contactId
              AND m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.status IN (com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.SENT,
                               com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.DELIVERED)
            """)
    boolean hasDeliveredTo(@Param("contactId") Integer contactId);

    /** Các Message-ID gần nhất trong luồng của khách (cả thư đến lẫn thư đi), mới nhất trước: gốc của header References. */
    @Query("""
            SELECT m.messageId FROM CrmMessage m
            WHERE m.contactId = :contactId AND m.messageId IS NOT NULL ORDER BY m.id DESC
            """)
    List<String> recentMessageIds(@Param("contactId") Integer contactId, Pageable pageable);

    /**
     * Huỷ một thư 1-1 còn đang chờ: chỉ khi nó vẫn QUEUED và outbox CHƯA giành nó (claimedAt trống). So sánh và ghi là một
     * câu UPDATE nên người bấm Hoàn tác và outbox không thể cùng thắng: thua thì 0 dòng và thư đã đi.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.CANCELLED
            WHERE m.id = :id AND m.sentByUserId = :userId AND m.campaignId IS NULL
              AND m.sequenceEnrollmentId IS NULL AND m.claimedAt IS NULL
              AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
            """)
    int cancelIfQueued(@Param("id") Integer id, @Param("userId") Integer userId);

    // Đếm cho chấm điểm khách (CrmScoreService): mỗi loại tín hiệu một con số, tính lại từ dữ liệu, không cộng dồn.
    long countByContactIdAndDirectionAndClickedAtIsNotNull(Integer contactId, CrmMessageDirection direction);

    long countByContactIdAndDirectionAndFromAddress(Integer contactId, CrmMessageDirection direction, String fromAddress);

    long countByContactIdAndDirectionAndFromAddressNot(Integer contactId, CrmMessageDirection direction, String fromAddress);

    List<CrmMessage> findByCampaignId(Integer campaignId);

    /**
     * Khách đã nhận hoặc đang chờ nhận thư chiến dịch từ mốc {@code since} (trần tần suất 1 khách/7 ngày). Đếm cả
     * thư đã rời hệ thống ({@code sent_at}) lẫn thư QUEUED vừa xếp hàng, để hai chiến dịch liền nhau không cùng gửi.
     */
    @Query("""
            SELECT DISTINCT m.contactId FROM CrmMessage m
            WHERE m.campaignId IS NOT NULL
              AND m.contactId IN :contactIds
              AND (m.sentAt >= :since
                   OR (m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
                       AND m.createdAt >= :since))
            """)
    List<Integer> findCampaignRecipientsSince(@Param("since") LocalDateTime since,
                                              @Param("contactIds") java.util.Collection<Integer> contactIds);

    /** Như trên cho thư TỰ ĐỘNG của chuỗi: chiến dịch không gửi cho khách vừa nhận thư chuỗi trong 7 ngày (Phase 7b). */
    @Query("""
            SELECT DISTINCT m.contactId FROM CrmMessage m
            WHERE m.sequenceEnrollmentId IS NOT NULL
              AND m.contactId IN :contactIds
              AND (m.sentAt >= :since
                   OR (m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.QUEUED
                       AND m.createdAt >= :since))
            """)
    List<Integer> findSequenceRecipientsSince(@Param("since") LocalDateTime since,
                                              @Param("contactIds") java.util.Collection<Integer> contactIds);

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
                   COUNT(*) FILTER (WHERE m.unsubscribed_at IS NOT NULL) AS "unsubscribed"
            FROM crm_messages m
            WHERE m.campaign_id IN :campaignIds
            GROUP BY m.campaign_id
            """, nativeQuery = true)
    List<CampaignStatsRow> summarizeCampaigns(@Param("campaignIds") java.util.Collection<Integer> campaignIds);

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

    // ───────── UPDATE có mục tiêu cho webhook ─────────
    // Webhook không được lưu cả entity: outbox có thể đang ghi trạng thái gửi cho cùng thư, và webhook lặp/sai thứ tự
    // phải cho cùng kết quả. Mỗi hàm chỉ đổi đúng một cột (hoặc trạng thái) và chỉ khi điều kiện còn đúng.

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.DELIVERED,
                   m.deliveredAt = :at
            WHERE m.id = :id AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.SENT
            """)
    int markDelivered(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /**
     * Resend báo thư bị trễ (nhà cung cấp hộp thư chưa nhận, Resend thử lại tới 14 giờ rồi mới bounce). Chỉ ghi mốc, không
     * đổi trạng thái: thư vẫn là SENT. Chỉ khi thư chưa có kết quả nào, để sự kiện đến muộn không đè lên DELIVERED.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.delayedAt = :at
            WHERE m.id = :id AND m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.SENT
              AND m.delayedAt IS NULL
            """)
    int markDelayed(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /** Khách trả lời thư này (chỉ lần đầu). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.repliedAt = :at WHERE m.id = :id AND m.repliedAt IS NULL")
    int markReplied(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /**
     * Khiếu nại spam là trạng thái xấu nhất nên ghi vô điều kiện. Các trạng thái xấu KHÁC không được đè lên nó:
     * cầu dao đếm khiếu nại theo {@code status = COMPLAINED}, nên một sự kiện bounce đến muộn mà đè mất COMPLAINED sẽ
     * làm khiếu nại tụt khỏi tỷ lệ và cầu dao có thể đóng dù thật sự có người báo spam.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.COMPLAINED,
                   m.complainedAt = :at
            WHERE m.id = :id
            """)
    int markComplained(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /** Thư không gửi được (phía nhà cung cấp). Không đè lên BOUNCED hay COMPLAINED: hai trạng thái đó nói nhiều hơn. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.FAILED,
                   m.failedAt = :at, m.reasonCode = :reason, m.providerDetail = :detail
            WHERE m.id = :id
              AND m.status NOT IN (com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.BOUNCED,
                                   com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.COMPLAINED)
            """)
    int markFailed(@Param("id") Integer id, @Param("at") LocalDateTime at, @Param("reason") String reason,
                   @Param("detail") String detail);

    /**
     * Bounce, kèm loại bounce để cầu dao chỉ đếm bounce vĩnh viễn. Không đè lên COMPLAINED (xem {@link #markComplained});
     * loại bounce cũng không bị ghi, vì thư đó không còn là thư bounce.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.BOUNCED,
                   m.bounceType = :bounceType, m.bounceSubtype = :subType, m.reasonCode = :reason,
                   m.providerDetail = :detail, m.bouncedAt = :at
            WHERE m.id = :id
              AND m.status <> com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.COMPLAINED
            """)
    int markBounced(@Param("id") Integer id, @Param("bounceType") String bounceType, @Param("subType") String subType,
                    @Param("reason") String reason, @Param("detail") String detail, @Param("at") LocalDateTime at);

    /**
     * Ghi lần mở đầu tiên. Giữ mốc SỚM NHẤT (không chỉ "lần đầu nhận được"): một thư có thể được suy ra là đã mở từ lượt bấm
     * link hoặc từ thư trả lời trước khi sự kiện {@code email.opened} thật đến muộn; mốc thật sớm hơn phải thắng.
     * Webhook lặp có cùng mốc thì không đổi gì.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.openedAt = :at WHERE m.id = :id AND (m.openedAt IS NULL OR m.openedAt > :at)")
    int markOpened(@Param("id") Integer id, @Param("at") LocalDateTime at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.clickedAt = :at WHERE m.id = :id AND m.clickedAt IS NULL")
    int markClicked(@Param("id") Integer id, @Param("at") LocalDateTime at);

    /** Message-ID do máy chủ gửi cấp, chỉ biết sau khi gửi; lưu một lần để ghép In-Reply-To khi khách trả lời. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE CrmMessage m SET m.messageId = :messageId WHERE m.id = :id AND m.messageId IS NULL")
    int adoptMessageId(@Param("id") Integer id, @Param("messageId") String messageId);

    /**
     * Ghi nhận huỷ đăng ký vào thư chiến dịch {@code campaignId} của khách (chỉ lần đầu). Số liệu huỷ của chiến dịch
     * đếm theo cột này chứ không theo "khách nào đang huỷ", nếu không một khách huỷ sau chiến dịch A bị tính cho cả B.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE CrmMessage m SET m.unsubscribedAt = :at
            WHERE m.contactId = :contactId AND m.campaignId = :campaignId AND m.unsubscribedAt IS NULL
            """)
    int markUnsubscribedInCampaign(@Param("contactId") Integer contactId, @Param("campaignId") Integer campaignId,
                                   @Param("at") LocalDateTime at);

    /**
     * Link huỷ đời cũ (v1) và huỷ trực tiếp không mang mã chiến dịch: ghi vào thư chiến dịch GẦN NHẤT của khách, vì đó
     * là thư nhiều khả năng đã gây ra việc huỷ. Chỉ khi khách chưa có thư nào mang dấu huỷ, để bấm lại không đổi gì.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE crm_messages SET unsubscribed_at = :at
            WHERE id = (SELECT id FROM crm_messages
                        WHERE contact_id = :contactId AND campaign_id IS NOT NULL
                        ORDER BY created_at DESC, id DESC LIMIT 1)
              AND NOT EXISTS (SELECT 1 FROM crm_messages WHERE contact_id = :contactId AND unsubscribed_at IS NOT NULL)
            """, nativeQuery = true)
    int markUnsubscribedInLatestCampaign(@Param("contactId") Integer contactId, @Param("at") LocalDateTime at);

    /**
     * Link huỷ của thư tự động: ghi vào thư GẦN NHẤT của đúng lượt chuỗi đó, để số liệu huỷ tính đúng bước/chuỗi. Chỉ
     * lần đầu, bấm lại không đổi mốc.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE crm_messages SET unsubscribed_at = :at
            WHERE id = (SELECT id FROM crm_messages
                        WHERE sequence_enrollment_id = :enrollmentId AND contact_id = :contactId
                          AND status IN ('SENT', 'DELIVERED', 'BOUNCED', 'COMPLAINED')
                        ORDER BY COALESCE(sent_at, created_at) DESC, id DESC LIMIT 1)
              AND unsubscribed_at IS NULL
            """, nativeQuery = true)
    int markUnsubscribedInSequence(@Param("enrollmentId") Long enrollmentId, @Param("contactId") Integer contactId,
                                   @Param("at") LocalDateTime at);

    interface WindowCounts {
        long getSent();
        long getHardBounced();
        long getComplained();
    }

    /**
     * Số thư OUT đã rời hệ thống từ mốc {@code since} (cả 1:1 lẫn chiến dịch), trong đó bao nhiêu bounce VĨNH VIỄN và
     * bao nhiêu bị báo spam. Một câu SQL cho cả ba số; cầu dao gọi mỗi vài giây.
     */
    @Query("""
            SELECT COUNT(m) AS sent,
                   COUNT(CASE WHEN m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.BOUNCED
                                   AND m.bounceType = 'Permanent' THEN 1 END) AS hardBounced,
                   COUNT(CASE WHEN m.status = com.moovpark.moovparkbackend.models.enums.CrmMessageStatus.COMPLAINED THEN 1 END) AS complained
            FROM CrmMessage m
            WHERE m.direction = com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT
              AND m.sentAt >= :since
              AND m.status IN :statuses
            """)
    WindowCounts windowCounts(@Param("since") LocalDateTime since, @Param("statuses") java.util.Collection<CrmMessageStatus> statuses);
}
