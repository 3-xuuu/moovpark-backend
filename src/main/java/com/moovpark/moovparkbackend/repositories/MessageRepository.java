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
}
