package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.MessageRequests.*;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.*;

import java.util.List;

public interface MessageService {

    /** List all messages for a partner, ordered by sentAt DESC. */
    List<MessageSummary> getMessagesByPartner(Integer partnerId);

    /** Get conversation thread between two users. */
    List<MessageSummary> getThread(Integer userId1, Integer userId2);

    /** Send a message from sender to receiver within a partner context. */
    MessageSummary sendMessage(SendMessageRequest request, Integer senderId, Integer partnerId);

    /** Get unread message count for a user. */
    UnreadCount getUnreadCount(Integer userId);
}
