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

    // ── Bản batch cho danh sách room / hội thoại (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1) ──
    // Trước đây mỗi room gọi findFirstByRoomNameOrderBySentAtDesc + count… riêng → N+1 trên mọi
    // màn danh sách chat và badge. Các câu dưới trả kết quả cho cả danh sách trong 1 lần.

    /**
     * Id tin mới nhất của mỗi room. {@code id DESC} phá hoà khi 2 tin trùng {@code sent_at}
     * (bản cũ không định nghĩa thứ tự lúc hoà).
     */
    @Query(value = """
            SELECT DISTINCT ON (m.room_name) m.id
            FROM messages m
            WHERE m.room_name IN (:rooms)
            ORDER BY m.room_name, m.sent_at DESC NULLS LAST, m.id DESC
            """, nativeQuery = true)
    List<Integer> findLatestIdPerRoom(@Param("rooms") java.util.Collection<String> rooms);

    /**
     * Số tin chưa đọc của {@code userId} theo room — cùng luật với
     * countByRoomNameAndSenderIdNot / …AndSentAtAfter: tin người khác gửi, sau mốc đã đọc;
     * chưa có mốc thì đếm tất cả. {@code sender_id <> :userId} loại cả sender NULL, như derived query.
     */
    @Query(value = """
            SELECT m.room_name, COUNT(*)
            FROM messages m
            LEFT JOIN chat_room_reads r ON r.room_name = m.room_name AND r.user_id = :userId
            WHERE m.room_name IN (:rooms)
              AND m.sender_id <> :userId
              AND (r.last_read_at IS NULL OR m.sent_at > r.last_read_at)
            GROUP BY m.room_name
            """, nativeQuery = true)
    List<Object[]> countUnreadPerRoom(@Param("userId") Integer userId,
                                      @Param("rooms") java.util.Collection<String> rooms);

    /** 1-1 chưa đọc gửi cho {@code receiverId}, gộp theo người gửi — bản batch của countByReceiverIdAndSenderIdAndIsReadFalse. */
    @Query("""
            SELECT m.senderId, COUNT(m) FROM Message m
            WHERE m.receiverId = :receiverId AND m.isRead = false
            GROUP BY m.senderId
            """)
    List<Object[]> countUnreadDirectBySender(@Param("receiverId") Integer receiverId);

    /**
     * Id tin mới nhất của mỗi hội thoại 1-1 (theo đối phương) của {@code userId}.
     * Thay cho việc nạp MỌI tin của user rồi gom bằng Java.
     */
    // WHY subquery: mỗi :userId là một tham số bind riêng → Postgres coi biểu thức CASE ở
    //   DISTINCT ON và ORDER BY là khác nhau ("DISTINCT ON expressions must match initial ORDER BY").
    @Query(value = """
            SELECT DISTINCT ON (x.other) x.id
            FROM (
                SELECT m.id, m.sent_at,
                       CASE WHEN m.sender_id = :userId THEN m.receiver_id ELSE m.sender_id END AS other
                FROM messages m
                WHERE (m.sender_id = :userId OR m.receiver_id = :userId)
                  AND m.sender_id IS NOT NULL AND m.receiver_id IS NOT NULL
            ) x
            ORDER BY x.other, x.sent_at DESC NULLS LAST, x.id DESC
            """, nativeQuery = true)
    List<Integer> findLatestDirectIdPerCounterpart(@Param("userId") Integer userId);

    // ── Phân trang lịch sử (tuỳ chọn, client mới gửi limit/before) — mới → cũ, cursor (sentAt, id) ──

    List<Message> findByRoomNameOrderBySentAtDescIdDesc(String roomName, org.springframework.data.domain.Pageable pageable);

    @Query("""
            SELECT m FROM Message m
            WHERE m.roomName = :room
              AND (m.sentAt < :beforeAt OR (m.sentAt = :beforeAt AND m.id < :beforeId))
            ORDER BY m.sentAt DESC, m.id DESC
            """)
    List<Message> pageRoomHistory(@Param("room") String room,
                                  @Param("beforeAt") java.time.LocalDateTime beforeAt,
                                  @Param("beforeId") Integer beforeId,
                                  org.springframework.data.domain.Pageable pageable);

    @Query("""
            SELECT m FROM Message m
            WHERE (m.senderId = :userId1 AND m.receiverId = :userId2)
               OR (m.senderId = :userId2 AND m.receiverId = :userId1)
            ORDER BY m.sentAt DESC, m.id DESC
            """)
    List<Message> pageThreadLatest(@Param("userId1") Integer userId1,
                                   @Param("userId2") Integer userId2,
                                   org.springframework.data.domain.Pageable pageable);

    @Query("""
            SELECT m FROM Message m
            WHERE ((m.senderId = :userId1 AND m.receiverId = :userId2)
                OR (m.senderId = :userId2 AND m.receiverId = :userId1))
              AND (m.sentAt < :beforeAt OR (m.sentAt = :beforeAt AND m.id < :beforeId))
            ORDER BY m.sentAt DESC, m.id DESC
            """)
    List<Message> pageThreadBetween(@Param("userId1") Integer userId1,
                                    @Param("userId2") Integer userId2,
                                    @Param("beforeAt") java.time.LocalDateTime beforeAt,
                                    @Param("beforeId") Integer beforeId,
                                    org.springframework.data.domain.Pageable pageable);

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
