package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Integer> {

    // LINQ: Messages.Where(m => m.SenderId == userId || m.ReceiverId == userId)
    @Query("""
            SELECT m FROM Message m
            WHERE m.senderId = :userId OR m.receiverId = :userId
            ORDER BY m.sentAt DESC
            """)
    List<Message> findConversationByUserId(@Param("userId") String userId);

    // Lấy thread giữa 2 người
    @Query("""
            SELECT m FROM Message m
            WHERE (m.senderId = :userId1 AND m.receiverId = :userId2)
               OR (m.senderId = :userId2 AND m.receiverId = :userId1)
            ORDER BY m.sentAt ASC
            """)
    List<Message> findThreadBetween(
            @Param("userId1") String userId1,
            @Param("userId2") String userId2
    );

    long countByReceiverIdAndIsReadFalse(String receiverId);
}
