package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.MessageRequests.SendMessageRequest;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.MessageSummary;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.UnreadCount;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.services.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageRepository messageRepository;

    @Override
    @Transactional(readOnly = true)
    public List<MessageSummary> getMessagesByPartner(Integer partnerId) {
        return messageRepository.findWithUsersByPartnerId(partnerId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageSummary> getThread(Integer userId1, Integer userId2) {
        return messageRepository.findThreadBetween(userId1, userId2).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional
    public MessageSummary sendMessage(SendMessageRequest request, Integer senderId, Integer partnerId) {
        Message message = Message.builder()
                .senderId(senderId)
                .receiverId(request.receiverId())
                .messageText(request.messageText())
                .partnerId(partnerId)
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .build();

        return toSummary(messageRepository.save(message));
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCount getUnreadCount(Integer userId) {
        return new UnreadCount(messageRepository.countByReceiverIdAndIsReadFalse(userId));
    }

    private MessageSummary toSummary(Message m) {
        String senderName = m.getSender() != null ? m.getSender().getFullName() : null;
        String receiverName = m.getReceiver() != null ? m.getReceiver().getFullName() : null;
        return new MessageSummary(
                m.getId(), m.getSenderId(), senderName,
                m.getReceiverId(), receiverName,
                m.getMessageText(), m.getSentAt(), m.getIsRead()
        );
    }
}
