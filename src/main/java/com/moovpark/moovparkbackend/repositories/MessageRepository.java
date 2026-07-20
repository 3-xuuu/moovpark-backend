package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageRepository extends JpaRepository<Message, Integer> {

    /** Group chat history — mọi tin trong 1 room nhóm, cũ → mới. */
    List<Message> findByRoomNameOrderBySentAtAsc(String roomName);

    /** Tin mới nhất của 1 room nhóm — dựng dòng "last message" ở list hội thoại. */
    Optional<Message> findFirstByRoomNameOrderBySentAtDesc(String roomName);

    /**
     * Tên các room nhóm đã có ít nhất một tin, khớp tiền tố.
     *
     * <p>Nguồn cho hàng đợi "Nhà trường": một trường 2000 phụ huynh có 2000 room
     * {@code desk_} tiềm năng, nhưng lễ tân chỉ cần thấy những room thực sự có người
     * nhắn. Room chỉ tồn tại kể từ tin đầu tiên.</p>
     */
    @Query("SELECT DISTINCT m.roomName FROM Message m WHERE m.roomName LIKE CONCAT(:prefix, '%')")
    List<String> findDistinctRoomNamesByPrefix(@Param("prefix") String prefix);

    /**
     * Mọi tin nhắn 1-1 mà {@code userId} tham gia trong một khoảng thời gian, cũ → mới.
     *
     * <p>Nguồn tính thời gian trả lời của staff: đi tuần tự từng luồng, mỗi lần phụ
     * huynh nhắn thì bấm giờ, staff đáp thì dừng giờ. Cần thứ tự tăng dần và cần cả
     * hai chiều gửi/nhận, nên không tái dụng được {@code findThreadBetween} (một cặp)
     * hay {@code findConversationByUserId} (không lọc thời gian).</p>
     *
     * <p>{@code roomName IS NULL} loại chat nhóm lớp: ở đó không có "người phải trả
     * lời", nên đo thời gian đáp là vô nghĩa.</p>
     */
    @Query("""
            SELECT m FROM Message m
            WHERE (m.senderId = :userId OR m.receiverId = :userId)
              AND m.roomName IS NULL
              AND m.sentAt BETWEEN :from AND :to
            ORDER BY m.sentAt ASC
            """)
    List<Message> findDirectMessagesInWindow(@Param("userId") Integer userId,
                                             @Param("from") java.time.LocalDateTime from,
                                             @Param("to") java.time.LocalDateTime to);

    @Query("""
            SELECT m FROM Message m
            WHERE m.senderId = :userId OR m.receiverId = :userId
            ORDER BY m.sentAt DESC
            """)
    List<Message> findConversationByUserId(@Param("userId") Integer userId);

    @Query("""
            SELECT m FROM Message m
            WHERE (m.senderId = :userId1 AND m.receiverId = :userId2)
               OR (m.senderId = :userId2 AND m.receiverId = :userId1)
            ORDER BY m.sentAt ASC
            """)
    List<Message> findThreadBetween(
            @Param("userId1") Integer userId1,
            @Param("userId2") Integer userId2
    );

    long countByReceiverIdAndIsReadFalse(Integer receiverId);

    /** 1-1 unread của 1 hội thoại: tin từ {@code senderId} gửi cho {@code receiverId} chưa đọc. */
    long countByReceiverIdAndSenderIdAndIsReadFalse(Integer receiverId, Integer senderId);

    /** Group unread khi user chưa từng đọc room: mọi tin của người khác. */
    long countByRoomNameAndSenderIdNot(String roomName, Integer senderId);

    /** Group unread sau mốc đã đọc: tin của người khác gửi sau {@code after}. */
    long countByRoomNameAndSenderIdNotAndSentAtAfter(String roomName, Integer senderId, java.time.LocalDateTime after);

    /** 1-1 mark read: đánh dấu mọi tin từ {@code other} gửi cho {@code me} là đã đọc. */
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE Message m SET m.isRead = true WHERE m.receiverId = :me AND m.senderId = :other AND m.isRead = false")
    int markThreadRead(@Param("me") Integer me, @Param("other") Integer other);

    @Query("""
            SELECT m FROM Message m
            LEFT JOIN FETCH m.sender
            LEFT JOIN FETCH m.receiver
            WHERE m.partnerId = :partnerId
            ORDER BY m.sentAt DESC
            """)
    List<Message> findWithUsersByPartnerId(@Param("partnerId") Integer partnerId);

    /**
     * Tổng dung lượng đính kèm (byte) trong phạm vi root tenant — cho
     * PlanQuotaValidator.ATTACHMENT_STORAGE_MB. Mirror scope của
     * StaffRepository.countByRootScope: root HOẶC mọi zone con.
     */
    @Query("""
            SELECT COALESCE(SUM(m.attachmentSizeBytes), 0) FROM Message m
            WHERE m.attachmentSizeBytes IS NOT NULL
              AND (m.partnerId = :rootId
                   OR m.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
            """)
    long sumAttachmentBytesByRootScope(@Param("rootId") Integer rootId);

    /**
     * Tin có đính kèm gửi TRƯỚC mốc {@code before} — nguồn cho job xoá đính kèm
     * hết hạn theo attachment_retention_days (xem AttachmentRetentionJob). Chỉ
     * lấy tin còn attachmentUrl (job đã xử lý thì null rồi, không quét lại).
     */
    @Query("""
            SELECT m FROM Message m
            WHERE m.attachmentUrl IS NOT NULL
              AND (m.partnerId = :rootId
                   OR m.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :rootId))
              AND m.sentAt < :before
            """)
    List<Message> findExpiredAttachmentsInRootScope(@Param("rootId") Integer rootId,
                                                     @Param("before") java.time.LocalDateTime before);
}
